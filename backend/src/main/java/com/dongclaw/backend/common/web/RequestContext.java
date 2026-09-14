package com.dongclaw.backend.common.web;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

public final class RequestContext {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter TIMESTAMP_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSSXXX");
    private static final ThreadLocal<String> REQUEST_ID = new ThreadLocal<>();
    private static final ThreadLocal<AdminPrincipal> ADMINISTRATOR = new ThreadLocal<>();
    private static final ThreadLocal<UserPrincipal> USER = new ThreadLocal<>();

    private RequestContext() {
    }

    public static String requestId() {
        final String requestId = REQUEST_ID.get();
        return requestId == null ? UUID.randomUUID().toString() : requestId;
    }

    public static String timestamp() {
        return OffsetDateTime.now(BUSINESS_ZONE)
                .truncatedTo(ChronoUnit.MILLIS)
                .format(TIMESTAMP_FORMAT);
    }

    public static AdminPrincipal administrator() {
        final AdminPrincipal administrator = ADMINISTRATOR.get();
        if (administrator == null) {
            throw new IllegalStateException("当前请求没有管理员身份");
        }
        return administrator;
    }

    public static void bindAdministrator(AdminPrincipal administrator) {
        ADMINISTRATOR.set(administrator);
    }

    public static UserPrincipal user() {
        final UserPrincipal user = USER.get();
        if (user == null) {
            throw new IllegalStateException("当前请求没有用户身份");
        }
        return user;
    }

    public static UserPrincipal userOrNull() {
        return USER.get();
    }

    public static void bindUser(UserPrincipal user) {
        USER.set(user);
    }

    static void bind(String requestId) {
        REQUEST_ID.set(requestId);
    }

    static void clear() {
        REQUEST_ID.remove();
        ADMINISTRATOR.remove();
        USER.remove();
    }
}
