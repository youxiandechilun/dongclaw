package com.dongclaw.backend.module.ai.integration.support;

public record AiIntegrationModelSpec(
        String displayName,
        String providerIdentifier,
        boolean textGeneration,
        boolean imageUnderstanding,
        boolean imageGeneration,
        boolean videoGeneration,
        Long maximumInputUnits,
        Long maximumOutputUnits,
        Long inputCostPerMillionMinor,
        Long outputCostPerMillionMinor,
        Long imageCostMinor,
        Long videoSecondCostMinor,
        String catalogSource) {

    public boolean supportsMedia() {
        return imageUnderstanding || imageGeneration || videoGeneration;
    }
}
