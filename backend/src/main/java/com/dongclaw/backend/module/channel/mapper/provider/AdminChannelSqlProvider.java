package com.dongclaw.backend.module.channel.mapper.provider;

import com.dongclaw.backend.common.api.PageQuery;

public final class AdminChannelSqlProvider {

    public static final String FIELDS = """
            SELECT version.id, version.public_id, version.channel_id,
                   channel.public_id AS channel_public_id, channel.platform_key,
                   version.configuration_version, version.status, version.name,
                   version.environment, version.icon_url, version.external_identifier,
                   version.credential_id, credential.public_id AS credential_public_id,
                   credential.masked_summary AS credential_masked_summary,
                   version.gateway_base_url, version.callback_path,
                   version.allow_private_chat, version.allow_group_chat,
                   version.rate_limit_per_minute, version.validation_status,
                   version.validation_error_code, version.last_validated_at,
                   version.published_at, version.disabled_at, version.version,
                   version.created_at, version.updated_at
            FROM chat_channel_versions version
            INNER JOIN chat_channels channel ON channel.id = version.channel_id
            INNER JOIN security_credentials credential ON credential.id = version.credential_id
            """;

    public String page(PageQuery query) {
        return FIELDS + " ORDER BY version.updated_at DESC, version.id DESC"
                + " LIMIT #{pageSize} OFFSET #{offset}";
    }

    public String count() {
        return "SELECT COUNT(*) FROM chat_channel_versions";
    }
}
