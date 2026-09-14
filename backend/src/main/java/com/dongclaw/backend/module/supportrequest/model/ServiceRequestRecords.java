package com.dongclaw.backend.module.supportrequest.model;

import java.time.OffsetDateTime;

public final class ServiceRequestRecords {

    private ServiceRequestRecords() {
    }

    public record Request(
            long id, String publicId, long userId, String userPublicId,
            ServiceRequestEnums.Type requestType, ServiceRequestEnums.Source source,
            ServiceRequestEnums.Priority priority, ServiceRequestEnums.Status status,
            String subject, String description, String relatedObjectType,
            String relatedObjectPublicId, OffsetDateTime deadlineAt,
            OffsetDateTime submittedAt, Long acceptedBy, OffsetDateTime acceptedAt,
            OffsetDateTime lastProcessedAt, Long resolvedBy, OffsetDateTime resolvedAt,
            String resolutionSummary, String idempotencyKeyHash,
            String requestFingerprint, long version,
            OffsetDateTime createdAt, OffsetDateTime updatedAt) {
    }

    public record ProcessingRecord(
            String publicId, ServiceRequestEnums.RecordType recordType,
            String content, String administratorPublicId,
            String administratorName, OffsetDateTime createdAt) {
    }

    public record CancellationBlockers(
            long unfinishedOrders, long unfinishedRefunds,
            long unfinishedTasks, long unfinishedInvoices) {

        public boolean blocked() {
            return unfinishedOrders + unfinishedRefunds + unfinishedTasks + unfinishedInvoices > 0;
        }
    }
}
