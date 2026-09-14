package com.dongclaw.backend.module.message.service;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.security.IdentityProtection;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.module.auth.mapper.AdminAccountMapper;
import com.dongclaw.backend.module.auth.model.enums.AdminStatus;
import com.dongclaw.backend.module.auth.model.record.AdminAccountCreation;
import com.dongclaw.backend.module.auth.model.record.AdminAccountRecord;
import com.dongclaw.backend.module.message.mapper.VerificationCodeMapper;
import com.dongclaw.backend.module.message.model.enums.MessageConfigurationStatus;
import com.dongclaw.backend.module.message.model.enums.MessageDeliveryStatus;
import com.dongclaw.backend.module.message.model.enums.MessageProviderCode;
import com.dongclaw.backend.module.message.model.enums.MessageTemplatePurpose;
import com.dongclaw.backend.module.message.model.enums.MessageTemplateReviewStatus;
import com.dongclaw.backend.module.message.model.enums.VerificationPurpose;
import com.dongclaw.backend.module.message.model.request.MessageConfigurationCreateRequest;
import com.dongclaw.backend.module.message.model.request.MessageTestSendRequest;
import com.dongclaw.backend.module.message.model.request.SendVerificationCodeRequest;
import com.dongclaw.backend.module.message.model.request.VerificationPolicyRequest;
import com.dongclaw.backend.module.message.model.response.MessageConfigurationResponse;
import com.dongclaw.backend.module.message.model.response.MessageTestSendResponse;
import com.dongclaw.backend.module.message.model.response.SendVerificationCodeResponse;
import com.dongclaw.backend.module.message.model.verification.VerificationCodeRecord;
import com.dongclaw.backend.module.message.provider.AliyunSmsClient;
import com.dongclaw.backend.module.message.provider.model.ProviderReviewResult;
import com.dongclaw.backend.module.message.provider.model.ProviderSendResult;
import com.dongclaw.backend.module.security.model.enums.SecurityCredentialPurpose;
import com.dongclaw.backend.module.security.model.request.SecurityCredentialCreateRequest;
import com.dongclaw.backend.module.security.model.response.SecurityCredentialResponse;
import com.dongclaw.backend.module.security.service.SecurityCredentialService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SpringBootTest(properties =
        "DONGCLAW_CREDENTIAL_MASTER_KEY=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=")
@Transactional
class MessageVerificationIntegrationTest {

    @Autowired
    private AdminAccountMapper adminAccountMapper;
    @Autowired
    private SecurityCredentialService securityCredentialService;
    @Autowired
    private MessageConfigurationService messageConfigurationService;
    @Autowired
    private MessageValidationService messageValidationService;
    @Autowired
    private MessageTestSendService messageTestSendService;
    @Autowired
    private VerificationCodeService verificationCodeService;
    @Autowired
    private VerificationCodeMapper verificationCodeMapper;
    @Autowired
    private MessageQueryService messageQueryService;

    @MockitoBean
    private AliyunSmsClient aliyunSmsClient;

    private final PublicIdGenerator publicIdGenerator = new PublicIdGenerator();

    @Test
    void shouldValidatePublishSendAndConsumePersistedVerificationCode() {
        stubSuccessfulProvider();
        final AdminPrincipal principal = createAdministrator();
        final SecurityCredentialResponse credential = createCredential(principal);
        final MessageConfigurationResponse draft = messageConfigurationService.create(
                createRequest(credential.credentialId()),
                principal,
                "127.0.0.51");

        assertThat(draft.status()).isEqualTo(MessageConfigurationStatus.DRAFT);
        assertThat(draft.credentialId()).isEqualTo(credential.credentialId());
        assertThat(draft.testPhoneNumberMasked()).isEqualTo("139****9001");
        final MessageConfigurationResponse validated = messageValidationService.validate(
                draft.configurationId(), principal, "127.0.0.51");
        assertThat(validated.status()).isEqualTo(MessageConfigurationStatus.READY_TO_PUBLISH);
        final MessageConfigurationResponse active = messageConfigurationService.publish(
                draft.configurationId(), principal, "127.0.0.51");
        assertThat(active.status()).isEqualTo(MessageConfigurationStatus.ACTIVE);

        final MessageTestSendResponse testSend = messageTestSendService.send(
                active.configurationId(),
                new MessageTestSendRequest("13900009001", MessageTemplatePurpose.LOGIN_VERIFICATION),
                principal,
                "127.0.0.51");
        assertThat(testSend.status().name()).isEqualTo("SENT");
        assertThat(testSend.recipientMasked()).isEqualTo("139****9001");

        final SendVerificationCodeResponse sent = verificationCodeService.send(
                new SendVerificationCodeRequest("13800138000", VerificationPurpose.LOGIN),
                "198.51.100.23");
        assertThat(sent.maskedPhoneNumber()).isEqualTo("138****8000");
        assertThat(sent.resendAfterSeconds()).isEqualTo(60);

        final ArgumentCaptor<String> codeCaptor = ArgumentCaptor.forClass(String.class);
        verify(aliyunSmsClient, org.mockito.Mockito.times(2)).sendVerificationCode(
                anyString(), any(char[].class), anyString(), anyString(), anyString(), codeCaptor.capture());
        final String verificationCode = codeCaptor.getAllValues().getLast();
        final VerificationCodeRecord stored = verificationCodeMapper.findLatestUsableForUpdate(
                IdentityProtection.phoneHash("13800138000"), VerificationPurpose.LOGIN);
        assertThat(stored).isNotNull();
        assertThat(stored.codeDigest()).hasSize(64).doesNotContain(verificationCode);
        assertThat(stored.codeSalt()).isNotBlank();

        assertThatThrownBy(() -> verificationCodeService.send(
                new SendVerificationCodeRequest("13800138000", VerificationPurpose.LOGIN),
                "198.51.100.23"))
                .isInstanceOfSatisfying(BusinessException.class,
                        exception -> assertThat(exception.code())
                                .isEqualTo(BusinessCode.VERIFICATION_RATE_LIMITED));

        verificationCodeService.verifyAndConsume(
                "13800138000", VerificationPurpose.LOGIN, verificationCode);
        assertThatThrownBy(() -> verificationCodeService.verifyAndConsume(
                "13800138000", VerificationPurpose.LOGIN, verificationCode))
                .isInstanceOfSatisfying(BusinessException.class,
                        exception -> assertThat(exception.code())
                                .isEqualTo(BusinessCode.VERIFICATION_CODE_INVALID));
        assertThat(messageQueryService.pageProviders(new PageQuery(1, 20, null, null)).items())
                .singleElement()
                .satisfies(provider -> {
                    assertThat(provider.providerCode()).isEqualTo(MessageProviderCode.ALIYUN_SMS);
                    assertThat(provider.todayDeliveries()).isEqualTo("2");
                    assertThat(provider.todaySuccessfulDeliveries()).isEqualTo("2");
                });

        when(aliyunSmsClient.sendVerificationCode(
                anyString(), any(char[].class), anyString(), anyString(), anyString(), anyString()))
                .thenReturn(new ProviderSendResult(
                        false,
                        "aliyun-request-failed",
                        null,
                        "isv.BUSINESS_LIMIT_CONTROL",
                        "供应商拒绝或无法处理请求，具体原因见供应商结果码"));
        assertThatThrownBy(() -> verificationCodeService.send(
                new SendVerificationCodeRequest("13700137000", VerificationPurpose.LOGIN),
                "198.51.100.24"))
                .isInstanceOfSatisfying(BusinessException.class,
                        exception -> assertThat(exception.code())
                                .isEqualTo(BusinessCode.MESSAGE_PROVIDER_UNAVAILABLE));
        assertThat(messageQueryService.pageDeliveries(new PageQuery(1, 20, null, null)).items())
                .first()
                .satisfies(delivery -> {
                    assertThat(delivery.status()).isEqualTo(MessageDeliveryStatus.FAILED);
                    assertThat(delivery.providerResultCode()).isEqualTo("isv.BUSINESS_LIMIT_CONTROL");
                });
        assertThat(verificationCodeMapper.findLatestUsableForUpdate(
                IdentityProtection.phoneHash("13700137000"), VerificationPurpose.LOGIN)).isNull();
    }

    private void stubSuccessfulProvider() {
        final ProviderReviewResult approved = new ProviderReviewResult(
                MessageTemplateReviewStatus.APPROVED,
                "2",
                "已通过供应商审核");
        when(aliyunSmsClient.querySign(anyString(), any(char[].class), anyString()))
                .thenReturn(approved);
        when(aliyunSmsClient.queryTemplate(anyString(), any(char[].class), anyString()))
                .thenReturn(approved);
        when(aliyunSmsClient.sendVerificationCode(
                anyString(), any(char[].class), anyString(), anyString(), anyString(), anyString()))
                .thenReturn(new ProviderSendResult(
                        true,
                        "aliyun-request-1",
                        "aliyun-message-1",
                        "OK",
                        "发送成功"));
    }

    private AdminPrincipal createAdministrator() {
        final String publicId = publicIdGenerator.generate();
        final String username = "message-test-" + publicId;
        assertThat(adminAccountMapper.insert(new AdminAccountCreation(
                publicId,
                username,
                "$2a$12$message.verification.test.hash",
                "消息验证码集成测试管理员",
                AdminStatus.ACTIVE))).isEqualTo(1);
        final AdminAccountRecord account = adminAccountMapper.findByUsername(username);
        return new AdminPrincipal(
                account.id(),
                0,
                account.publicId(),
                account.displayName(),
                "message-integration-access-token",
                OffsetDateTime.now().plusHours(1));
    }

    private SecurityCredentialResponse createCredential(AdminPrincipal principal) {
        return securityCredentialService.create(
                new SecurityCredentialCreateRequest(
                        SecurityCredentialPurpose.MESSAGE_PROVIDER_SECRET,
                        "real-provider-secret-for-integration",
                        OffsetDateTime.now().plusDays(30)),
                principal,
                "127.0.0.51");
    }

    private MessageConfigurationCreateRequest createRequest(String credentialId) {
        return new MessageConfigurationCreateRequest(
                MessageProviderCode.ALIYUN_SMS,
                "integration-access-key-id",
                credentialId,
                "dongclaw测试签名",
                "SMS_LOGIN_TEST",
                "SMS_BIND_TEST",
                "SMS_SECURITY_TEST",
                "13900009001",
                45_000L,
                new VerificationPolicyRequest(6, 300, 60, 5, 20, 20, 100, 5, 900));
    }
}
