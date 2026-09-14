package com.dongclaw.backend.module.ai.mapper.provider;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.api.SortDirection;

public final class AiConnectionSqlProvider {

    public static final String SELECT_FIELDS = """
            SELECT v.id, v.public_id, v.connection_id,
                   c.public_id AS connection_public_id, c.connection_key, c.display_name,
                   v.configuration_version, v.status, v.protocol, v.base_uri,
                   v.api_key_credential_public_id, v.validation_model_identifier,
                   v.request_timeout_ms, v.maximum_concurrency, v.warning_balance_minor,
                   v.currency, v.last_validation_code, v.last_validation_message,
                   v.last_validated_at, v.published_at, v.disabled_at, v.created_by,
                   v.version, v.created_at, v.updated_at
            FROM ai_service_connection_versions v
            INNER JOIN ai_service_connections c ON c.id = v.connection_id
            """;

    public String page(PageQuery query) {
        final String column = switch (query.sortBy() == null ? "" : query.sortBy()) {
            case "updatedAt" -> "v.updated_at";
            case "configurationVersion" -> "v.configuration_version";
            case "status" -> "v.status";
            case "connectionKey" -> "c.connection_key";
            default -> "v.created_at";
        };
        final String direction = query.sortDirection() == SortDirection.ASC ? "ASC" : "DESC";
        return SELECT_FIELDS + " ORDER BY " + column + " " + direction
                + ", v.id DESC LIMIT #{pageSize} OFFSET #{offset}";
    }

    public String findByPublicId() {
        return SELECT_FIELDS + " WHERE v.public_id = #{publicId}";
    }

    public String findById() {
        return SELECT_FIELDS + " WHERE v.id = #{id}";
    }

    public String findActiveByConnectionId() {
        return SELECT_FIELDS + " WHERE v.connection_id = #{connectionId} AND v.status = 'ACTIVE'";
    }
}
