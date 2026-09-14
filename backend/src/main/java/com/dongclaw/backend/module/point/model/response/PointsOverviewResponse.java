package com.dongclaw.backend.module.point.model.response;

public record PointsOverviewResponse(
        PointsBalanceResponse balance,
        String monthlyConsumedPoints,
        String monthlyTaskCount,
        String averagePointsPerTask) {
}
