package com.dongclaw.backend.module.auth.service;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.security.TokenGenerator;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.module.auth.mapper.AdminAccountMapper;
import com.dongclaw.backend.module.auth.mapper.AdminOperationLogMapper;
import com.dongclaw.backend.module.auth.mapper.AdminSessionMapper;
import com.dongclaw.backend.module.auth.model.enums.AdminOperationEventType;
import com.dongclaw.backend.module.auth.model.enums.AdminResourceType;
import com.dongclaw.backend.module.auth.model.enums.AdminStatus;
import com.dongclaw.backend.module.auth.model.record.AdminAccountRecord;
import com.dongclaw.backend.module.auth.model.record.AdminOperationLogCreation;
import com.dongclaw.backend.module.auth.model.record.AdminSessionCreation;
import com.dongclaw.backend.module.auth.model.record.AdminSessionRecord;
import com.dongclaw.backend.module.auth.model.record.AdminSessionRotation;
import com.dongclaw.backend.module.auth.model.request.AdminLoginRequest;
import com.dongclaw.backend.module.auth.model.response.AdminSessionResponse;
import com.dongclaw.backend.module.auth.support.AdminAuthPolicy;
import com.dongclaw.backend.module.auth.support.AdminRefreshCredentials;
import com.dongclaw.backend.module.auth.support.AdminSessionIssuance;
import com.dongclaw.backend.module.auth.support.AdminSessionTokens;
import com.dongclaw.backend.module.security.model.enums.SecurityEventEnums.AuthenticationMethod;
import com.dongclaw.backend.module.security.model.enums.SecurityEventEnums.LoginOutcome;
import com.dongclaw.backend.module.security.model.enums.SecurityEventEnums.PrincipalType;
import com.dongclaw.backend.module.security.model.enums.SecurityEventEnums.RiskEventType;
import com.dongclaw.backend.module.security.model.enums.SecurityRiskLevel;
import com.dongclaw.backend.module.security.service.SecurityEventService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.OffsetDateTime;
import java.time.ZoneId;

@Service
public class AdminAuthenticationService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    private final AdminAccountMapper adminAccountMapper;
    private final AdminSessionMapper adminSessionMapper;
    private final AdminOperationLogMapper adminOperationLogMapper;
    private final AdminLoginFailureService adminLoginFailureService;
    private final PasswordEncoder passwordEncoder;
    private final TokenGenerator adminTokenGenerator;
    private final PublicIdGenerator publicIdGenerator;
    private final SecurityEventService securityEventService;

    public AdminAuthenticationService(
            AdminAccountMapper adminAccountMapper,
            AdminSessionMapper adminSessionMapper,
            AdminOperationLogMapper adminOperationLogMapper,
            AdminLoginFailureService adminLoginFailureService,
            PasswordEncoder passwordEncoder,
            TokenGenerator adminTokenGenerator,
            PublicIdGenerator publicIdGenerator,
            SecurityEventService securityEventService) {
        this.adminAccountMapper = adminAccountMapper;
        this.adminSessionMapper = adminSessionMapper;
        this.adminOperationLogMapper = adminOperationLogMapper;
        this.adminLoginFailureService = adminLoginFailureService;
        this.passwordEncoder = passwordEncoder;
        this.adminTokenGenerator = adminTokenGenerator;
        this.publicIdGenerator = publicIdGenerator;
        this.securityEventService = securityEventService;
    }

    @Transactional
    public AdminSessionIssuance login(AdminLoginRequest request, String ipAddress) {
        enforceLoginRateLimit(ipAddress);
        final AdminAccountRecord account = adminAccountMapper.findByUsername(request.username());
        if (account == null) {
            adminLoginFailureService.recordUnknownAccountFailure(ipAddress);
            throw new BusinessException(BusinessCode.AUTH_INVALID_CREDENTIALS, "管理员登录名或口令错误");
        }
        if (account.status() != AdminStatus.ACTIVE) {
            adminLoginFailureService.recordForbiddenAccount(account, ipAddress);
            throw new BusinessException(BusinessCode.AUTH_FORBIDDEN, "管理员账号当前不可用");
        }
        final OffsetDateTime now = OffsetDateTime.now(BUSINESS_ZONE);
        if (account.lockedUntil() != null && account.lockedUntil().isAfter(now)) {
            adminLoginFailureService.recordLockedAccountFailure(account, ipAddress);
            throw new BusinessException(BusinessCode.AUTH_INVALID_CREDENTIALS, "登录失败次数过多，请稍后重试");
        }
        if (!passwordEncoder.matches(request.password(), account.passwordHash())) {
            adminLoginFailureService.recordKnownAccountFailure(account, ipAddress);
            throw new BusinessException(BusinessCode.AUTH_INVALID_CREDENTIALS, "管理员登录名或口令错误");
        }
        return createSession(account, ipAddress, now);
    }

    public AdminPrincipal authenticateAccessToken(String accessToken) {
        if (!StringUtils.hasText(accessToken)) {
            throw new BusinessException(BusinessCode.AUTH_REQUIRED, "需要管理员登录");
        }
        final AdminSessionRecord session = adminSessionMapper.findByAccessTokenHash(
                adminTokenGenerator.hash(accessToken));
        if (session == null || session.revokedAt() != null) {
            throw new BusinessException(BusinessCode.AUTH_REQUIRED, "管理员会话无效");
        }
        if (session.administratorStatus() != AdminStatus.ACTIVE) {
            throw new BusinessException(BusinessCode.AUTH_FORBIDDEN, "管理员账号当前不可用");
        }
        if (!session.accessExpiresAt().isAfter(OffsetDateTime.now(BUSINESS_ZONE))) {
            throw new BusinessException(BusinessCode.AUTH_TOKEN_EXPIRED, "访问令牌已经过期");
        }
        return new AdminPrincipal(
                session.administratorId(),
                session.sessionId(),
                session.administratorPublicId(),
                session.displayName(),
                accessToken,
                session.accessExpiresAt());
    }

    @Transactional
    public AdminSessionIssuance refresh(AdminRefreshCredentials credentials, String ipAddress) {
        validateRefreshCredentials(credentials);
        final String expectedRefreshHash = adminTokenGenerator.hash(credentials.refreshToken());
        final AdminSessionRecord session = adminSessionMapper.findByRefreshTokenHash(expectedRefreshHash);
        validateRefreshSession(session, credentials);
        final OffsetDateTime now = OffsetDateTime.now(BUSINESS_ZONE);
        final AdminSessionTokens tokens = issueTokens(now);
        final AdminSessionRotation rotation = new AdminSessionRotation(
                session.sessionId(),
                expectedRefreshHash,
                adminTokenGenerator.hash(tokens.accessToken()),
                adminTokenGenerator.hash(tokens.refreshToken()),
                adminTokenGenerator.hash(tokens.csrfToken()),
                tokens.accessExpiresAt(),
                tokens.refreshExpiresAt(),
                now);
        if (adminSessionMapper.rotateTokens(rotation) != 1) {
            throw new BusinessException(BusinessCode.COMMON_IDEMPOTENCY_CONFLICT, "会话已经被刷新，请重新登录");
        }
        insertOperationLog(
                session.administratorId(),
                AdminOperationEventType.TOKEN_REFRESH,
                session.sessionPublicId(),
                ipAddress);
        return issuance(
                session.administratorPublicId(),
                session.displayName(),
                tokens);
    }

    @Transactional
    public void logout(AdminPrincipal principal, String ipAddress) {
        if (adminSessionMapper.revokeById(principal.sessionId(), OffsetDateTime.now(BUSINESS_ZONE)) != 1) {
            throw new BusinessException(BusinessCode.AUTH_REQUIRED, "管理员会话已经失效");
        }
        insertOperationLog(
                principal.administratorId(),
                AdminOperationEventType.LOGOUT,
                null,
                ipAddress);
    }

    @Transactional
    public void logoutOtherSessions(AdminPrincipal principal, String ipAddress) {
        adminSessionMapper.revokeOthers(
                principal.administratorId(),
                principal.sessionId(),
                OffsetDateTime.now(BUSINESS_ZONE));
        insertOperationLog(
                principal.administratorId(),
                AdminOperationEventType.LOGOUT_OTHERS,
                null,
                ipAddress);
    }

    public AdminSessionResponse current(AdminPrincipal principal) {
        return new AdminSessionResponse(
                principal.administratorPublicId(),
                principal.displayName(),
                principal.accessToken(),
                principal.accessExpiresAt());
    }

    private AdminSessionIssuance createSession(
            AdminAccountRecord account,
            String ipAddress,
            OffsetDateTime now) {
        final AdminSessionTokens tokens = issueTokens(now);
        final String sessionPublicId = publicIdGenerator.generate();
        final AdminSessionCreation creation = new AdminSessionCreation(
                sessionPublicId,
                account.id(),
                adminTokenGenerator.hash(tokens.accessToken()),
                adminTokenGenerator.hash(tokens.refreshToken()),
                adminTokenGenerator.hash(tokens.csrfToken()),
                tokens.accessExpiresAt(),
                tokens.refreshExpiresAt(),
                now);
        if (adminSessionMapper.insert(creation) != 1
                || adminAccountMapper.markLoginSucceeded(account.id(), now) != 1) {
            throw new IllegalStateException("管理员登录会话创建异常");
        }
        insertOperationLog(account.id(), AdminOperationEventType.LOGIN_SUCCESS, sessionPublicId, ipAddress);
        securityEventService.recordSuccessfulAdministratorLogin(account.publicId(), ipAddress);
        return issuance(account.publicId(), account.displayName(), tokens);
    }

    private AdminSessionTokens issueTokens(OffsetDateTime now) {
        return new AdminSessionTokens(
                adminTokenGenerator.generate(),
                adminTokenGenerator.generate(),
                adminTokenGenerator.generate(),
                now.plus(AdminAuthPolicy.ACCESS_TOKEN_LIFETIME),
                now.plus(AdminAuthPolicy.REFRESH_TOKEN_LIFETIME));
    }

    private AdminSessionIssuance issuance(
            String administratorPublicId,
            String displayName,
            AdminSessionTokens tokens) {
        final AdminSessionResponse response = new AdminSessionResponse(
                administratorPublicId,
                displayName,
                tokens.accessToken(),
                tokens.accessExpiresAt());
        return new AdminSessionIssuance(response, tokens.refreshToken(), tokens.csrfToken());
    }

    private void enforceLoginRateLimit(String ipAddress) {
        final OffsetDateTime since = OffsetDateTime.now(BUSINESS_ZONE).minus(AdminAuthPolicy.LOGIN_RATE_WINDOW);
        final long failures = adminOperationLogMapper.countByEventTypeAndIpSince(
                AdminOperationEventType.LOGIN_FAILURE,
                ipAddress,
                since);
        if (failures >= AdminAuthPolicy.MAX_LOGIN_FAILURES_PER_IP) {
            securityEventService.recordLoginIndependent(
                    PrincipalType.ADMINISTRATOR, null, AuthenticationMethod.ADMIN_PASSWORD,
                    LoginOutcome.BLOCKED, BusinessCode.SYSTEM_RATE_LIMITED, ipAddress);
            securityEventService.recordRisk(
                    RiskEventType.ADMIN_IP_RATE_LIMIT, SecurityRiskLevel.HIGH,
                    "IP", com.dongclaw.backend.common.security.IdentityProtection.maskIp(ipAddress),
                    BusinessCode.SYSTEM_RATE_LIMITED, null);
            throw new BusinessException(BusinessCode.SYSTEM_RATE_LIMITED, "登录请求过于频繁，请稍后重试");
        }
    }

    private void validateRefreshCredentials(AdminRefreshCredentials credentials) {
        if (!StringUtils.hasText(credentials.refreshToken())) {
            throw new BusinessException(BusinessCode.AUTH_REQUIRED, "缺少刷新会话凭据");
        }
        if (!StringUtils.hasText(credentials.csrfCookieToken())
                || !StringUtils.hasText(credentials.csrfHeaderToken())
                || !constantTimeEquals(credentials.csrfCookieToken(), credentials.csrfHeaderToken())) {
            throw new BusinessException(BusinessCode.AUTH_FORBIDDEN, "刷新会话的 CSRF 校验失败");
        }
    }

    private void validateRefreshSession(
            AdminSessionRecord session,
            AdminRefreshCredentials credentials) {
        if (session == null || session.revokedAt() != null) {
            throw new BusinessException(BusinessCode.AUTH_REQUIRED, "刷新会话无效");
        }
        if (session.administratorStatus() != AdminStatus.ACTIVE) {
            throw new BusinessException(BusinessCode.AUTH_FORBIDDEN, "管理员账号当前不可用");
        }
        if (!session.refreshExpiresAt().isAfter(OffsetDateTime.now(BUSINESS_ZONE))) {
            throw new BusinessException(BusinessCode.AUTH_TOKEN_EXPIRED, "刷新会话已经过期");
        }
        if (!adminTokenGenerator.matches(credentials.csrfCookieToken(), session.csrfTokenHash())) {
            throw new BusinessException(BusinessCode.AUTH_FORBIDDEN, "刷新会话的 CSRF 校验失败");
        }
    }

    private boolean constantTimeEquals(String first, String second) {
        return MessageDigest.isEqual(
                first.getBytes(StandardCharsets.UTF_8),
                second.getBytes(StandardCharsets.UTF_8));
    }

    private void insertOperationLog(
            long administratorId,
            AdminOperationEventType eventType,
            String sessionPublicId,
            String ipAddress) {
        final AdminOperationLogCreation log = new AdminOperationLogCreation(
                publicIdGenerator.generate(),
                administratorId,
                eventType,
                AdminResourceType.ADMIN_SESSION,
                sessionPublicId,
                BusinessCode.COMMON_SUCCESS,
                RequestContext.requestId(),
                ipAddress);
        if (adminOperationLogMapper.insert(log) != 1) {
            throw new IllegalStateException("管理员操作日志写入异常");
        }
    }
}
