package com.dongclaw.backend.module.assistant.model.request.official;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

public record OfficialAssistantOrderUpdateRequest(
        @NotEmpty @Size(max = 100) List<@Valid Item> items) {

    public OfficialAssistantOrderUpdateRequest {
        items = items == null ? null : List.copyOf(items);
    }

    public record Item(
            @NotBlank @Pattern(regexp = "[0-9A-HJKMNP-TV-Z]{26}") String assistantId,
            @Min(0) @Max(10_000) int sortOrder,
            @Min(0) long version) {
    }
}
