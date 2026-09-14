package com.dongclaw.backend.module.auth.service;

import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.module.auth.mapper.AdminAccountMapper;
import com.dongclaw.backend.module.auth.mapper.AdminOperationLogMapper;
import com.dongclaw.backend.module.auth.model.enums.AdminStatus;
import com.dongclaw.backend.module.auth.model.record.AdminAccountRecord;
import com.dongclaw.backend.module.auth.model.record.AdminOperationLogCreation;
import com.dongclaw.backend.module.security.service.SecurityEventService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminLoginFailureServiceTest {

    @Mock
    private AdminAccountMapper adminAccountMapper;
    @Mock
    private AdminOperationLogMapper adminOperationLogMapper;
    @Mock
    private PublicIdGenerator publicIdGenerator;
    @Mock
    private SecurityEventService securityEventService;

    @Test
    void shouldLockAccountAtFailureThresholdAndWriteAuditLog() {
        final AdminAccountRecord account = new AdminAccountRecord(
                11L,
                "01K00000000000000000000000",
                "admin",
                "password-hash",
                "管理员",
                AdminStatus.ACTIVE,
                4,
                null,
                null,
                0);
        when(adminAccountMapper.incrementFailedLoginCount(11L)).thenReturn(1);
        when(adminAccountMapper.updateLockedUntil(eq(11L), any())).thenReturn(1);
        when(publicIdGenerator.generate()).thenReturn("01K00000000000000000000001");
        when(adminOperationLogMapper.insert(any())).thenReturn(1);
        final AdminLoginFailureService service = new AdminLoginFailureService(
                adminAccountMapper,
                adminOperationLogMapper,
                publicIdGenerator,
                securityEventService);

        service.recordKnownAccountFailure(account, "127.0.0.1");

        final ArgumentCaptor<OffsetDateTime> lockedUntil = ArgumentCaptor.forClass(OffsetDateTime.class);
        verify(adminAccountMapper).updateLockedUntil(eq(11L), lockedUntil.capture());
        assertThat(lockedUntil.getValue()).isAfter(OffsetDateTime.now().plusMinutes(14));
        final ArgumentCaptor<AdminOperationLogCreation> log =
                ArgumentCaptor.forClass(AdminOperationLogCreation.class);
        verify(adminOperationLogMapper).insert(log.capture());
        assertThat(log.getValue().administratorId()).isEqualTo(11L);
        assertThat(log.getValue().ipAddress()).isEqualTo("127.0.0.1");
    }

    @Test
    void shouldWriteUnknownAccountFailureWithoutChangingAnAccount() {
        when(publicIdGenerator.generate()).thenReturn("01K00000000000000000000001");
        when(adminOperationLogMapper.insert(any())).thenReturn(1);
        final AdminLoginFailureService service = new AdminLoginFailureService(
                adminAccountMapper,
                adminOperationLogMapper,
                publicIdGenerator,
                securityEventService);

        service.recordUnknownAccountFailure("127.0.0.1");

        verify(adminAccountMapper, never()).incrementFailedLoginCount(anyLong());
        final ArgumentCaptor<AdminOperationLogCreation> log =
                ArgumentCaptor.forClass(AdminOperationLogCreation.class);
        verify(adminOperationLogMapper).insert(log.capture());
        assertThat(log.getValue().administratorId()).isNull();
        assertThat(log.getValue().resourcePublicId()).isNull();
    }
}
