package com.dongclaw.backend.module.system.model;

import java.time.OffsetDateTime;

public record SystemStatusResponse(
        SystemStatusEnums.Dependency dependency,
        SystemStatusEnums.Status status,
        OffsetDateTime checkedAt,
        String latency,
        OffsetDateTime lastSucceededAt,
        String continuousFailures,
        String exceptionId,
        String backendVersion) {
}
