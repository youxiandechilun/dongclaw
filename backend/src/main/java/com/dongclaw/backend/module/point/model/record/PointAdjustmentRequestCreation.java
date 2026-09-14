package com.dongclaw.backend.module.point.model.record;

public record PointAdjustmentRequestCreation(
        String publicId,
        String idempotencyKey,
        long userId,
        String requestFingerprint) {
}
