package com.dongclaw.backend.module.ai.model.billing;

public record PointBillingCalculation(
        long settledPoints,
        boolean capped) {
}
