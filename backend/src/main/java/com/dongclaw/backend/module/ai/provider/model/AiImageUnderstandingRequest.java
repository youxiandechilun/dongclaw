package com.dongclaw.backend.module.ai.provider.model;

import java.util.List;

public record AiImageUnderstandingRequest(
        String modelIdentifier,
        String prompt,
        List<String> imageDataUrls,
        int maximumOutputUnits,
        int requestTimeoutMs) {

    public AiImageUnderstandingRequest {
        imageDataUrls = List.copyOf(imageDataUrls);
    }
}
