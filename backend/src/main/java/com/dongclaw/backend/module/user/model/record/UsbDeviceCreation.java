package com.dongclaw.backend.module.user.model.record;

import com.dongclaw.backend.module.user.model.enums.DeviceStatus;

public record UsbDeviceCreation(
        String publicId,
        String factoryCode,
        String hardwareSerialHash,
        String productBatch,
        DeviceStatus status) {
}
