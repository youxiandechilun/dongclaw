package com.dongclaw.backend.module.ai.service.task.client;

import com.dongclaw.backend.module.ai.provider.model.AiTextGenerationResult;

record ClientTaskAttemptOutcome(
        AiTextGenerationResult generation,
        Failure failure,
        BudgetStop budgetStop) {

    static ClientTaskAttemptOutcome succeeded(AiTextGenerationResult generation) {
        return new ClientTaskAttemptOutcome(generation, null, null);
    }

    static ClientTaskAttemptOutcome failed(Failure failure) {
        return new ClientTaskAttemptOutcome(null, failure, null);
    }

    static ClientTaskAttemptOutcome budgetStopped(BudgetStop stop) {
        return new ClientTaskAttemptOutcome(null, null, stop);
    }

    record BudgetStop(
            String partialText,
            long billablePoints,
            long estimatedInputUnits,
            long estimatedOutputUnits,
            Long latencyMs) {
    }

    record Failure(String code, String message, boolean retryable, Long latencyMs) {
    }
}
