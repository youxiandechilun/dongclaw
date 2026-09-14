package com.dongclaw.backend.module.auth.support;

import java.time.Duration;

public final class AdminAuthPolicy {

    public static final Duration ACCESS_TOKEN_LIFETIME = Duration.ofMinutes(15);
    public static final Duration REFRESH_TOKEN_LIFETIME = Duration.ofDays(7);
    public static final Duration LOGIN_RATE_WINDOW = Duration.ofMinutes(15);
    public static final Duration ACCOUNT_LOCK_DURATION = Duration.ofMinutes(15);
    public static final long MAX_LOGIN_FAILURES_PER_IP = 20;
    public static final long MAX_ACCOUNT_FAILURES = 5;

    public static final String REFRESH_COOKIE_NAME = "DONGCLAW_ADMIN_REFRESH";
    public static final String CSRF_COOKIE_NAME = "DONGCLAW_ADMIN_CSRF";
    public static final String CSRF_HEADER_NAME = "X-CSRF-Token";

    private AdminAuthPolicy() {
    }
}
