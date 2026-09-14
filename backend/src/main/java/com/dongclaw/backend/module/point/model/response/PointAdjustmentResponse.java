package com.dongclaw.backend.module.point.model.response;

public record PointAdjustmentResponse(
        PointTransactionListItemResponse transaction,
        String balanceBefore,
        String balanceAfter,
        String accountVersion) {
}
