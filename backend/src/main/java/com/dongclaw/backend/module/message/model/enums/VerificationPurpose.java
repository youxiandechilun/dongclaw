package com.dongclaw.backend.module.message.model.enums;

public enum VerificationPurpose {
    LOGIN(MessageTemplatePurpose.LOGIN_VERIFICATION),
    BIND_PHONE(MessageTemplatePurpose.BIND_PHONE),
    CHANGE_PHONE(MessageTemplatePurpose.BIND_PHONE);

    private final MessageTemplatePurpose templatePurpose;

    VerificationPurpose(MessageTemplatePurpose templatePurpose) {
        this.templatePurpose = templatePurpose;
    }

    public MessageTemplatePurpose templatePurpose() {
        return templatePurpose;
    }
}
