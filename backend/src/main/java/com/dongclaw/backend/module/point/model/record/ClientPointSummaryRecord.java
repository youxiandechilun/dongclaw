package com.dongclaw.backend.module.point.model.record;

public record ClientPointSummaryRecord(
        long availablePoints,
        long rechargedPoints,
        long grantedPoints,
        long consumedPoints,
        long monthlyConsumedPoints,
        long monthlyTaskCount) {
}
