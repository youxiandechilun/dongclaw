package com.dongclaw.backend.module.exception.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.OffsetDateTime;
import java.util.List;

public final class ExceptionModels {

    private ExceptionModels() {
    }

    public enum Type {
        PAYMENT_CALLBACK_ABNORMAL,
        RECHARGE_CREDIT_DELAY,
        AI_TASK_SETTLEMENT_DELAY
    }

    public enum Level {
        LOW,
        MEDIUM,
        HIGH,
        CRITICAL
    }

    public enum Status {
        OPEN,
        PROCESSING,
        RESOLVED,
        IGNORED,
        WATCHING
    }

    public enum ActionType {
        RESOLVE,
        IGNORE,
        WATCH
    }

    public record Candidate(
            Type type, Level level, String relatedObjectType,
            String relatedObjectPublicId, String impact, String suggestedAction,
            String evidenceCode, String fingerprint, OffsetDateTime occurredAt) {
    }

    public record Record(
            long id, String publicId, Type exceptionType, Level level,
            String relatedObjectType, String relatedObjectPublicId,
            String impact, String suggestedAction, String evidenceCode,
            String fingerprint, Status status, OffsetDateTime occurredAt,
            Long handledBy, String handlingReason, OffsetDateTime handledAt,
            long version, OffsetDateTime createdAt, OffsetDateTime updatedAt) {
    }

    public record ListItem(
            String exceptionId, Level level, Type type, String relatedObject,
            String impact, Status status, OffsetDateTime occurredAt,
            String suggestedAction) {
    }

    public record Action(
            String actionId, ActionType actionType, Status previousStatus,
            Status resultingStatus, String reason, String administratorId,
            OffsetDateTime createdAt) {
    }

    public record Detail(
            String exceptionId, Level level, Type type, String relatedObjectType,
            String relatedObjectId, String impact, String suggestedAction,
            String evidenceCode, Status status, OffsetDateTime occurredAt,
            String handlingReason, OffsetDateTime handledAt, String version,
            List<Action> actions) {
        public Detail {
            actions = List.copyOf(actions);
        }
    }

    public record ActionRequest(
            @NotBlank @Pattern(regexp = "[0-9]+") String version,
            @NotBlank @Size(max = 500) String reason) {
    }
}
