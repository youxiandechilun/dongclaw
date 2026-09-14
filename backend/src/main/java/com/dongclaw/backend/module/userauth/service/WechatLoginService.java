package com.dongclaw.backend.module.userauth.service;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.media.QrCodeDataUriService;
import com.dongclaw.backend.common.security.DigestService;
import com.dongclaw.backend.common.security.IdentityProtection;
import com.dongclaw.backend.common.security.TokenGenerator;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.module.point.service.RegistrationGiftService;
import com.dongclaw.backend.module.security.model.enums.SecurityCredentialPurpose;
import com.dongclaw.backend.module.security.service.SecurityCredentialService;
import com.dongclaw.backend.module.user.model.enums.UserStatus;
import com.dongclaw.backend.module.userauth.mapper.UserAccountMapper;
import com.dongclaw.backend.module.userauth.mapper.WechatLoginMapper;
import com.dongclaw.backend.module.userauth.model.account.UserAuthenticationRecord;
import com.dongclaw.backend.module.userauth.model.account.WechatUserCreation;
import com.dongclaw.backend.module.userauth.model.configuration.RequiredAgreementRecord;
import com.dongclaw.backend.module.userauth.model.configuration.UserAuthConfigurationRecord;
import com.dongclaw.backend.module.userauth.model.enums.WechatLoginStatus;
import com.dongclaw.backend.module.userauth.model.wechat.WechatLoginModels;
import com.dongclaw.backend.module.userauth.provider.WechatOpenPlatformClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class WechatLoginService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");
    private static final int QR_CODE_LIFETIME_SECONDS = 300;

    private final UserAuthConfigurationService configurationService;
    private final WechatLoginMapper wechatLoginMapper;
    private final UserAccountMapper userAccountMapper;
    private final RegistrationGiftService registrationGiftService;
    private final SecurityCredentialService credentialService;
    private final WechatOpenPlatformClient openPlatformClient;
    private final QrCodeDataUriService qrCodeService;
    private final TokenGenerator tokenGenerator;
    private final DigestService digestService;
    private final PublicIdGenerator publicIdGenerator;

    public WechatLoginService(
            UserAuthConfigurationService configurationService,
            WechatLoginMapper wechatLoginMapper,
            UserAccountMapper userAccountMapper,
            RegistrationGiftService registrationGiftService,
            SecurityCredentialService credentialService,
            WechatOpenPlatformClient openPlatformClient,
            QrCodeDataUriService qrCodeService,
            TokenGenerator tokenGenerator,
            DigestService digestService,
            PublicIdGenerator publicIdGenerator) {
        this.configurationService = configurationService;
        this.wechatLoginMapper = wechatLoginMapper;
        this.userAccountMapper = userAccountMapper;
        this.registrationGiftService = registrationGiftService;
        this.credentialService = credentialService;
        this.openPlatformClient = openPlatformClient;
        this.qrCodeService = qrCodeService;
        this.tokenGenerator = tokenGenerator;
        this.digestService = digestService;
        this.publicIdGenerator = publicIdGenerator;
    }

    @Transactional
    public WechatLoginModels.QrCode create(
            WechatLoginModels.CreateRequest request,
            String ipAddress) {
        final UserAuthConfigurationRecord configuration = configurationService.activeRequired();
        if (!configuration.wechatEnabled()) {
            throw unavailable("微信扫码登录当前未启用");
        }
        requireWechatConfiguration(configuration);
        final List<RequiredAgreementRecord> agreements = configurationService
                .requiredAgreements(configuration.id());
        validateAcceptedAgreements(agreements, request.acceptedAgreementVersions());
        final String state = tokenGenerator.generate();
        final String publicId = publicIdGenerator.generate();
        final OffsetDateTime expiresAt = OffsetDateTime.now(BUSINESS_ZONE)
                .plusSeconds(QR_CODE_LIFETIME_SECONDS);
        if (wechatLoginMapper.insert(
                publicId, configuration.id(), digestService.sha256(state),
                IdentityProtection.ipHash(ipAddress), expiresAt) != 1) {
            throw new IllegalStateException("微信扫码登录会话写入异常");
        }
        final WechatLoginModels.Session session = required(publicId);
        for (RequiredAgreementRecord agreement : agreements) {
            if (wechatLoginMapper.insertAgreement(
                    session.id(), agreement.documentKey(), agreement.documentVersion()) != 1) {
                throw new IllegalStateException("微信扫码登录协议快照写入异常");
            }
        }
        final String authorizationUrl = authorizationUrl(configuration, state);
        return new WechatLoginModels.QrCode(
                publicId, qrCodeService.render(authorizationUrl), expiresAt);
    }

    @Transactional
    public void callback(String authorizationCode, String state) {
        validateCallbackParameters(authorizationCode, state);
        final String stateHash = digestService.sha256(state);
        final String codeHash = digestService.sha256(authorizationCode);
        final WechatLoginModels.Session session = wechatLoginMapper
                .findByStateHashForUpdate(stateHash);
        if (session == null) {
            throw new BusinessException(
                    BusinessCode.WECHAT_LOGIN_SESSION_NOT_FOUND,
                    "微信扫码登录会话不存在");
        }
        if (!session.expiresAt().isAfter(OffsetDateTime.now(BUSINESS_ZONE))) {
            throw new BusinessException(
                    BusinessCode.WECHAT_LOGIN_QR_EXPIRED,
                    "微信登录二维码已经过期");
        }
        if (session.status() != WechatLoginStatus.WAITING_SCAN) {
            if (codeHash.equals(session.oauthCodeHash())
                    && (session.status() == WechatLoginStatus.SCANNED
                    || session.status() == WechatLoginStatus.CONFIRMED)) {
                return;
            }
            throw new BusinessException(
                    BusinessCode.WECHAT_LOGIN_ALREADY_USED,
                    "微信登录二维码已经使用");
        }
        final UserAuthConfigurationRecord configuration = configurationService
                .requiredById(session.configurationId());
        requireWechatConfiguration(configuration);
        final WechatLoginModels.Identity identity = exchangeIdentity(
                configuration, authorizationCode);
        final UserAuthenticationRecord user = resolveUser(identity, configuration);
        final OffsetDateTime now = OffsetDateTime.now(BUSINESS_ZONE);
        if (wechatLoginMapper.markScanned(
                session.id(), session.version(), codeHash, identity.openId(), identity.unionId(),
                maskNickname(identity.nickname()), user.id(), now) != 1) {
            throw new BusinessException(
                    BusinessCode.WECHAT_LOGIN_ALREADY_USED,
                    "微信登录二维码已经由其他请求处理");
        }
    }

    private WechatLoginModels.Identity exchangeIdentity(
            UserAuthConfigurationRecord configuration,
            String authorizationCode) {
        final char[] secret = credentialService.resolveActive(
                configuration.wechatCredentialPublicId(),
                SecurityCredentialPurpose.WECHAT_APP_SECRET);
        try {
            return openPlatformClient.exchange(
                    configuration.wechatAppId(), secret, authorizationCode);
        } finally {
            Arrays.fill(secret, '\0');
        }
    }

    private UserAuthenticationRecord resolveUser(
            WechatLoginModels.Identity identity,
            UserAuthConfigurationRecord configuration) {
        final UserAuthenticationRecord byOpenId = userAccountMapper
                .findByWechatOpenId(identity.openId());
        final UserAuthenticationRecord byUnionId = identity.unionId() == null ? null
                : userAccountMapper.findByWechatUnionId(identity.unionId());
        if (byOpenId != null && byUnionId != null && byOpenId.id() != byUnionId.id()) {
            throw new BusinessException(
                    BusinessCode.ACCOUNT_BINDING_CONFLICT,
                    "微信 OpenID 与 UnionID 已关联到不同账号");
        }
        UserAuthenticationRecord user = byOpenId == null ? byUnionId : byOpenId;
        if (user == null) {
            if (!configuration.registrationEnabled() || !configuration.autoRegisterWechat()) {
                throw new BusinessException(
                        BusinessCode.USER_REGISTRATION_DISABLED,
                        "当前微信身份尚未注册，且自动注册未启用");
            }
            user = createUser(identity);
        }
        requireActive(user);
        return user;
    }

    private UserAuthenticationRecord createUser(WechatLoginModels.Identity identity) {
        final String nickname = truncateCodePoints(identity.nickname().strip(), 64);
        if (userAccountMapper.insertWechatUser(new WechatUserCreation(
                publicIdGenerator.generate(), identity.openId(), identity.unionId(),
                nickname, UserStatus.ACTIVE)) != 1) {
            throw new IllegalStateException("微信用户写入异常");
        }
        final UserAuthenticationRecord user = userAccountMapper.findByWechatOpenId(identity.openId());
        if (user == null) {
            throw new IllegalStateException("微信用户写入后无法读取");
        }
        registrationGiftService.initialize(user.id(), user.publicId());
        return user;
    }

    private void validateAcceptedAgreements(
            List<RequiredAgreementRecord> requiredAgreements,
            List<String> acceptedVersions) {
        final Set<String> accepted = new HashSet<>(acceptedVersions);
        for (RequiredAgreementRecord required : requiredAgreements) {
            if (!accepted.contains(required.documentVersion())) {
                throw new BusinessException(
                        BusinessCode.USER_AGREEMENT_REQUIRED,
                        "创建微信登录二维码前必须接受当前要求的协议版本");
            }
        }
    }

    private void requireWechatConfiguration(UserAuthConfigurationRecord configuration) {
        if (!configuration.wechatEnabled()
                || blank(configuration.wechatAppId())
                || blank(configuration.wechatCredentialPublicId())
                || blank(configuration.wechatCallbackUri())) {
            throw new BusinessException(
                    BusinessCode.WECHAT_LOGIN_CONFIG_INVALID,
                    "微信开放平台登录配置不完整");
        }
        final char[] secret = credentialService.resolveActive(
                configuration.wechatCredentialPublicId(),
                SecurityCredentialPurpose.WECHAT_APP_SECRET);
        Arrays.fill(secret, '\0');
    }

    private String authorizationUrl(
            UserAuthConfigurationRecord configuration,
            String state) {
        return "https://open.weixin.qq.com/connect/qrconnect"
                + "?appid=" + encode(configuration.wechatAppId())
                + "&redirect_uri=" + encode(configuration.wechatCallbackUri())
                + "&response_type=code&scope=snsapi_login"
                + "&state=" + encode(state)
                + "#wechat_redirect";
    }

    private void validateCallbackParameters(String authorizationCode, String state) {
        if (blank(authorizationCode) || authorizationCode.length() > 512
                || blank(state) || state.length() > 512) {
            throw new BusinessException(
                    BusinessCode.COMMON_VALIDATION_FAILED,
                    "微信授权回调参数无效");
        }
    }

    private WechatLoginModels.Session required(String publicId) {
        final WechatLoginModels.Session session = wechatLoginMapper.find(publicId);
        if (session == null) {
            throw new IllegalStateException("微信扫码登录会话写入后无法读取");
        }
        return session;
    }

    private void requireActive(UserAuthenticationRecord user) {
        if (user.status() != UserStatus.ACTIVE) {
            throw new BusinessException(BusinessCode.AUTH_FORBIDDEN, "用户账号当前不可用");
        }
    }

    private String maskNickname(String nickname) {
        final String value = nickname.strip();
        final int end = value.offsetByCodePoints(0, 1);
        return value.substring(0, end) + "***";
    }

    private String truncateCodePoints(String value, int maximum) {
        return value.codePointCount(0, value.length()) <= maximum
                ? value
                : value.substring(0, value.offsetByCodePoints(0, maximum));
    }

    private String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private boolean blank(String value) {
        return value == null || value.isBlank();
    }

    private BusinessException unavailable(String message) {
        return new BusinessException(BusinessCode.USER_AUTH_METHOD_UNAVAILABLE, message);
    }
}
