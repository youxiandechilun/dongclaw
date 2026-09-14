package com.dongclaw.backend.module.message.provider.model;

import com.dongclaw.backend.module.message.model.enums.MessageTemplateReviewStatus;

public record ProviderReviewResult(
        MessageTemplateReviewStatus status,
        String providerCode,
        String safeMessage) {

    public boolean approved() {
        return status == MessageTemplateReviewStatus.APPROVED;
    }
}
