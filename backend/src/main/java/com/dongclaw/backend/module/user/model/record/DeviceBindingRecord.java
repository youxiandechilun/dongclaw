package com.dongclaw.backend.module.user.model.record;

import com.dongclaw.backend.module.user.model.enums.DeviceBindingStatus;
import com.dongclaw.backend.module.user.model.enums.DeviceStatus;

import java.time.OffsetDateTime;

public record DeviceBindingRecord(
        long id,
        String publicId,
        long userId,
        String userPublicId,
        String devicePublicId,
        String factoryCode,
        String productBatch,
        DeviceBindingStatus status,
        DeviceStatus deviceStatus,
        OffsetDateTime boundAt,
        OffsetDateTime unboundAt,
        OffsetDateTime frozenAt,
        String frozenReason,
        long version) {
}
