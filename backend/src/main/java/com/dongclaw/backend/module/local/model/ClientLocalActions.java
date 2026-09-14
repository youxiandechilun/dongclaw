package com.dongclaw.backend.module.local.model;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.OffsetDateTime;
import java.util.List;

public final class ClientLocalActions {

    private static final String PUBLIC_ID_PATTERN = "[0-9A-HJKMNP-TV-Z]{26}";

    private ClientLocalActions() {
    }

    public enum Type {
        LIST_DIRECTORY, READ_TEXT, WRITE_TEXT, SEARCH_TEXT, RUN_PYTHON, CREATE_ARTIFACT,
        IMPORT_MEDIA, PRODUCE_VIDEO
    }

    public record Planned(
            Type type,
            String path,
            String pattern,
            String content,
            List<String> arguments) {
    }

    public record Plan(String reply, List<Planned> actions) {
    }

    public record BatchRecord(
            long id, String publicId, long taskId, long localStageId, String taskPublicId,
            long userId, String sessionPublicId, String assistantDraft,
            String status, Long firstInputUnits, Long firstOutputUnits,
            OffsetDateTime createdAt, OffsetDateTime completedAt) {
    }

    public record ActionRecord(
            long id, String publicId, long batchId, int sequenceNumber,
            Type actionType, String relativePath, String searchPattern,
            String content, String argumentsJson, String status,
            Integer exitCode, String stdout, String stderr, String errorMessage) {
    }

    public record Action(
            String actionId, Type type, String path, String pattern,
            String content, List<String> arguments) {
    }

    public record Batch(
            String batchId, String taskId, String sessionId,
            List<Action> actions) {
    }

    public record Result(
            @NotBlank @Pattern(regexp = PUBLIC_ID_PATTERN) String actionId,
            boolean succeeded,
            @Min(-1) @Max(255) Integer exitCode,
            @Size(max = 2_097_152) String stdout,
            @Size(max = 2_097_152) String stderr,
            @Size(max = 500) String errorMessage) {
    }

    public record CompleteRequest(
            @NotBlank @Pattern(regexp = PUBLIC_ID_PATTERN) String batchId,
            @NotEmpty @Size(max = 20) List<@Valid @NotNull Result> results) {
    }

    public record Completion(String taskId, String status) {
    }
}
