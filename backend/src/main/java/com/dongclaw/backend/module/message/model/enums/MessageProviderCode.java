package com.dongclaw.backend.module.message.model.enums;

public enum MessageProviderCode {
    ALIYUN_SMS("阿里云短信", MessageChannelType.SMS);

    private final String displayName;
    private final MessageChannelType channelType;

    MessageProviderCode(String displayName, MessageChannelType channelType) {
        this.displayName = displayName;
        this.channelType = channelType;
    }

    public String displayName() {
        return displayName;
    }

    public MessageChannelType channelType() {
        return channelType;
    }
}
