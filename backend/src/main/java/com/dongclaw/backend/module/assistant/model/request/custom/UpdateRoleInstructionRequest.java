package com.dongclaw.backend.module.assistant.model.request.custom;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

public record UpdateRoleInstructionRequest(
        @NotBlank @Size(max = 20000) String roleInstruction,
        @NotBlank @Size(max = 64) String defaultDeliveryFormat,
        @NotNull @Size(max = 20) List<@Valid Example> examples,
        @NotBlank @Pattern(regexp = "[0-9]+") String version) {

    public UpdateRoleInstructionRequest {
        examples = examples == null ? List.of() : List.copyOf(examples);
    }

    public record Example(
            @NotBlank @Size(max = 2000) String userMessage,
            @NotBlank @Size(max = 5000) String assistantReply) {
    }
}
