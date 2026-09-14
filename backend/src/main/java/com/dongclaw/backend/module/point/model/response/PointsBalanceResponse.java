package com.dongclaw.backend.module.point.model.response;

public record PointsBalanceResponse(
        String availablePoints,
        String rechargedPoints,
        String grantedPoints,
        String consumedPoints) {
}
