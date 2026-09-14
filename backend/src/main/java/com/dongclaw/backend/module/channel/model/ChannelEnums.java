package com.dongclaw.backend.module.channel.model;

public final class ChannelEnums {

    private ChannelEnums() {
    }

    public enum PlatformKey {
        FEISHU, DINGTALK, QQ, WECHAT_OFFICIAL, WECOM
    }

    public enum Environment {
        SANDBOX, PRODUCTION
    }

    public enum ConfigurationStatus {
        DRAFT, VALIDATING, READY_TO_PUBLISH, ACTIVE, HISTORICAL, DISABLED, ERROR
    }

    public enum ValidationStatus {
        NOT_VALIDATED, VALIDATING, PASSED, FAILED
    }

    public enum BindingStatus {
        WAITING_SCAN, SCANNED, WAITING_CONFIRMATION, BOUND, EXPIRED, CANCELLED, FAILED
    }

    public enum TaskSourceType {
        TEXT, FILE, MIXED
    }

    public enum TaskStatus {
        WAITING_CLIENT_CONFIRMATION, ACCEPTED, RUNNING, SUCCEEDED, FAILED, CANCELLED
    }
}
