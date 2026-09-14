package com.dongclaw.backend.module.userauth.service;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.security.DigestService;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.module.auth.mapper.AdminAccountMapper;
import com.dongclaw.backend.module.auth.model.enums.AdminStatus;
import com.dongclaw.backend.module.auth.model.record.AdminAccountCreation;
import com.dongclaw.backend.module.auth.model.record.AdminAccountRecord;
import com.dongclaw.backend.module.point.mapper.PointAccountMapper;
import com.dongclaw.backend.module.security.model.enums.SecurityCredentialPurpose;
import com.dongclaw.backend.module.security.model.request.SecurityCredentialCreateRequest;
import com.dongclaw.backend.module.security.model.response.SecurityCredentialResponse;
import com.dongclaw.backend.module.security.service.SecurityCredentialService;
import com.dongclaw.backend.module.user.model.enums.UserStatus;
import com.dongclaw.backend.module.userauth.mapper.UserAccountMapper;
import com.dongclaw.backend.module.userauth.mapper.WechatLoginMapper;
import com.dongclaw.backend.module.userauth.model.account.WechatUserCreation;
import com.dongclaw.backend.module.userauth.model.enums.UserLoginMethod;
import com.dongclaw.backend.module.userauth.model.enums.WechatLoginStatus;
import com.dongclaw.backend.module.userauth.model.request.RequiredAgreementRequest;
import com.dongclaw.backend.module.userauth.model.request.UserAuthConfigurationCreateRequest;
import com.dongclaw.backend.module.userauth.model.response.UserAuthConfigurationResponse;
import com.dongclaw.backend.module.userauth.model.wechat.WechatLoginModels;
import com.dongclaw.backend.module.userauth.provider.WechatOpenPlatformClient;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.MultiFormatReader;
import com.google.zxing.client.j2se.BufferedImageLuminanceSource;
import com.google.zxing.common.HybridBinarizer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

import javax.imageio.ImageIO;
import java.io.ByteArrayInputStream;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.Base64;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.times;

@SpringBootTest(properties =
        "DONGCLAW_CREDENTIAL_MASTER_KEY=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=")
@Transactional
class WechatLoginIntegrationTest {

    private static final String AGREEMENT_VERSION = "privacy-wechat-2026-08";
    private static final String CLIENT_IP = "198.51.100.81";

    @Autowired
    private AdminAccountMapper adminAccountMapper;
    @Autowired
    private UserAccountMapper userAccountMapper;
    @Autowired
    private WechatLoginMapper wechatLoginMapper;
    @Autowired
    private PointAccountMapper pointAccountMapper;
    @Autowired
    private SecurityCredentialService credentialService;
    @Autowired
    private UserAuthConfigurationService configurationService;
    @Autowired
    private WechatLoginService wechatLoginService;
    @Autowired
    private WechatLoginCompletionService completionService;
    @Autowired
    private DigestService digestService;

    @MockitoBean
    private WechatOpenPlatformClient openPlatformClient;

    private final PublicIdGenerator publicIdGenerator = new PublicIdGenerator();

    @Test
    void shouldExchangeIdentityAndDeliverTokensOnlyOnce() throws Exception {
        final AdminPrincipal administrator = createAdministrator();
        final UserAuthConfigurationResponse active = publishConfiguration(administrator, true);
        assertThat(configurationService.methods().options())
                .filteredOn(option -> option.method() == UserLoginMethod.WECHAT_QR)
                .singleElement()
                .satisfies(option -> assertThat(option.enabled()).isTrue());
        when(openPlatformClient.exchange(eq("wx-test-app"), any(char[].class), eq("oauth-code")))
                .thenReturn(new WechatLoginModels.Identity(
                        "wechat-open-id", "wechat-union-id", "东虾测试用户"));

        final WechatLoginModels.QrCode qrCode = wechatLoginService.create(
                new WechatLoginModels.CreateRequest(List.of(AGREEMENT_VERSION)), CLIENT_IP);
        final String authorizationUrl = decodeQrCode(qrCode.qrCodeImageUrl());
        final String state = queryParameter(authorizationUrl, "state");
        final WechatLoginModels.Session waiting = wechatLoginMapper.find(qrCode.qrCodeId());

        assertThat(waiting.configurationId())
                .isEqualTo(configurationService.requiredById(waiting.configurationId()).id());
        assertThat(waiting.status()).isEqualTo(WechatLoginStatus.WAITING_SCAN);
        assertThat(waiting.stateHash()).isEqualTo(digestService.sha256(state));
        assertThat(waiting.stateHash()).isNotEqualTo(state);
        assertThat(waiting.clientIpHash()).hasSize(64);
        assertThat(wechatLoginMapper.agreements(waiting.id()))
                .singleElement()
                .satisfies(agreement -> {
                    assertThat(agreement.documentKey()).isEqualTo("PRIVACY_POLICY");
                    assertThat(agreement.documentVersion()).isEqualTo(AGREEMENT_VERSION);
                });

        wechatLoginService.callback("oauth-code", state);
        wechatLoginService.callback("oauth-code", state);

        final WechatLoginModels.Session scanned = wechatLoginMapper.find(qrCode.qrCodeId());
        assertThat(scanned.status()).isEqualTo(WechatLoginStatus.SCANNED);
        assertThat(scanned.oauthCodeHash()).isEqualTo(digestService.sha256("oauth-code"));
        assertThat(scanned.oauthCodeHash()).isNotEqualTo("oauth-code");
        assertThat(scanned.maskedNickname()).isEqualTo("东***");
        assertThat(scanned.userSessionId()).isNull();
        verify(openPlatformClient, times(1)).exchange(
                eq("wx-test-app"), any(char[].class), eq("oauth-code"));

        final WechatLoginModels.Poll first = completionService.poll(qrCode.qrCodeId(), CLIENT_IP);
        assertThat(first.state()).isEqualTo(WechatLoginStatus.CONFIRMED);
        assertThat(first.nextPollAfterMs()).isNull();
        assertThat(first.payload()).isNotNull();
        assertThat(first.payload().maskedNickname()).isEqualTo("东***");
        assertThat(first.payload().session().accessToken()).isNotBlank();
        assertThat(first.payload().session().refreshToken()).isNotBlank();
        assertThat(first.payload().session().profile().nickname()).isEqualTo("东虾测试用户");

        final WechatLoginModels.Session delivered = wechatLoginMapper.find(qrCode.qrCodeId());
        assertThat(delivered.status()).isEqualTo(WechatLoginStatus.CONFIRMED);
        assertThat(delivered.userSessionId()).isNotNull();
        assertThat(delivered.deliveredAt()).isNotNull();
        assertThat(pointAccountMapper.findByUserPublicId(
                userAccountMapper.findByWechatOpenId("wechat-open-id").publicId())).isNotNull();

        final WechatLoginModels.Poll repeated = completionService.poll(
                qrCode.qrCodeId(), CLIENT_IP);
        assertThat(repeated.state()).isEqualTo(WechatLoginStatus.CONFIRMED);
        assertThat(repeated.payload()).isNull();
        assertThat(active.status().name()).isEqualTo("ACTIVE");
    }

    @Test
    void shouldRejectMissingAgreementBeforeCreatingSession() {
        final AdminPrincipal administrator = createAdministrator();
        publishConfiguration(administrator, true);

        assertBusinessCode(
                () -> wechatLoginService.create(
                        new WechatLoginModels.CreateRequest(List.of()), CLIENT_IP),
                BusinessCode.USER_AGREEMENT_REQUIRED);
    }

    @Test
    void shouldRejectUnknownStateWithoutCallingWechat() {
        assertBusinessCode(
                () -> wechatLoginService.callback("oauth-code", "unknown-state"),
                BusinessCode.WECHAT_LOGIN_SESSION_NOT_FOUND);
    }

    @Test
    void shouldRejectUnregisteredIdentityWhenAutoRegistrationDisabled() throws Exception {
        final AdminPrincipal administrator = createAdministrator();
        publishConfiguration(administrator, false);
        when(openPlatformClient.exchange(eq("wx-test-app"), any(char[].class), eq("oauth-code")))
                .thenReturn(new WechatLoginModels.Identity(
                        "unregistered-open-id", null, "未注册用户"));
        final WechatLoginModels.QrCode qrCode = wechatLoginService.create(
                new WechatLoginModels.CreateRequest(List.of(AGREEMENT_VERSION)), CLIENT_IP);
        final String state = queryParameter(decodeQrCode(qrCode.qrCodeImageUrl()), "state");

        assertBusinessCode(
                () -> wechatLoginService.callback("oauth-code", state),
                BusinessCode.USER_REGISTRATION_DISABLED);
    }

    @Test
    void shouldRejectOpenIdAndUnionIdOwnedByDifferentUsers() throws Exception {
        final AdminPrincipal administrator = createAdministrator();
        publishConfiguration(administrator, true);
        assertThat(userAccountMapper.insertWechatUser(new WechatUserCreation(
                publicIdGenerator.generate(), "conflict-open-id", null,
                "OpenID 用户", UserStatus.ACTIVE))).isEqualTo(1);
        assertThat(userAccountMapper.insertWechatUser(new WechatUserCreation(
                publicIdGenerator.generate(), "another-open-id", "conflict-union-id",
                "UnionID 用户", UserStatus.ACTIVE))).isEqualTo(1);
        when(openPlatformClient.exchange(eq("wx-test-app"), any(char[].class), eq("oauth-code")))
                .thenReturn(new WechatLoginModels.Identity(
                        "conflict-open-id", "conflict-union-id", "冲突用户"));
        final WechatLoginModels.QrCode qrCode = wechatLoginService.create(
                new WechatLoginModels.CreateRequest(List.of(AGREEMENT_VERSION)), CLIENT_IP);
        final String state = queryParameter(decodeQrCode(qrCode.qrCodeImageUrl()), "state");

        assertBusinessCode(
                () -> wechatLoginService.callback("oauth-code", state),
                BusinessCode.ACCOUNT_BINDING_CONFLICT);
    }

    private UserAuthConfigurationResponse publishConfiguration(
            AdminPrincipal administrator,
            boolean autoRegisterWechat) {
        final SecurityCredentialResponse credential = credentialService.create(
                new SecurityCredentialCreateRequest(
                        SecurityCredentialPurpose.WECHAT_APP_SECRET,
                        "wechat-app-secret-for-integration-test",
                        OffsetDateTime.now().plusDays(7)),
                administrator,
                "127.0.0.81");
        final UserAuthConfigurationResponse draft = configurationService.create(
                new UserAuthConfigurationCreateRequest(
                        true, true, false, true, UserLoginMethod.WECHAT_QR,
                        false, false, autoRegisterWechat,
                        "wx-test-app", credential.credentialId(),
                        "https://example.com/api/client/v1/auth/login/wechat/callback",
                        900, 86_400, 3, 604_800,
                        List.of(new RequiredAgreementRequest(
                                "PRIVACY_POLICY", AGREEMENT_VERSION))),
                administrator,
                "127.0.0.81");
        configurationService.validate(draft.configurationId(), administrator, "127.0.0.81");
        return configurationService.publish(draft.configurationId(), administrator, "127.0.0.81");
    }

    private AdminPrincipal createAdministrator() {
        final String publicId = publicIdGenerator.generate();
        final String username = "wechat-login-test-" + publicId;
        assertThat(adminAccountMapper.insert(new AdminAccountCreation(
                publicId, username, "$2a$12$wechat.login.integration.hash",
                "微信登录集成测试管理员", AdminStatus.ACTIVE))).isEqualTo(1);
        final AdminAccountRecord account = adminAccountMapper.findByUsername(username);
        return new AdminPrincipal(
                account.id(), 0, account.publicId(), account.displayName(),
                "wechat-login-test-token", OffsetDateTime.now().plusHours(1));
    }

    private String decodeQrCode(String dataUri) throws Exception {
        final byte[] imageBytes = Base64.getDecoder().decode(
                dataUri.substring(dataUri.indexOf(',') + 1));
        final BinaryBitmap bitmap = new BinaryBitmap(new HybridBinarizer(
                new BufferedImageLuminanceSource(
                        ImageIO.read(new ByteArrayInputStream(imageBytes)))));
        return new MultiFormatReader().decode(bitmap).getText();
    }

    private String queryParameter(String url, String name) {
        final String rawQuery = URI.create(url).getRawQuery();
        for (String pair : rawQuery.split("&")) {
            final String[] parts = pair.split("=", 2);
            if (URLDecoder.decode(parts[0], StandardCharsets.UTF_8).equals(name)) {
                return URLDecoder.decode(parts[1], StandardCharsets.UTF_8);
            }
        }
        throw new IllegalArgumentException("二维码授权地址缺少参数：" + name);
    }

    private void assertBusinessCode(Runnable action, String expectedCode) {
        assertThatThrownBy(action::run)
                .isInstanceOfSatisfying(BusinessException.class,
                        exception -> assertThat(exception.code()).isEqualTo(expectedCode));
    }
}
