package com.dongclaw.backend.module.supportrequest.model;

import java.time.OffsetDateTime;
import java.util.List;

public final class ServiceRequestResponses {

    private ServiceRequestResponses() {
    }

    public record Summary(
            String requestId, String userId, ServiceRequestEnums.Type type,
            ServiceRequestEnums.Source source, ServiceRequestEnums.Priority priority,
            ServiceRequestEnums.Status status, OffsetDateTime submittedAt,
            OffsetDateTime lastProcessedAt, OffsetDateTime deadline,
            String relatedObjectId, String lockVersion) {
    }

    public record Detail(
            String requestId, String userId, ServiceRequestEnums.Type type,
            ServiceRequestEnums.Source source, ServiceRequestEnums.Priority priority,
            ServiceRequestEnums.Status status, String subject, String description,
            String relatedObjectType, String relatedObjectId,
            OffsetDateTime submittedAt, OffsetDateTime acceptedAt,
            OffsetDateTime lastProcessedAt, OffsetDateTime deadline,
            OffsetDateTime resolvedAt, String resolutionSummary,
            String lockVersion, List<ProcessingRecord> processingRecords) {

        public Detail {
            processingRecords = List.copyOf(processingRecords);
        }
    }

    public record ProcessingRecord(
            String recordId, ServiceRequestEnums.RecordType type,
            String content, String administratorId,
            String administratorName, OffsetDateTime createdAt) {
    }

    public record CancellationResult(
            String requestId, ServiceRequestEnums.Status status,
            OffsetDateTime submittedAt, OffsetDateTime deadline) {
    }

    public record CancellationAvailability(
            boolean available,
            String blockedReason,
            String activeRequestId) {
    }
}
