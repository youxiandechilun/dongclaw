package com.dongclaw.backend.module.supportrequest.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class ServiceRequestRequests {

    private ServiceRequestRequests() {
    }

    public record Cancellation(
            @NotBlank @Size(max = 2000) String reason) {
    }

    public record ProcessingRecord(
            @NotBlank @Size(max = 2000) String content,
            @NotBlank @Pattern(regexp = "[0-9]+") String lockVersion) {
    }

    public record Resolve(
            @NotNull ServiceRequestEnums.Resolution resolution,
            @NotBlank @Size(max = 2000) String summary,
            @NotBlank @Pattern(regexp = "[0-9]+") String lockVersion) {
    }
}
