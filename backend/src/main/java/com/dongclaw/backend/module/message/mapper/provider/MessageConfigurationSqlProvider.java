package com.dongclaw.backend.module.message.mapper.provider;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.api.SortDirection;

public final class MessageConfigurationSqlProvider {

    private static final String SELECT_FIELDS = """
            SELECT c.id, c.public_id, c.provider_id, p.public_id AS provider_public_id,
                   p.provider_code, p.provider_name, p.channel_type,
                   c.configuration_version, c.status, c.access_key_id, c.credential_public_id,
                   c.sms_signature, c.login_template_code, c.bind_phone_template_code,
                   c.security_alert_template_code, c.test_phone_number, c.test_phone_masked,
                   c.test_phone_hash, c.verification_code_length, c.verification_expires_seconds,
                   c.resend_after_seconds, c.phone_hourly_limit, c.phone_daily_limit,
                   c.ip_hourly_limit, c.ip_daily_limit, c.max_verification_failures,
                   c.verification_lock_seconds, c.unit_cost_micros_yuan,
                   c.last_validation_code, c.last_validation_message, c.last_validated_at,
                   c.published_at, c.disabled_at, c.created_by, c.version, c.created_at, c.updated_at
            FROM message_provider_configurations c
            INNER JOIN message_providers p ON p.id = c.provider_id
            """;

    public String page(PageQuery query) {
        final String sortColumn = switch (query.sortBy() == null ? "" : query.sortBy()) {
            case "updatedAt" -> "c.updated_at";
            case "configurationVersion" -> "c.configuration_version";
            case "status" -> "c.status";
            default -> "c.created_at";
        };
        final String direction = query.sortDirection() == SortDirection.ASC ? "ASC" : "DESC";
        return SELECT_FIELDS + " ORDER BY " + sortColumn + " " + direction
                + ", c.id DESC LIMIT #{pageSize} OFFSET #{offset}";
    }

    public String findByPublicId() {
        return SELECT_FIELDS + " WHERE c.public_id = #{publicId}";
    }

    public String findActiveForUpdate() {
        return findActive() + " FOR UPDATE";
    }

    public String findActive() {
        return SELECT_FIELDS + """
                 WHERE c.status = 'ACTIVE'
                   AND p.provider_code = 'ALIYUN_SMS'
                 ORDER BY c.configuration_version DESC
                 LIMIT 1
                """;
    }
}
