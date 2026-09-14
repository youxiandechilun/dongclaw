package com.dongclaw.backend.module.message.model.template;

import com.dongclaw.backend.module.message.model.enums.MessageTemplatePurpose;
import com.dongclaw.backend.module.message.model.enums.MessageTemplateReviewStatus;

import java.time.OffsetDateTime;

public record MessageTemplateRecord(
        long id,
        String publicId,
        long configurationId,
        String configurationPublicId,
        MessageTemplatePurpose templatePurpose,
        String providerTemplateCode,
        String smsSignature,
        MessageTemplateReviewStatus reviewStatus,
        String providerStatusCode,
        String validationMessage,
        OffsetDateTime lastValidatedAt,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt) {
}
