package com.dongclaw.backend.module.ai.model.route;

import com.dongclaw.backend.module.ai.model.model.AiModelRecord;

public enum AiSceneCapability {
    TEXT_GENERATION,
    IMAGE_UNDERSTANDING,
    IMAGE_GENERATION,
    VIDEO_GENERATION,
    TOOL_CALLING;

    public boolean isSupportedBy(AiModelRecord model) {
        return switch (this) {
            case TEXT_GENERATION -> model.textGeneration();
            case IMAGE_UNDERSTANDING -> model.imageUnderstanding();
            case IMAGE_GENERATION -> model.imageGeneration();
            case VIDEO_GENERATION -> model.videoGeneration();
            case TOOL_CALLING -> model.toolCalling();
        };
    }
}
