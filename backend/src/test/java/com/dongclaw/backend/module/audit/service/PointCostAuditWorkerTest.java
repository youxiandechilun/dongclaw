package com.dongclaw.backend.module.audit.service;

import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.module.ai.model.task.AiTaskStatus;
import com.dongclaw.backend.module.audit.mapper.PointCostAuditMapper;
import com.dongclaw.backend.module.audit.model.PointCostAuditMismatchType;
import com.dongclaw.backend.module.audit.model.PointCostAuditModels;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class PointCostAuditWorkerTest {

    @Test
    void identifiesAllSevenMismatchTypes() {
        final PointCostAuditWorker worker = new PointCostAuditWorker(
                mock(PointCostAuditMapper.class), new PublicIdGenerator());
        final PointCostAuditModels.SourceRecord combined = source(
                1, AiTaskStatus.FAILED, "UPSTREAM_FAILED",
                100, 60, 0, 0, 2, 100, 0, null, true);
        final PointCostAuditModels.SourceRecord upstreamOnly = source(
                2, AiTaskStatus.SETTLED, null,
                0, 0, 0, 0, 0, 0, 1, 25L, false);

        final Set<PointCostAuditMismatchType> types = worker.mismatches(
                        9, List.of(combined, upstreamOnly)).stream()
                .map(PointCostAuditModels.ItemCreation::mismatchType)
                .collect(Collectors.toSet());

        assertThat(types).containsExactlyInAnyOrder(PointCostAuditMismatchType.values());
    }

    private PointCostAuditModels.SourceRecord source(
            long taskId,
            AiTaskStatus status,
            String errorCode,
            long reservedPoints,
            long settledPoints,
            long refundedPoints,
            long failureChargePoints,
            long settlementCount,
            long settlementPoints,
            long usageCount,
            Long upstreamCost,
            boolean duplicateCharge) {
        return new PointCostAuditModels.SourceRecord(
                taskId, "01K0000000000000000000000" + taskId,
                status, errorCode, reservedPoints, settledPoints,
                refundedPoints, failureChargePoints, settlementCount,
                settlementPoints, "01P0000000000000000000000" + taskId,
                usageCount, upstreamCost, "CNY",
                "01U0000000000000000000000" + taskId,
                "charge-" + taskId, duplicateCharge);
    }
}
