package com.dongclaw.backend.module.local.service;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ClientLocalCapabilityServiceTest {

    private final ClientLocalCapabilityService service = new ClientLocalCapabilityService();

    @Test
    void shouldReportUnavailableInsteadOfFabricatingLocalOrExternalResults() {
        assertUnavailable(service.localFileUnavailable());
        assertUnavailable(service.avatarGenerationUnavailable());
        assertUnavailable(service.skillExecutionUnavailable());
    }

    private void assertUnavailable(BusinessException exception) {
        assertThat(exception.code()).isEqualTo(BusinessCode.SYSTEM_DEPENDENCY_UNAVAILABLE);
        assertThat(exception.httpStatus().value()).isEqualTo(503);
    }
}
