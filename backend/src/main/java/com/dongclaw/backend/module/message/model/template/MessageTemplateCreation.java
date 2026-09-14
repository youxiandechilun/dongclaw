package com.dongclaw.backend.module.message.model.template;

import com.dongclaw.backend.module.message.model.enums.MessageTemplatePurpose;
import com.dongclaw.backend.module.message.model.enums.MessageTemplateReviewStatus;

public record MessageTemplateCreation(
        String publicId,
        long configurationId,
        MessageTemplatePurpose templatePurpose,
        String providerTemplateCode,
        String smsSignature,
        MessageTemplateReviewStatus reviewStatus) {
}
