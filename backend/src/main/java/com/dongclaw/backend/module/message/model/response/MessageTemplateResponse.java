package com.dongclaw.backend.module.message.model.response;

import com.dongclaw.backend.module.message.model.enums.MessageTemplatePurpose;
import com.dongclaw.backend.module.message.model.enums.MessageTemplateReviewStatus;

import java.time.OffsetDateTime;

public record MessageTemplateResponse(
        String templateId,
        String configurationId,
        MessageTemplatePurpose purpose,
        String providerTemplateCode,
        String smsSignature,
        MessageTemplateReviewStatus reviewStatus,
        String providerStatusCode,
        String validationMessage,
        OffsetDateTime lastValidatedAt,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt) {
}
