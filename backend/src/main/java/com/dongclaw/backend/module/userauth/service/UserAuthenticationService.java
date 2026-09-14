package com.dongclaw.backend.module.userauth.service;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.security.TokenGenerator;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.UserPrincipal;
import com.dongclaw.backend.module.message.model.exception.VerificationCodeException;
import com.dongclaw.backend.module.message.service.MessageAvailabilityService;
import com.dongclaw.backend.module.message.service.VerificationCodeService;
import com.dongclaw.backend.module.point.service.RegistrationGiftService;
import com.dongclaw.backend.module.security.model.enums.SecurityEventEnums.AuthenticationMethod;
import com.dongclaw.backend.module.security.model.enums.SecurityEventEnums.LoginOutcome;
import com.dongclaw.backend.module.security.model.enums.SecurityEventEnums.PrincipalType;
import com.dongclaw.backend.module.security.service.SecurityEventService;
import com.dongclaw.backend.module.user.model.enums.UserStatus;
import com.dongclaw.backend.module.userauth.mapper.UserAccountMapper;
import com.dongclaw.backend.module.userauth.mapper.UserSessionMapper;
import com.dongclaw.backend.module.userauth.model.account.AgreementAcceptanceCreation;
import com.dongclaw.backend.module.userauth.model.account.PhoneUserCreation;
import com.dongclaw.backend.module.userauth.model.account.UserAuthenticationRecord;
import com.dongclaw.backend.module.userauth.model.configuration.RequiredAgreementRecord;
import com.dongclaw.backend.module.userauth.model.configuration.UserAuthConfigurationRecord;
import com.dongclaw.backend.module.userauth.model.request.CompleteRegistrationRequest;
import com.dongclaw.backend.module.userauth.model.request.PhoneLoginRequest;
import com.dongclaw.backend.module.userauth.model.request.RefreshUserSessionRequest;
import com.dongclaw.backend.module.userauth.model.response.UserProfileResponse;
import com.dongclaw.backend.module.userauth.model.response.UserSessionResponse;
import com.dongclaw.backend.module.userauth.model.session.UserSessionRecord;
import com.dongclaw.backend.module.userauth.model.session.UserSessionRotation;
import com.dongclaw.backend.module.userauth.model.session.UserSessionTokens;
import com.dongclaw.backend.module.userauth.model.session.UserSessionIssuance;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class UserAuthenticationService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    private final UserAuthConfigurationService configurationService;
    private final MessageAvailabilityService messageAvailabilityService;
    private final VerificationCodeService verificationCodeService;
    private final UserAccountMapper userAccountMapper;
    private final UserSessionMapper userSessionMapper;
    private final RegistrationGiftService registrationGiftService;
    private final UserSessionIssuanceService sessionIssuanceService;
    private final TokenGenerator tokenGenerator;
    private final PublicIdGenerator publicIdGenerator;
    private final SecurityEventService securityEventService;

    public UserAuthenticationService(
            UserAuthConfigurationService configurationService,
            MessageAvailabilityService messageAvailabilityService,
            VerificationCodeService verificationCodeService,
            UserAccountMapper userAccountMapper,
            UserSessionMapper userSessionMapper,
            RegistrationGiftService registrationGiftService,
            UserSessionIssuanceService sessionIssuanceService,
            TokenGenerator tokenGenerator,
            PublicIdGenerator publicIdGenerator,
            SecurityEventService securityEventService) {
        this.configurationService = configurationService;
        this.messageAvailabilityService = messageAvailabilityService;
        this.verificationCodeService = verificationCodeService;
        this.userAccountMapper = userAccountMapper;
        this.userSessionMapper = userSessionMapper;
        this.registrationGiftService = registrationGiftService;
        this.sessionIssuanceService = sessionIssuanceService;
        this.tokenGenerator = tokenGenerator;
        this.publicIdGenerator = publicIdGenerator;
        this.securityEventService = securityEventService;
    }

    @Transactional(noRollbackFor = VerificationCodeException.class)
    public UserSessionResponse loginByPhone(PhoneLoginRequest request, String ipAddress) {
        final UserAuthConfigurationRecord configuration = configurationService.activeRequired();
        if (!configuration.smsEnabled() || !messageAvailabilityService.isSmsVerificationAvailable()) {
            throw unavailable("手机号验证码登录当前不可用");
        }
        validateAcceptedAgreements(configuration.id(), request.acceptedAgreementVersions());
        UserAuthenticationRecord user = userAccountMapper.findByPhone(request.phoneNumber());
        if (user == null && (!configuration.registrationEnabled() || !configuration.autoRegisterPhone())) {
            throw new BusinessException(
                    BusinessCode.USER_REGISTRATION_DISABLED,
                    "当前手机号尚未注册，且自动注册未启用");
        }
        if (user != null) {
            requireActive(user);
        }
        verificationCodeService.verifyAndConsume(
                request.phoneNumber(),
                com.dongclaw.backend.module.message.model.enums.VerificationPurpose.LOGIN,
                request.verificationCode());
        if (user == null) {
            user = createPhoneUser(request.phoneNumber());
        }
        requireActive(user);
        persistAcceptedAgreements(configuration.id(), user.id());
        final OffsetDateTime now = OffsetDateTime.now(BUSINESS_ZONE);
        if (userAccountMapper.markLogin(user.id(), user.version(), now) != 1) {
            throw new BusinessException(
                    BusinessCode.COMMON_VERSION_CONFLICT,
                    "用户状态已经变化，请重新登录");
        }
        final UserAuthenticationRecord loggedIn = userAccountMapper.findById(user.id());
        final UserSessionIssuance issuance = sessionIssuanceService.issue(
                loggedIn, configuration, ipAddress, now);
        securityEventService.recordLogin(
                PrincipalType.USER, loggedIn.publicId(),
                AuthenticationMethod.PHONE_VERIFICATION_CODE,
                LoginOutcome.SUCCESS, BusinessCode.COMMON_SUCCESS, ipAddress);
        return issuance.response();
    }

    @Transactional
    public UserSessionResponse refresh(RefreshUserSessionRequest request, String ipAddress) {
        final UserAuthConfigurationRecord configuration = configurationService.activeRequired();
        final String expectedHash = tokenGenerator.hash(request.refreshToken());
        final UserSessionRecord session = userSessionMapper.findByRefreshTokenHashForUpdate(expectedHash);
        validateRefreshSession(session);
        final OffsetDateTime now = OffsetDateTime.now(BUSINESS_ZONE);
        final UserSessionTokens tokens = sessionIssuanceService.tokens(configuration, now);
        final UserSessionRotation rotation = new UserSessionRotation(
                session.sessionId(), expectedHash, tokenGenerator.hash(tokens.accessToken()),
                tokenGenerator.hash(tokens.refreshToken()), tokens.accessExpiresAt(),
                tokens.refreshExpiresAt(), now.plusSeconds(configuration.inactiveSessionSeconds()),
                now, session.version());
        if (userSessionMapper.rotate(rotation) != 1) {
            throw new BusinessException(
                    BusinessCode.COMMON_IDEMPOTENCY_CONFLICT,
                    "刷新令牌已经使用，请重新登录");
        }
        return sessionIssuanceService.response(sessionUser(session), tokens);
    }

    @Transactional
    public UserPrincipal authenticateAccessToken(String accessToken) {
        if (!StringUtils.hasText(accessToken)) {
            throw new BusinessException(BusinessCode.AUTH_REQUIRED, "需要用户登录");
        }
        final UserSessionRecord session = userSessionMapper.findByAccessTokenHash(
                tokenGenerator.hash(accessToken));
        validateAccessSession(session);
        final OffsetDateTime now = OffsetDateTime.now(BUSINESS_ZONE);
        final long inactiveSessionSeconds = Math.max(
                1L,
                Duration.between(
                        session.lastUsedAt(), session.inactiveExpiresAt()).getSeconds());
        if (userSessionMapper.touch(
                session.sessionId(),
                now,
                now.plusSeconds(inactiveSessionSeconds)) != 1) {
            throw new BusinessException(BusinessCode.AUTH_REQUIRED, "用户会话已经失效");
        }
        return new UserPrincipal(
                session.userId(),
                session.sessionId(),
                session.userPublicId(),
                session.sessionPublicId(),
                session.accessExpiresAt());
    }

    @Transactional
    public void logout(UserPrincipal principal) {
        if (userSessionMapper.revoke(
                principal.sessionId(), OffsetDateTime.now(BUSINESS_ZONE)) != 1) {
            throw new BusinessException(BusinessCode.AUTH_REQUIRED, "用户会话已经失效");
        }
    }

    public UserProfileResponse current(UserPrincipal principal) {
        final UserAuthenticationRecord user = userAccountMapper.findById(principal.userId());
        if (user == null) {
            throw new BusinessException(BusinessCode.USER_NOT_FOUND, "用户不存在");
        }
        return sessionIssuanceService.profile(user);
    }

    @Transactional
    public UserProfileResponse completeRegistration(
            UserPrincipal principal,
            CompleteRegistrationRequest request) {
        if (request.avatarResourceId() != null) {
            throw new BusinessException(
                    BusinessCode.COMMON_RESOURCE_NOT_FOUND,
                    "指定头像资源尚不可用");
        }
        final UserAuthenticationRecord user = userAccountMapper.findById(principal.userId());
        requireActive(user);
        if (userAccountMapper.completeProfile(
                user.id(), user.version(), request.nickname().strip(), null) != 1) {
            throw new BusinessException(
                    BusinessCode.COMMON_VERSION_CONFLICT,
                    "用户资料已经变化，请刷新后重试");
        }
        return sessionIssuanceService.profile(userAccountMapper.findById(user.id()));
    }

    private UserAuthenticationRecord createPhoneUser(String phoneNumber) {
        final String publicId = publicIdGenerator.generate();
        if (userAccountMapper.insertPhoneUser(new PhoneUserCreation(
                publicId, phoneNumber, UserStatus.ACTIVE)) != 1) {
            throw new IllegalStateException("手机号用户写入异常");
        }
        final UserAuthenticationRecord user = userAccountMapper.findByPhone(phoneNumber);
        if (user == null) {
            throw new IllegalStateException("手机号用户写入后无法读取");
        }
        registrationGiftService.initialize(user.id(), user.publicId());
        return user;
    }

    private void validateAcceptedAgreements(long configurationId, List<String> acceptedVersions) {
        final Set<String> accepted = new HashSet<>(acceptedVersions);
        for (RequiredAgreementRecord required : configurationService.requiredAgreements(configurationId)) {
            if (!accepted.contains(required.documentVersion())) {
                throw new BusinessException(
                        BusinessCode.USER_AGREEMENT_REQUIRED,
                        "登录前必须接受当前要求的协议版本");
            }
        }
    }

    private void persistAcceptedAgreements(long configurationId, long userId) {
        final OffsetDateTime now = OffsetDateTime.now(BUSINESS_ZONE);
        for (RequiredAgreementRecord agreement : configurationService.requiredAgreements(configurationId)) {
            userAccountMapper.insertAgreementAcceptance(new AgreementAcceptanceCreation(
                    publicIdGenerator.generate(), userId, agreement.documentKey(),
                    agreement.documentVersion(), now));
        }
    }

    private void validateAccessSession(UserSessionRecord session) {
        if (session == null || session.revokedAt() != null) {
            throw new BusinessException(BusinessCode.AUTH_REQUIRED, "用户会话无效");
        }
        requireActive(sessionUser(session));
        final OffsetDateTime now = OffsetDateTime.now(BUSINESS_ZONE);
        if (!session.accessExpiresAt().isAfter(now)) {
            throw new BusinessException(BusinessCode.AUTH_TOKEN_EXPIRED, "访问令牌已经过期");
        }
        if (!session.inactiveExpiresAt().isAfter(now)) {
            throw new BusinessException(BusinessCode.AUTH_TOKEN_EXPIRED, "用户会话因长期未使用而失效");
        }
    }

    private void validateRefreshSession(UserSessionRecord session) {
        if (session == null || session.revokedAt() != null) {
            throw new BusinessException(BusinessCode.AUTH_REQUIRED, "刷新令牌无效");
        }
        requireActive(sessionUser(session));
        final OffsetDateTime now = OffsetDateTime.now(BUSINESS_ZONE);
        if (!session.refreshExpiresAt().isAfter(now) || !session.inactiveExpiresAt().isAfter(now)) {
            throw new BusinessException(BusinessCode.AUTH_TOKEN_EXPIRED, "刷新令牌已经过期");
        }
    }

    private void requireActive(UserAuthenticationRecord user) {
        if (user == null) {
            throw new BusinessException(BusinessCode.USER_NOT_FOUND, "用户不存在");
        }
        if (user.status() != UserStatus.ACTIVE) {
            throw new BusinessException(BusinessCode.AUTH_FORBIDDEN, "用户账号当前不可用");
        }
    }

    private UserAuthenticationRecord sessionUser(UserSessionRecord session) {
        return new UserAuthenticationRecord(
                session.userId(), session.userPublicId(), session.phone(), session.nickname(),
                session.avatarResourcePublicId(), session.userStatus(), session.profileCompleted(),
                null, 0);
    }

    private BusinessException unavailable(String message) {
        return new BusinessException(BusinessCode.USER_AUTH_METHOD_UNAVAILABLE, message);
    }
}
