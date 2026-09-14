package com.dongclaw.backend.module.point.model.record;

public record PointAccountCreation(
        long userId,
        long availablePoints,
        long frozenPoints) {
}
