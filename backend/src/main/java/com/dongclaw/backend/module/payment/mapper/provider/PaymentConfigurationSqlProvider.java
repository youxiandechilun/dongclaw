package com.dongclaw.backend.module.payment.mapper.provider;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.api.SortDirection;

public final class PaymentConfigurationSqlProvider {

    public static final String SELECT_FIELDS = """
            SELECT c.id, c.public_id, c.channel_id,
                   pc.public_id AS channel_public_id, pc.channel_code, pc.channel_name,
                   c.configuration_version, c.status, c.environment, c.app_id,
                   c.merchant_id, c.merchant_serial_number,
                   c.private_key_credential_public_id, c.api_secret_credential_public_id,
                   c.provider_public_key, c.notify_uri, c.create_order_enabled,
                   c.refund_enabled, c.certificate_expires_at, c.last_validation_code,
                   c.last_validation_message, c.last_validated_at, c.last_payment_at,
                   c.last_callback_at, c.published_at, c.disabled_at, c.created_by,
                   c.version, c.created_at, c.updated_at
            FROM payment_channel_configurations c
            INNER JOIN payment_channels pc ON pc.id = c.channel_id
            """;

    public String page(PageQuery query) {
        final String column = switch (query.sortBy() == null ? "" : query.sortBy()) {
            case "updatedAt" -> "c.updated_at";
            case "configurationVersion" -> "c.configuration_version";
            case "status" -> "c.status";
            case "channelCode" -> "pc.channel_code";
            default -> "c.created_at";
        };
        final String direction = query.sortDirection() == SortDirection.ASC ? "ASC" : "DESC";
        return SELECT_FIELDS + " ORDER BY " + column + " " + direction
                + ", c.id DESC LIMIT #{pageSize} OFFSET #{offset}";
    }

    public String findByPublicId() {
        return SELECT_FIELDS + " WHERE c.public_id = #{publicId}";
    }

    public String findById() {
        return SELECT_FIELDS + " WHERE c.id = #{id}";
    }

    public String findActiveByChannelCode() {
        return SELECT_FIELDS + " WHERE pc.channel_code = #{channelCode} AND c.status = 'ACTIVE'"
                + " ORDER BY c.configuration_version DESC LIMIT 1";
    }
}
