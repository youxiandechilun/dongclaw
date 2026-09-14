package com.dongclaw.backend.module.ai.model.response.client;

import com.dongclaw.backend.module.ai.model.task.AiTaskStatus;

import java.time.OffsetDateTime;
import java.util.List;

public final class ClientTaskResponses {

    private ClientTaskResponses() {
    }

    public enum StepState {
        PENDING,
        RUNNING,
        SUCCEEDED,
        FAILED,
        SKIPPED
    }

    public record Step(
            String stepId, String label, StepState state, Integer progressPercent) {
    }

    public record ResultFile(
            String fileId, String fileName, String fileType,
            String sizeBytes, String thumbnailUrl) {
    }

    public record Detail(
            String taskId, String sessionId, String assistantId, String assistantName,
            String taskName, AiTaskStatus status, List<Step> steps,
            List<ResultFile> resultFiles, String reservedPoints, String settledPoints,
            String releasedPoints, String failureReason, boolean retryable,
            String originChannelLabel, String streamingText, long streamRevision,
            OffsetDateTime createdAt, OffsetDateTime finishedAt) {

        public Detail {
            steps = List.copyOf(steps);
            resultFiles = List.copyOf(resultFiles);
        }
    }

    public record EstimateItem(String capabilityLabel, String points) {
    }

    public record Estimate(
            String taskId, String taskName, List<EstimateItem> items,
            String totalPoints, String currentBalance,
            boolean balanceSufficient, boolean confirmationRequired) {

        public Estimate {
            items = List.copyOf(items);
        }
    }

    public record StatusPoll(
            AiTaskStatus state, Detail payload, Integer nextPollAfterMs) {
    }

    public record Running(
            String taskId, String sessionId, String assistantId, String assistantName,
            String assistantAvatarUrl, String taskName, AiTaskStatus status,
            String originChannelLabel, OffsetDateTime updatedAt) {
    }
}
