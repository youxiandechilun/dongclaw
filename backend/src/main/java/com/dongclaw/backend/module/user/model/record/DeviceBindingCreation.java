package com.dongclaw.backend.module.user.model.record;

import com.dongclaw.backend.module.user.model.enums.DeviceBindingStatus;

public record DeviceBindingCreation(
        String publicId,
        long userId,
        long deviceId,
        DeviceBindingStatus status) {
}
