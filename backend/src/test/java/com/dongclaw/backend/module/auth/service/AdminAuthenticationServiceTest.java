package com.dongclaw.backend.module.auth.service;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.security.TokenGenerator;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.module.auth.mapper.AdminAccountMapper;
import com.dongclaw.backend.module.auth.mapper.AdminOperationLogMapper;
import com.dongclaw.backend.module.auth.mapper.AdminSessionMapper;
import com.dongclaw.backend.module.auth.model.enums.AdminOperationEventType;
import com.dongclaw.backend.module.auth.model.enums.AdminStatus;
import com.dongclaw.backend.module.auth.model.record.AdminAccountRecord;
import com.dongclaw.backend.module.auth.model.record.AdminOperationLogCreation;
import com.dongclaw.backend.module.auth.model.record.AdminSessionCreation;
import com.dongclaw.backend.module.auth.model.record.AdminSessionRecord;
import com.dongclaw.backend.module.auth.model.record.AdminSessionRotation;
import com.dongclaw.backend.module.auth.model.request.AdminLoginRequest;
import com.dongclaw.backend.module.auth.support.AdminAuthPolicy;
import com.dongclaw.backend.module.auth.support.AdminRefreshCredentials;
import com.dongclaw.backend.module.auth.support.AdminSessionIssuance;
import com.dongclaw.backend.module.security.service.SecurityEventService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.OffsetDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminAuthenticationServiceTest {

    private static final String ADMIN_PUBLIC_ID = "01K00000000000000000000000";
    private static final String SESSION_PUBLIC_ID = "01K00000000000000000000001";
    private static final String LOG_PUBLIC_ID = "01K00000000000000000000002";

    @Mock
    private AdminAccountMapper adminAccountMapper;
    @Mock
    private AdminSessionMapper adminSessionMapper;
    @Mock
    private AdminOperationLogMapper adminOperationLogMapper;
    @Mock
    private AdminLoginFailureService adminLoginFailureService;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private PublicIdGenerator publicIdGenerator;
    @Mock
    private SecurityEventService securityEventService;

    private TokenGenerator tokenGenerator;
    private AdminAuthenticationService service;

    @BeforeEach
    void setUp() {
        tokenGenerator = new TokenGenerator();
        service = new AdminAuthenticationService(
                adminAccountMapper,
                adminSessionMapper,
                adminOperationLogMapper,
                adminLoginFailureService,
                passwordEncoder,
                tokenGenerator,
                publicIdGenerator,
                securityEventService);
    }

    @Test
    void shouldCreateSessionAfterValidLogin() {
        final AdminAccountRecord account = activeAccount();
        when(adminOperationLogMapper.countByEventTypeAndIpSince(
                eq(AdminOperationEventType.LOGIN_FAILURE), eq("127.0.0.1"), any())).thenReturn(0L);
        when(adminAccountMapper.findByUsername("admin")).thenReturn(account);
        when(passwordEncoder.matches("password-123", account.passwordHash())).thenReturn(true);
        when(publicIdGenerator.generate()).thenReturn(SESSION_PUBLIC_ID, LOG_PUBLIC_ID);
        when(adminSessionMapper.insert(any())).thenReturn(1);
        when(adminAccountMapper.markLoginSucceeded(eq(account.id()), any())).thenReturn(1);
        when(adminOperationLogMapper.insert(any())).thenReturn(1);

        final AdminSessionIssuance issuance = service.login(
                new AdminLoginRequest("admin", "password-123"),
                "127.0.0.1");

        assertThat(issuance.response().administratorId()).isEqualTo(ADMIN_PUBLIC_ID);
        assertThat(issuance.response().displayName()).isEqualTo("管理员");
        assertThat(issuance.response().accessToken()).hasSize(43);
        assertThat(issuance.refreshToken()).hasSize(43);
        assertThat(issuance.csrfToken()).hasSize(43);
        final ArgumentCaptor<AdminSessionCreation> creation = ArgumentCaptor.forClass(AdminSessionCreation.class);
        verify(adminSessionMapper).insert(creation.capture());
        assertThat(creation.getValue().accessTokenHash()).hasSize(64);
        assertThat(creation.getValue().accessTokenHash()).isNotEqualTo(issuance.response().accessToken());
        verify(adminLoginFailureService, never()).recordKnownAccountFailure(any(), any());
    }

    @Test
    void shouldRecordUnknownAccountAndRejectLogin() {
        when(adminOperationLogMapper.countByEventTypeAndIpSince(
                eq(AdminOperationEventType.LOGIN_FAILURE), eq("127.0.0.1"), any())).thenReturn(0L);
        when(adminAccountMapper.findByUsername("missing")).thenReturn(null);

        assertThatThrownBy(() -> service.login(
                new AdminLoginRequest("missing", "password-123"),
                "127.0.0.1"))
                .isInstanceOfSatisfying(BusinessException.class, exception ->
                        assertThat(exception.code()).isEqualTo(BusinessCode.AUTH_INVALID_CREDENTIALS));
        verify(adminLoginFailureService).recordUnknownAccountFailure("127.0.0.1");
    }

    @Test
    void shouldRejectExpiredAccessToken() {
        final String accessToken = tokenGenerator.generate();
        when(adminSessionMapper.findByAccessTokenHash(tokenGenerator.hash(accessToken)))
                .thenReturn(sessionRecord(
                        tokenGenerator.hash("csrf-token"),
                        OffsetDateTime.now().minusMinutes(1),
                        OffsetDateTime.now().plusDays(1)));

        assertThatThrownBy(() -> service.authenticateAccessToken(accessToken))
                .isInstanceOfSatisfying(BusinessException.class, exception ->
                        assertThat(exception.code()).isEqualTo(BusinessCode.AUTH_TOKEN_EXPIRED));
    }

    @Test
    void shouldRejectRefreshWhenCsrfHeaderDiffersFromCookie() {
        final AdminRefreshCredentials credentials = new AdminRefreshCredentials(
                "refresh-token",
                "csrf-cookie",
                "csrf-header");

        assertThatThrownBy(() -> service.refresh(credentials, "127.0.0.1"))
                .isInstanceOfSatisfying(BusinessException.class, exception ->
                        assertThat(exception.code()).isEqualTo(BusinessCode.AUTH_FORBIDDEN));
        verify(adminSessionMapper, never()).findByRefreshTokenHash(any());
    }

    @Test
    void shouldRotateTokensDuringRefresh() {
        final String refreshToken = "refresh-token";
        final String csrfToken = "csrf-token";
        final AdminSessionRecord session = sessionRecord(
                tokenGenerator.hash(csrfToken),
                OffsetDateTime.now().plusMinutes(5),
                OffsetDateTime.now().plusDays(1));
        when(adminSessionMapper.findByRefreshTokenHash(tokenGenerator.hash(refreshToken))).thenReturn(session);
        when(adminSessionMapper.rotateTokens(any())).thenReturn(1);
        when(publicIdGenerator.generate()).thenReturn(LOG_PUBLIC_ID);
        when(adminOperationLogMapper.insert(any())).thenReturn(1);

        final AdminSessionIssuance issuance = service.refresh(
                new AdminRefreshCredentials(refreshToken, csrfToken, csrfToken),
                "127.0.0.1");

        assertThat(issuance.response().administratorId()).isEqualTo(ADMIN_PUBLIC_ID);
        assertThat(issuance.refreshToken()).isNotEqualTo(refreshToken);
        final ArgumentCaptor<AdminSessionRotation> rotation = ArgumentCaptor.forClass(AdminSessionRotation.class);
        verify(adminSessionMapper).rotateTokens(rotation.capture());
        assertThat(rotation.getValue().expectedRefreshTokenHash()).isEqualTo(tokenGenerator.hash(refreshToken));
        assertThat(rotation.getValue().refreshTokenHash()).isEqualTo(tokenGenerator.hash(issuance.refreshToken()));
    }

    @Test
    void shouldRevokeOtherSessionsWithoutRevokingCurrentSession() {
        when(publicIdGenerator.generate()).thenReturn(LOG_PUBLIC_ID);
        when(adminOperationLogMapper.insert(any(AdminOperationLogCreation.class))).thenReturn(1);
        final AdminPrincipal principal = new AdminPrincipal(
                11L,
                21L,
                ADMIN_PUBLIC_ID,
                "管理员",
                "access-token",
                OffsetDateTime.now().plusMinutes(5));

        service.logoutOtherSessions(principal, "127.0.0.1");

        verify(adminSessionMapper).revokeOthers(eq(11L), eq(21L), any());
        verify(adminSessionMapper, never()).revokeById(anyLong(), any());
    }

    @Test
    void shouldRejectLogoutWhenSessionWasAlreadyRevoked() {
        final AdminPrincipal principal = new AdminPrincipal(
                11L,
                21L,
                ADMIN_PUBLIC_ID,
                "管理员",
                "access-token",
                OffsetDateTime.now().plusMinutes(5));
        when(adminSessionMapper.revokeById(eq(21L), any())).thenReturn(0);

        assertThatThrownBy(() -> service.logout(principal, "127.0.0.1"))
                .isInstanceOfSatisfying(BusinessException.class, exception ->
                        assertThat(exception.code()).isEqualTo(BusinessCode.AUTH_REQUIRED));
        verify(adminOperationLogMapper, never()).insert(any());
    }

    @Test
    void shouldRateLimitRepeatedLoginFailuresByIp() {
        when(adminOperationLogMapper.countByEventTypeAndIpSince(
                eq(AdminOperationEventType.LOGIN_FAILURE), eq("127.0.0.1"), any()))
                .thenReturn(AdminAuthPolicy.MAX_LOGIN_FAILURES_PER_IP);

        assertThatThrownBy(() -> service.login(
                new AdminLoginRequest("admin", "password-123"),
                "127.0.0.1"))
                .isInstanceOfSatisfying(BusinessException.class, exception ->
                        assertThat(exception.code()).isEqualTo(BusinessCode.SYSTEM_RATE_LIMITED));
        verify(adminAccountMapper, never()).findByUsername(any());
    }

    private AdminAccountRecord activeAccount() {
        return new AdminAccountRecord(
                11L,
                ADMIN_PUBLIC_ID,
                "admin",
                "password-hash",
                "管理员",
                AdminStatus.ACTIVE,
                0,
                null,
                null,
                0);
    }

    private AdminSessionRecord sessionRecord(
            String csrfTokenHash,
            OffsetDateTime accessExpiresAt,
            OffsetDateTime refreshExpiresAt) {
        return new AdminSessionRecord(
                21L,
                SESSION_PUBLIC_ID,
                11L,
                ADMIN_PUBLIC_ID,
                "管理员",
                AdminStatus.ACTIVE,
                csrfTokenHash,
                accessExpiresAt,
                refreshExpiresAt,
                null);
    }
}
