package com.dongclaw.backend.module.audit.service;

import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.module.ai.model.task.AiTaskStatus;
import com.dongclaw.backend.module.audit.mapper.PointCostAuditMapper;
import com.dongclaw.backend.module.audit.model.PointCostAuditMismatchType;
import com.dongclaw.backend.module.audit.model.PointCostAuditModels;
import com.dongclaw.backend.module.audit.model.PointCostAuditStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

@Service
public class PointCostAuditWorker {

    private static final Logger LOGGER = LoggerFactory.getLogger(PointCostAuditWorker.class);
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    private final PointCostAuditMapper auditMapper;
    private final PublicIdGenerator publicIdGenerator;

    public PointCostAuditWorker(
            PointCostAuditMapper auditMapper,
            PublicIdGenerator publicIdGenerator) {
        this.auditMapper = auditMapper;
        this.publicIdGenerator = publicIdGenerator;
    }

    @Async
    public void process(String auditPublicId) {
        final PointCostAuditModels.AuditRecord audit = auditMapper.findAudit(auditPublicId);
        if (audit == null || audit.status() != PointCostAuditStatus.RUNNING) return;
        try {
            final PointCostAuditModels.AuditCounts counts = auditMapper.countsForDate(audit.auditDate());
            final List<PointCostAuditModels.ItemCreation> items = mismatches(
                    audit.id(), auditMapper.sourceRecords(audit.auditDate()));
            long mismatchPoints = 0;
            long mismatchCost = 0;
            for (PointCostAuditModels.ItemCreation item : items) {
                if (auditMapper.insertItem(item) == 1) {
                    mismatchPoints = Math.addExact(mismatchPoints, value(item.pointAmount()));
                    mismatchCost = Math.addExact(mismatchCost, value(item.upstreamCostMinor()));
                }
            }
            final long insertedCount = auditMapper.countItems(
                    audit.id(), new PointCostAuditModels.ItemQuery(1, 1, null, null));
            final PointCostAuditStatus status = insertedCount == 0
                    ? PointCostAuditStatus.COMPLETED
                    : PointCostAuditStatus.COMPLETED_WITH_MISMATCH;
            if (auditMapper.complete(audit.id(), status, counts, insertedCount,
                    mismatchPoints, mismatchCost, now()) != 1) {
                throw new IllegalStateException("积分成本核对完成状态写入冲突");
            }
        } catch (RuntimeException exception) {
            LOGGER.error("积分成本核对执行失败，auditId={}", auditPublicId, exception);
            auditMapper.fail(audit.id(), "核对执行失败，请根据服务端日志排查", now());
        }
    }

    List<PointCostAuditModels.ItemCreation> mismatches(
            long auditId,
            List<PointCostAuditModels.SourceRecord> sources) {
        final List<PointCostAuditModels.ItemCreation> items = new ArrayList<>();
        for (PointCostAuditModels.SourceRecord source : sources) {
            if (source.settlementPoints() > 0 && source.usageCount() == 0) {
                add(items, auditId, source,
                        PointCostAuditMismatchType.POINT_DEDUCTED_WITHOUT_UPSTREAM_COST,
                        source.settlementPoints(), null);
            }
            if (source.usageCount() > 0 && source.settlementCount() == 0) {
                add(items, auditId, source,
                        PointCostAuditMismatchType.UPSTREAM_COST_WITHOUT_POINT_DEDUCTION,
                        null, source.upstreamCostMinor());
            }
            final long unrefunded = Math.max(0,
                    source.settledPoints() - source.failureChargePoints() - source.refundedPoints());
            if (source.errorCode() != null && unrefunded > 0) {
                add(items, auditId, source,
                        PointCostAuditMismatchType.FAILED_TASK_POINT_NOT_REFUNDED,
                        unrefunded, source.upstreamCostMinor());
            }
            if (source.duplicateCharge()) {
                add(items, auditId, source,
                        PointCostAuditMismatchType.UPSTREAM_DUPLICATE_CHARGE,
                        null, source.upstreamCostMinor());
            }
            if (source.settlementCount() > 1) {
                add(items, auditId, source,
                        PointCostAuditMismatchType.TASK_SETTLED_TWICE,
                        source.settlementPoints(), source.upstreamCostMinor());
            }
            if (source.settlementCount() > 0
                    && source.settlementPoints() != source.settledPoints()) {
                add(items, auditId, source,
                        PointCostAuditMismatchType.AMOUNT_MISMATCH,
                        difference(source.settlementPoints(), source.settledPoints()),
                        source.upstreamCostMinor());
            }
            if (terminalBeforeSettlement(source.taskStatus()) && source.reservedPoints() > 0) {
                add(items, auditId, source,
                        PointCostAuditMismatchType.TASK_COMPLETED_BUT_POINT_STILL_HELD,
                        source.reservedPoints(), source.upstreamCostMinor());
            }
        }
        return items;
    }

    private void add(
            List<PointCostAuditModels.ItemCreation> items,
            long auditId,
            PointCostAuditModels.SourceRecord source,
            PointCostAuditMismatchType type,
            Long points,
            Long cost) {
        items.add(new PointCostAuditModels.ItemCreation(
                publicIdGenerator.generate(), auditId, type, source.taskId(),
                source.taskPublicId(), source.pointTransactionPublicId(),
                source.usageRecordPublicId(), source.providerChargeId(),
                points, cost, source.currency()));
    }

    private boolean terminalBeforeSettlement(AiTaskStatus status) {
        return status == AiTaskStatus.SUCCEEDED
                || status == AiTaskStatus.FAILED
                || status == AiTaskStatus.CANCELLED;
    }

    private long difference(long left, long right) {
        return left >= right ? left - right : right - left;
    }

    private long value(Long value) {
        return value == null ? 0 : value;
    }

    private OffsetDateTime now() {
        return OffsetDateTime.now(BUSINESS_ZONE);
    }
}
