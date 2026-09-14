package com.dongclaw.backend.module.message.model.request;

import com.dongclaw.backend.module.message.model.enums.MessageTemplatePurpose;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record MessageTestSendRequest(
        @NotBlank @Pattern(regexp = "1[3-9][0-9]{9}") String phoneNumber,
        @NotNull MessageTemplatePurpose templatePurpose) {
}
