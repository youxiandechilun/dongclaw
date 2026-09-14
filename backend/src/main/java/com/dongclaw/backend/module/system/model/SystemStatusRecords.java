package com.dongclaw.backend.module.system.model;

import java.time.OffsetDateTime;

public final class SystemStatusRecords {

    private SystemStatusRecords() {
    }

    public record Evidence(
            SystemStatusEnums.Dependency dependency,
            long configuredCount,
            long healthyCount,
            OffsetDateTime lastSucceededAt,
            long failureCount,
            Long latencyMs) {
    }
}
