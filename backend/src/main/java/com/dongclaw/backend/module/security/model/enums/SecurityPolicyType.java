package com.dongclaw.backend.module.security.model.enums;

public enum SecurityPolicyType {
    ADMIN_IP_ACCESS,
    ADMIN_AUTHENTICATION,
    STEP_UP_AUTHENTICATION,
    USER_LOGIN_RATE_LIMIT,
    VERIFICATION_RATE_LIMIT,
    PAYMENT_RISK,
    REFUND_RISK,
    TEMPORARY_RESTRICTION,
    EVENT_RETENTION
}
