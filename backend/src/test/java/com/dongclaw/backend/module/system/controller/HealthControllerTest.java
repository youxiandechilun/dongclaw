package com.dongclaw.backend.module.system.controller;

import com.dongclaw.backend.common.api.ApiResponse;
import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.module.system.model.HealthStatus;
import com.dongclaw.backend.module.system.service.SystemStatusService;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class HealthControllerTest {

    @Test
    void shouldReturnHealthyStatus() {
        final SystemStatusService statusService = mock(SystemStatusService.class);
        when(statusService.readiness()).thenReturn(
                new HealthStatus("dongclaw-backend", "UP", OffsetDateTime.now()));
        ApiResponse<HealthStatus> response = new HealthController(statusService).health();

        assertThat(response.code()).isEqualTo(BusinessCode.COMMON_SUCCESS);
        assertThat(response.errors()).isEmpty();
        assertThat(response.requestId()).isNotBlank();
        assertThat(response.timestamp()).isNotBlank();
        assertThat(response.data().service()).isEqualTo("dongclaw-backend");
        assertThat(response.data().status()).isEqualTo("UP");
    }
}
