package com.dongclaw.backend.module.auth.service;

import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.module.auth.mapper.AdminAccountMapper;
import com.dongclaw.backend.module.auth.mapper.AdminOperationLogMapper;
import com.dongclaw.backend.module.auth.mapper.AdminRoleMapper;
import com.dongclaw.backend.module.auth.model.enums.AdminRoleCode;
import com.dongclaw.backend.module.auth.model.enums.AdminStatus;
import com.dongclaw.backend.module.auth.model.record.AdminAccountCreation;
import com.dongclaw.backend.module.auth.model.record.AdminAccountRecord;
import com.dongclaw.backend.module.auth.model.record.AdminOperationLogCreation;
import com.dongclaw.backend.module.auth.model.record.AdminRoleCreation;
import com.dongclaw.backend.module.auth.model.request.AdminProvisioningRequest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminProvisioningServiceTest {

    private static final String ROLE_PUBLIC_ID = "01K00000000000000000000000";
    private static final String ADMIN_PUBLIC_ID = "01K00000000000000000000001";
    private static final String ASSIGNMENT_PUBLIC_ID = "01K00000000000000000000002";
    private static final String LOG_PUBLIC_ID = "01K00000000000000000000003";

    @Mock
    private AdminAccountMapper adminAccountMapper;
    @Mock
    private AdminRoleMapper adminRoleMapper;
    @Mock
    private AdminOperationLogMapper adminOperationLogMapper;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private PublicIdGenerator publicIdGenerator;

    @Test
    void shouldCreateSingleAdministratorRoleAssignmentAndAuditLog() {
        when(adminAccountMapper.countAll()).thenReturn(0L);
        when(adminRoleMapper.findIdByCode(AdminRoleCode.SUPER_ADMIN)).thenReturn(null, 31L);
        when(publicIdGenerator.generate()).thenReturn(
                ROLE_PUBLIC_ID,
                ADMIN_PUBLIC_ID,
                ASSIGNMENT_PUBLIC_ID,
                LOG_PUBLIC_ID);
        when(passwordEncoder.encode("a-strong-password")).thenReturn("bcrypt-hash");
        when(adminRoleMapper.insert(any())).thenReturn(1);
        when(adminAccountMapper.insert(any())).thenReturn(1);
        when(adminAccountMapper.findByUsername("admin")).thenReturn(account());
        when(adminRoleMapper.insertAssignment(ASSIGNMENT_PUBLIC_ID, 11L, 31L)).thenReturn(1);
        when(adminOperationLogMapper.insert(any())).thenReturn(1);
        final AdminProvisioningService service = service();

        final String administratorId = service.provision(
                new AdminProvisioningRequest("admin", "a-strong-password", "管理员"));

        assertThat(administratorId).isEqualTo(ADMIN_PUBLIC_ID);
        final ArgumentCaptor<AdminRoleCreation> role = ArgumentCaptor.forClass(AdminRoleCreation.class);
        verify(adminRoleMapper).insert(role.capture());
        assertThat(role.getValue().roleCode()).isEqualTo(AdminRoleCode.SUPER_ADMIN);
        final ArgumentCaptor<AdminAccountCreation> admin = ArgumentCaptor.forClass(AdminAccountCreation.class);
        verify(adminAccountMapper).insert(admin.capture());
        assertThat(admin.getValue().passwordHash()).isEqualTo("bcrypt-hash");
        assertThat(admin.getValue().passwordHash()).doesNotContain("a-strong-password");
        final ArgumentCaptor<AdminOperationLogCreation> log =
                ArgumentCaptor.forClass(AdminOperationLogCreation.class);
        verify(adminOperationLogMapper).insert(log.capture());
        assertThat(log.getValue().resourcePublicId()).isEqualTo(ADMIN_PUBLIC_ID);
    }

    @Test
    void shouldRejectProvisioningWhenAdministratorAlreadyExists() {
        when(adminAccountMapper.countAll()).thenReturn(1L);
        final AdminProvisioningService service = service();

        assertThatThrownBy(() -> service.provision(
                new AdminProvisioningRequest("admin", "a-strong-password", "管理员")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("管理员账号已经完成初始化");
        verify(adminRoleMapper, never()).insert(any());
        verify(adminAccountMapper, never()).insert(any());
    }

    @Test
    void shouldResetExistingAdministratorPasswordAndWriteAuditLog() {
        when(adminAccountMapper.findByUsername("admin")).thenReturn(account());
        when(passwordEncoder.encode("new-strong-password")).thenReturn("new-bcrypt-hash");
        when(adminAccountMapper.resetPassword("admin", "new-bcrypt-hash")).thenReturn(1);
        when(publicIdGenerator.generate()).thenReturn(LOG_PUBLIC_ID);
        when(adminOperationLogMapper.insert(any())).thenReturn(1);
        final AdminProvisioningService service = service();

        service.resetPassword(new AdminProvisioningRequest(
                "admin", "new-strong-password", "口令重置"));

        verify(adminAccountMapper).resetPassword("admin", "new-bcrypt-hash");
        final ArgumentCaptor<AdminOperationLogCreation> log =
                ArgumentCaptor.forClass(AdminOperationLogCreation.class);
        verify(adminOperationLogMapper).insert(log.capture());
        assertThat(log.getValue().eventType())
                .isEqualTo(com.dongclaw.backend.module.auth.model.enums.AdminOperationEventType.ADMIN_PASSWORD_RESET);
    }

    private AdminProvisioningService service() {
        return new AdminProvisioningService(
                adminAccountMapper,
                adminRoleMapper,
                adminOperationLogMapper,
                passwordEncoder,
                publicIdGenerator);
    }

    private AdminAccountRecord account() {
        return new AdminAccountRecord(
                11L,
                ADMIN_PUBLIC_ID,
                "admin",
                "bcrypt-hash",
                "管理员",
                AdminStatus.ACTIVE,
                0,
                null,
                null,
                0);
    }
}
