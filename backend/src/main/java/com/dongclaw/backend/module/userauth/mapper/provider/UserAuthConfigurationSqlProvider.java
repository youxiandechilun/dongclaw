package com.dongclaw.backend.module.userauth.mapper.provider;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.api.SortDirection;

public final class UserAuthConfigurationSqlProvider {

    private static final String SELECT_FIELDS = """
            SELECT id, public_id, configuration_version, status,
                   registration_enabled, login_enabled, sms_enabled, wechat_enabled,
                   default_method, allow_method_switch, auto_register_phone, auto_register_wechat,
                   wechat_app_id, wechat_credential_public_id, wechat_callback_uri,
                   access_token_seconds, refresh_token_seconds, max_active_sessions,
                   inactive_session_seconds, last_validation_code, last_validation_message,
                   last_validated_at, published_at, disabled_at, created_by, version,
                   created_at, updated_at
            FROM user_auth_configurations
            """;

    public String page(PageQuery query) {
        final String sortColumn = switch (query.sortBy() == null ? "" : query.sortBy()) {
            case "updatedAt" -> "updated_at";
            case "configurationVersion" -> "configuration_version";
            case "status" -> "status";
            default -> "created_at";
        };
        final String direction = query.sortDirection() == SortDirection.ASC ? "ASC" : "DESC";
        return SELECT_FIELDS + " ORDER BY " + sortColumn + " " + direction
                + ", id DESC LIMIT #{pageSize} OFFSET #{offset}";
    }

    public String findByPublicId() {
        return SELECT_FIELDS + " WHERE public_id = #{publicId}";
    }

    public String findById() {
        return SELECT_FIELDS + " WHERE id = #{id}";
    }

    public String findActive() {
        return SELECT_FIELDS + " WHERE status = 'ACTIVE' ORDER BY configuration_version DESC LIMIT 1";
    }
}
