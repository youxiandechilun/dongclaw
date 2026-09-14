package com.dongclaw.backend.module.system.model;

public final class SystemStatusEnums {

    private SystemStatusEnums() {
    }

    public enum Dependency {
        BACKEND_API,
        MYSQL,
        AI_SERVICE_CONNECTION,
        PAYMENT_CALLBACK,
        AI_CREATION_WIZARD,
        IMAGE_MODEL,
        VIDEO_MODEL,
        SMS_SERVICE,
        WECHAT_LOGIN_CALLBACK,
        WECHAT_PAY,
        ALIPAY,
        CHAT_CHANNEL,
        SKILL_MARKETPLACE,
        CLIENT_RELEASE_SERVICE,
        RECENT_ERRORS
    }

    public enum Status {
        UP,
        DEGRADED,
        DOWN,
        NOT_CONFIGURED
    }
}
