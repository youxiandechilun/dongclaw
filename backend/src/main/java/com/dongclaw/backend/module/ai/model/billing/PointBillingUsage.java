package com.dongclaw.backend.module.ai.model.billing;

public record PointBillingUsage(
        long inputUnits,
        long outputUnits,
        int imageCount,
        long videoSeconds) {

    public PointBillingUsage {
        if (inputUnits < 0 || outputUnits < 0 || imageCount < 0 || videoSeconds < 0) {
            throw new IllegalArgumentException("AI 用量不能为负数");
        }
    }
}
