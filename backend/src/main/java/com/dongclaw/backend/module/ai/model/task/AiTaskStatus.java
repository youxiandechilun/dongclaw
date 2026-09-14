package com.dongclaw.backend.module.ai.model.task;

public enum AiTaskStatus {
    CREATED,
    POINTS_RESERVED,
    RUNNING,
    WAITING_LOCAL,
    WAITING_DOWNLOAD,
    SUCCEEDED,
    FAILED,
    CANCELLED,
    SETTLED
}
