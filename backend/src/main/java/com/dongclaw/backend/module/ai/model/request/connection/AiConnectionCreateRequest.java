package com.dongclaw.backend.module.ai.model.request.connection;

import com.dongclaw.backend.module.ai.model.connection.AiConnectionProtocol;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record AiConnectionCreateRequest(
        @NotBlank @Pattern(regexp = "[A-Z][A-Z0-9_]{2,63}") String connectionKey,
        @NotBlank @Size(max = 128) String displayName,
        @NotNull AiConnectionProtocol protocol,
        @NotBlank @Size(max = 1024) String baseUri,
        @NotBlank @Pattern(regexp = "[0-9A-HJKMNP-TV-Z]{26}") String apiKeyCredentialId,
        @NotBlank @Size(max = 128) String validationModelIdentifier,
        @Min(1000) @Max(120000) int requestTimeoutMs,
        @Min(1) @Max(1000) int maximumConcurrency,
        @Min(0) Long warningBalanceMinor,
        @Pattern(regexp = "[A-Z]{3}") String currency) {
}
