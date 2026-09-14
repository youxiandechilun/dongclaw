package com.dongclaw.backend.module.auth.mapper;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.module.auth.model.enums.AdminOperationEventType;
import com.dongclaw.backend.module.auth.model.enums.AdminResourceType;
import com.dongclaw.backend.module.auth.model.enums.AdminRoleCode;
import com.dongclaw.backend.module.auth.model.enums.AdminStatus;
import com.dongclaw.backend.module.auth.model.record.AdminAccountCreation;
import com.dongclaw.backend.module.auth.model.record.AdminAccountRecord;
import com.dongclaw.backend.module.auth.model.record.AdminOperationLogCreation;
import com.dongclaw.backend.module.auth.model.record.AdminRoleCreation;
import com.dongclaw.backend.module.auth.model.record.AdminSessionCreation;
import com.dongclaw.backend.module.auth.model.record.AdminSessionRecord;
import com.dongclaw.backend.module.auth.model.record.AdminSessionRotation;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.boot.test.autoconfigure.MybatisTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;

import java.time.OffsetDateTime;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;

@MybatisTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class AdminMapperIntegrationTest {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    @Autowired
    private AdminAccountMapper adminAccountMapper;
    @Autowired
    private AdminRoleMapper adminRoleMapper;
    @Autowired
    private AdminSessionMapper adminSessionMapper;
    @Autowired
    private AdminOperationLogMapper adminOperationLogMapper;

    private final PublicIdGenerator publicIdGenerator = new PublicIdGenerator();

    @Test
    void shouldPersistAndMapAdministratorSessionRoleAndAuditData() {
        final long initialAdminCount = adminAccountMapper.countAll();
        final long roleId = ensureSuperAdminRole();
        final String administratorPublicId = publicIdGenerator.generate();
        final String username = "mapper-test-" + administratorPublicId;
        final AdminAccountCreation accountCreation = new AdminAccountCreation(
                administratorPublicId,
                username,
                "$2a$12$mapper.integration.test.hash",
                "Mapper 集成测试管理员",
                AdminStatus.ACTIVE);

        assertThat(adminAccountMapper.insert(accountCreation)).isEqualTo(1);
        final AdminAccountRecord account = adminAccountMapper.findByUsername(username);
        assertThat(account.publicId()).isEqualTo(administratorPublicId);
        assertThat(account.status()).isEqualTo(AdminStatus.ACTIVE);
        assertThat(adminAccountMapper.countAll()).isEqualTo(initialAdminCount + 1);
        assertThat(adminRoleMapper.insertAssignment(
                publicIdGenerator.generate(), account.id(), roleId)).isEqualTo(1);

        final OffsetDateTime now = OffsetDateTime.now(BUSINESS_ZONE);
        final AdminSessionCreation firstSession = sessionCreation(account.id(), now, "first");
        final AdminSessionCreation secondSession = sessionCreation(account.id(), now, "second");
        assertThat(adminSessionMapper.insert(firstSession)).isEqualTo(1);
        assertThat(adminSessionMapper.insert(secondSession)).isEqualTo(1);

        final AdminSessionRecord accessSession = adminSessionMapper.findByAccessTokenHash("first-access-hash");
        assertThat(accessSession.administratorPublicId()).isEqualTo(administratorPublicId);
        assertThat(accessSession.administratorStatus()).isEqualTo(AdminStatus.ACTIVE);
        final AdminSessionRotation rotation = new AdminSessionRotation(
                accessSession.sessionId(),
                "first-refresh-hash",
                "rotated-access-hash",
                "rotated-refresh-hash",
                "rotated-csrf-hash",
                now.plusMinutes(30),
                now.plusDays(8),
                now.plusSeconds(1));
        assertThat(adminSessionMapper.rotateTokens(rotation)).isEqualTo(1);
        assertThat(adminSessionMapper.findByRefreshTokenHash("rotated-refresh-hash").csrfTokenHash())
                .isEqualTo("rotated-csrf-hash");

        assertThat(adminSessionMapper.revokeOthers(
                account.id(), accessSession.sessionId(), now.plusSeconds(2))).isEqualTo(1);
        assertThat(adminSessionMapper.findByAccessTokenHash("second-access-hash").revokedAt()).isNotNull();
        assertThat(adminSessionMapper.revokeById(accessSession.sessionId(), now.plusSeconds(3))).isEqualTo(1);

        assertThat(adminAccountMapper.incrementFailedLoginCount(account.id())).isEqualTo(1);
        assertThat(adminAccountMapper.updateLockedUntil(account.id(), now.plusMinutes(15))).isEqualTo(1);
        assertThat(adminAccountMapper.markLoginSucceeded(account.id(), now)).isEqualTo(1);
        assertThat(adminAccountMapper.findById(account.id()).failedLoginCount()).isZero();
        assertThat(adminAccountMapper.resetPassword(username, "replacement-password-hash")).isEqualTo(1);
        assertThat(adminAccountMapper.findById(account.id()).passwordHash())
                .isEqualTo("replacement-password-hash");

        final String ipAddress = "127.0.0.200";
        final AdminOperationLogCreation operationLog = new AdminOperationLogCreation(
                publicIdGenerator.generate(),
                account.id(),
                AdminOperationEventType.LOGIN_SUCCESS,
                AdminResourceType.ADMIN_SESSION,
                firstSession.publicId(),
                BusinessCode.COMMON_SUCCESS,
                "mapper-integration-request",
                ipAddress);
        assertThat(adminOperationLogMapper.insert(operationLog)).isEqualTo(1);
        assertThat(adminOperationLogMapper.countByEventTypeAndIpSince(
                AdminOperationEventType.LOGIN_SUCCESS,
                ipAddress,
                now.minusMinutes(1))).isEqualTo(1);
    }

    private long ensureSuperAdminRole() {
        final Long existingRoleId = adminRoleMapper.findIdByCode(AdminRoleCode.SUPER_ADMIN);
        if (existingRoleId != null) {
            return existingRoleId;
        }
        final AdminRoleCreation role = new AdminRoleCreation(
                publicIdGenerator.generate(),
                AdminRoleCode.SUPER_ADMIN,
                "超级管理员",
                AdminStatus.ACTIVE);
        assertThat(adminRoleMapper.insert(role)).isEqualTo(1);
        return adminRoleMapper.findIdByCode(AdminRoleCode.SUPER_ADMIN);
    }

    private AdminSessionCreation sessionCreation(long administratorId, OffsetDateTime now, String prefix) {
        return new AdminSessionCreation(
                publicIdGenerator.generate(),
                administratorId,
                prefix + "-access-hash",
                prefix + "-refresh-hash",
                prefix + "-csrf-hash",
                now.plusMinutes(15),
                now.plusDays(7),
                now);
    }
}
