package com.dongclaw.backend.module.userauth.service;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.common.web.UserPrincipal;
import com.dongclaw.backend.module.auth.mapper.AdminAccountMapper;
import com.dongclaw.backend.module.auth.model.enums.AdminStatus;
import com.dongclaw.backend.module.auth.model.record.AdminAccountCreation;
import com.dongclaw.backend.module.auth.model.record.AdminAccountRecord;
import com.dongclaw.backend.module.message.model.enums.VerificationPurpose;
import com.dongclaw.backend.module.message.service.MessageAvailabilityService;
import com.dongclaw.backend.module.message.service.VerificationCodeService;
import com.dongclaw.backend.module.point.mapper.PointAccountMapper;
import com.dongclaw.backend.module.point.model.record.PointAccountRecord;
import com.dongclaw.backend.module.user.mapper.AdminUserMapper;
import com.dongclaw.backend.module.user.model.enums.UserStatus;
import com.dongclaw.backend.module.userauth.mapper.UserAccountMapper;
import com.dongclaw.backend.module.userauth.model.account.PhoneUserCreation;
import com.dongclaw.backend.module.userauth.model.account.UserAuthenticationRecord;
import com.dongclaw.backend.module.userauth.model.enums.UserAuthConfigurationStatus;
import com.dongclaw.backend.module.userauth.model.enums.UserLoginMethod;
import com.dongclaw.backend.module.userauth.model.request.CompleteRegistrationRequest;
import com.dongclaw.backend.module.userauth.model.request.PhoneLoginRequest;
import com.dongclaw.backend.module.userauth.model.request.RefreshUserSessionRequest;
import com.dongclaw.backend.module.userauth.model.request.RequiredAgreementRequest;
import com.dongclaw.backend.module.userauth.model.request.UserAuthConfigurationCreateRequest;
import com.dongclaw.backend.module.userauth.model.response.UserAuthConfigurationResponse;
import com.dongclaw.backend.module.userauth.model.response.UserProfileResponse;
import com.dongclaw.backend.module.userauth.model.response.UserSessionResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SpringBootTest
@Transactional
class UserAuthenticationIntegrationTest {

    private static final String AGREEMENT_VERSION = "privacy-2026-08";

    @Autowired
    private AdminAccountMapper adminAccountMapper;
    @Autowired
    private AdminUserMapper adminUserMapper;
    @Autowired
    private UserAccountMapper userAccountMapper;
    @Autowired
    private PointAccountMapper pointAccountMapper;
    @Autowired
    private UserAuthConfigurationService configurationService;
    @Autowired
    private UserAuthenticationService authenticationService;

    @MockitoBean
    private MessageAvailabilityService messageAvailabilityService;
    @MockitoBean
    private VerificationCodeService verificationCodeService;

    private final PublicIdGenerator publicIdGenerator = new PublicIdGenerator();
    private AdminPrincipal administrator;

    @BeforeEach
    void setUp() {
        when(messageAvailabilityService.isSmsVerificationAvailable()).thenReturn(true);
        administrator = createAdministrator();
    }

    @Test
    void shouldValidatePublishAndRestoreVersionedConfiguration() {
        final UserAuthConfigurationResponse draft = configurationService.create(
                configurationRequest(),
                administrator,
                "127.0.0.61");
        assertThat(draft.status()).isEqualTo(UserAuthConfigurationStatus.DRAFT);
        assertThat(draft.requiredAgreements())
                .singleElement()
                .satisfies(agreement -> {
                    assertThat(agreement.documentKey()).isEqualTo("PRIVACY_POLICY");
                    assertThat(agreement.documentVersion()).isEqualTo(AGREEMENT_VERSION);
                });

        final UserAuthConfigurationResponse validated = configurationService.validate(
                draft.configurationId(), administrator, "127.0.0.61");
        assertThat(validated.status()).isEqualTo(UserAuthConfigurationStatus.READY_TO_PUBLISH);
        final UserAuthConfigurationResponse active = configurationService.publish(
                draft.configurationId(), administrator, "127.0.0.61");
        assertThat(active.status()).isEqualTo(UserAuthConfigurationStatus.ACTIVE);
        assertThat(configurationService.methods().options())
                .filteredOn(option -> option.method() == UserLoginMethod.PHONE_CODE)
                .singleElement()
                .satisfies(option -> {
                    assertThat(option.enabled()).isTrue();
                    assertThat(option.isDefault()).isTrue();
                });

        final UserAuthConfigurationResponse restored = configurationService.restoreAsDraft(
                active.configurationId(), administrator, "127.0.0.61");
        assertThat(restored.status()).isEqualTo(UserAuthConfigurationStatus.DRAFT);
        assertThat(Long.parseLong(restored.configurationVersion()))
                .isGreaterThan(Long.parseLong(active.configurationVersion()));
    }

    @Test
    void shouldAutoRegisterCreatePointAccountRotateSessionAndLogout() {
        publishConfiguration();
        final PhoneLoginRequest request = phoneLoginRequest("13800138000", List.of(AGREEMENT_VERSION));

        final UserSessionResponse firstSession = authenticationService.loginByPhone(
                request,
                "198.51.100.31");

        assertThat(firstSession.accessToken()).isNotBlank();
        assertThat(firstSession.refreshToken()).isNotBlank();
        assertThat(firstSession.profile().maskedPhoneNumber()).isEqualTo("138****8000");
        assertThat(firstSession.profile().profileCompleted()).isFalse();
        assertThat(firstSession.profile().deviceBound()).isFalse();
        verify(verificationCodeService).verifyAndConsume(
                "13800138000", VerificationPurpose.LOGIN, "123456");
        final UserAuthenticationRecord user = userAccountMapper.findByPhone("13800138000");
        assertThat(user).isNotNull();
        final PointAccountRecord account = pointAccountMapper.findByUserPublicId(user.publicId());
        assertThat(account).isNotNull();
        assertThat(account.availablePoints()).isZero();
        assertThat(account.frozenPoints()).isZero();

        final UserPrincipal firstPrincipal = authenticationService.authenticateAccessToken(
                firstSession.accessToken());
        final UserProfileResponse completed = authenticationService.completeRegistration(
                firstPrincipal,
                new CompleteRegistrationRequest("dong虾用户", null));
        assertThat(completed.nickname()).isEqualTo("dong虾用户");
        assertThat(completed.profileCompleted()).isTrue();

        final UserSessionResponse rotated = authenticationService.refresh(
                new RefreshUserSessionRequest(firstSession.refreshToken()),
                "198.51.100.32");
        assertThat(rotated.accessToken()).isNotEqualTo(firstSession.accessToken());
        assertThat(rotated.refreshToken()).isNotEqualTo(firstSession.refreshToken());
        assertThat(rotated.profile().nickname()).isEqualTo("dong虾用户");
        assertBusinessCode(
                () -> authenticationService.refresh(
                        new RefreshUserSessionRequest(firstSession.refreshToken()),
                        "198.51.100.32"),
                BusinessCode.AUTH_REQUIRED);
        assertBusinessCode(
                () -> authenticationService.authenticateAccessToken(firstSession.accessToken()),
                BusinessCode.AUTH_REQUIRED);

        final UserPrincipal rotatedPrincipal = authenticationService.authenticateAccessToken(
                rotated.accessToken());
        authenticationService.logout(rotatedPrincipal);
        assertBusinessCode(
                () -> authenticationService.authenticateAccessToken(rotated.accessToken()),
                BusinessCode.AUTH_REQUIRED);
    }

    @Test
    void shouldRejectMissingAgreementAndFrozenUserBeforeConsumingCode() {
        publishConfiguration();

        assertBusinessCode(
                () -> authenticationService.loginByPhone(
                        phoneLoginRequest("13700137000", List.of()),
                        "198.51.100.41"),
                BusinessCode.USER_AGREEMENT_REQUIRED);
        verify(verificationCodeService, never()).verifyAndConsume(
                "13700137000", VerificationPurpose.LOGIN, "123456");

        final UserAuthenticationRecord frozen = createFrozenUser("13700137000");
        clearInvocations(verificationCodeService);
        assertBusinessCode(
                () -> authenticationService.loginByPhone(
                        phoneLoginRequest("13700137000", List.of(AGREEMENT_VERSION)),
                        "198.51.100.41"),
                BusinessCode.AUTH_FORBIDDEN);
        verify(verificationCodeService, never()).verifyAndConsume(
                "13700137000", VerificationPurpose.LOGIN, "123456");
        assertThat(userAccountMapper.findById(frozen.id()).status()).isEqualTo(UserStatus.FROZEN);
    }

    private UserAuthConfigurationResponse publishConfiguration() {
        final UserAuthConfigurationResponse draft = configurationService.create(
                configurationRequest(), administrator, "127.0.0.62");
        configurationService.validate(draft.configurationId(), administrator, "127.0.0.62");
        return configurationService.publish(draft.configurationId(), administrator, "127.0.0.62");
    }

    private UserAuthConfigurationCreateRequest configurationRequest() {
        return new UserAuthConfigurationCreateRequest(
                true,
                true,
                true,
                false,
                UserLoginMethod.PHONE_CODE,
                false,
                true,
                false,
                null,
                null,
                null,
                900,
                86_400,
                3,
                604_800,
                List.of(new RequiredAgreementRequest("PRIVACY_POLICY", AGREEMENT_VERSION)));
    }

    private PhoneLoginRequest phoneLoginRequest(String phoneNumber, List<String> agreements) {
        return new PhoneLoginRequest(phoneNumber, "123456", agreements);
    }

    private AdminPrincipal createAdministrator() {
        final String publicId = publicIdGenerator.generate();
        final String username = "user-auth-test-" + publicId;
        assertThat(adminAccountMapper.insert(new AdminAccountCreation(
                publicId,
                username,
                "$2a$12$user.auth.integration.hash",
                "用户认证集成测试管理员",
                AdminStatus.ACTIVE))).isEqualTo(1);
        final AdminAccountRecord account = adminAccountMapper.findByUsername(username);
        return new AdminPrincipal(
                account.id(),
                0,
                account.publicId(),
                account.displayName(),
                "user-auth-integration-access-token",
                OffsetDateTime.now().plusHours(1));
    }

    private UserAuthenticationRecord createFrozenUser(String phoneNumber) {
        final String publicId = publicIdGenerator.generate();
        assertThat(userAccountMapper.insertPhoneUser(new PhoneUserCreation(
                publicId,
                phoneNumber,
                UserStatus.ACTIVE))).isEqualTo(1);
        final UserAuthenticationRecord user = userAccountMapper.findByPhone(phoneNumber);
        assertThat(adminUserMapper.updateStatus(
                user.id(),
                UserStatus.ACTIVE,
                UserStatus.FROZEN,
                "集成测试冻结",
                administrator.administratorId(),
                OffsetDateTime.now())).isEqualTo(1);
        return user;
    }

    private void assertBusinessCode(Runnable action, String expectedCode) {
        assertThatThrownBy(action::run)
                .isInstanceOfSatisfying(BusinessException.class,
                        exception -> assertThat(exception.code()).isEqualTo(expectedCode));
    }
}
