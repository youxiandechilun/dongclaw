package com.dongclaw.backend.module.system.model;

import java.time.OffsetDateTime;

public record HealthStatus(String service, String status, OffsetDateTime checkedAt) {

    public static HealthStatus healthy() {
        return new HealthStatus("dongclaw-backend", "UP", OffsetDateTime.now());
    }
}

