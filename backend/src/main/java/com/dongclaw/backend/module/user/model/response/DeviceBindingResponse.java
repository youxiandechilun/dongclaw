package com.dongclaw.backend.module.user.model.response;

import com.dongclaw.backend.module.user.model.enums.DeviceBindingStatus;
import com.dongclaw.backend.module.user.model.enums.DeviceStatus;

import java.time.OffsetDateTime;

public record DeviceBindingResponse(
        String bindingId,
        String userId,
        String deviceId,
        String factoryCodeMasked,
        String productBatch,
        DeviceBindingStatus status,
        DeviceStatus deviceStatus,
        OffsetDateTime boundAt,
        OffsetDateTime unboundAt,
        OffsetDateTime frozenAt,
        String frozenReason,
        String version) {
}
