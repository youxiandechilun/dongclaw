package com.dongclaw.backend.module.audit.model;

import com.dongclaw.backend.module.ai.model.task.AiTaskStatus;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

public final class PointCostAuditModels {

    private PointCostAuditModels() {
    }

    public record CreateRequest(@NotNull @PastOrPresent LocalDate date) {
    }

    public record ItemQuery(
            @NotNull @Min(1) Integer pageNo,
            @Min(1) @Max(100) Integer pageSize,
            PointCostAuditMismatchType mismatchType,
            PointCostAuditItemStatus status) {
        public ItemQuery {
            if (pageSize == null) pageSize = 20;
        }

        public int offset() {
            return (pageNo - 1) * pageSize;
        }
    }

    public record ResolutionRequest(
            @NotNull PointCostAuditItemStatus status,
            @NotBlank @Size(max = 500) String reason,
            @NotBlank @Pattern(regexp = "[0-9]+") String version) {
        public ResolutionRequest {
            if (reason != null) reason = reason.strip();
        }
    }

    public record AuditCreation(
            String publicId,
            LocalDate auditDate,
            PointCostAuditStatus status,
            long requestedBy,
            OffsetDateTime startedAt) {
    }

    public record ItemCreation(
            String publicId,
            long auditId,
            PointCostAuditMismatchType mismatchType,
            long taskId,
            String taskPublicId,
            String pointTransactionPublicId,
            String usageRecordPublicId,
            String providerChargeId,
            Long pointAmount,
            Long upstreamCostMinor,
            String currency) {
    }

    public record AuditRecord(
            long id,
            String publicId,
            LocalDate auditDate,
            PointCostAuditStatus status,
            Long pointTransactionCount,
            Long taskCount,
            Long usageRecordCount,
            Long mismatchCount,
            Long mismatchPoints,
            Long mismatchCostMinor,
            long requestedBy,
            String requestedByPublicId,
            OffsetDateTime startedAt,
            OffsetDateTime completedAt,
            String failureMessage,
            long version,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt) {
    }

    public record ItemRecord(
            long id,
            String publicId,
            long auditId,
            PointCostAuditMismatchType mismatchType,
            Long taskId,
            String taskPublicId,
            String pointTransactionPublicId,
            String usageRecordPublicId,
            String providerChargeId,
            Long pointAmount,
            Long upstreamCostMinor,
            String currency,
            PointCostAuditItemStatus status,
            String resolutionReason,
            Long resolvedBy,
            String resolvedByPublicId,
            OffsetDateTime resolvedAt,
            long version,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt) {
    }

    public record SourceRecord(
            long taskId,
            String taskPublicId,
            AiTaskStatus taskStatus,
            String errorCode,
            long reservedPoints,
            long settledPoints,
            long refundedPoints,
            long failureChargePoints,
            long settlementCount,
            long settlementPoints,
            String pointTransactionPublicId,
            long usageCount,
            Long upstreamCostMinor,
            String currency,
            String usageRecordPublicId,
            String providerChargeId,
            boolean duplicateCharge) {
    }

    public record AuditCounts(
            long pointTransactionCount,
            long taskCount,
            long usageRecordCount) {
    }

    public record MismatchSummary(
            PointCostAuditMismatchType mismatchType,
            long count,
            long openCount) {
    }

    public record AuditResponse(
            String auditId,
            LocalDate date,
            PointCostAuditStatus status,
            String pointTransactionCount,
            String taskCount,
            String usageRecordCount,
            String mismatchCount,
            String mismatchPoints,
            String mismatchCostMinor,
            String requestedBy,
            OffsetDateTime startedAt,
            OffsetDateTime completedAt,
            String failureMessage,
            String version,
            OffsetDateTime createdAt) {
    }

    public record DetailResponse(
            AuditResponse audit,
            List<MismatchSummary> mismatchSummaries) {
        public DetailResponse {
            mismatchSummaries = List.copyOf(mismatchSummaries);
        }
    }

    public record ItemResponse(
            String itemId,
            PointCostAuditMismatchType mismatchType,
            String taskId,
            String pointTransactionId,
            String usageRecordId,
            String providerChargeId,
            String pointAmount,
            String upstreamCostMinor,
            String currency,
            PointCostAuditItemStatus status,
            String resolutionReason,
            String resolvedBy,
            OffsetDateTime resolvedAt,
            String version,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt) {
    }
}
