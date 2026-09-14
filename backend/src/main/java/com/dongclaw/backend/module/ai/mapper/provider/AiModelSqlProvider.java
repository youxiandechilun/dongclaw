package com.dongclaw.backend.module.ai.mapper.provider;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.api.SortDirection;

public final class AiModelSqlProvider {

    public static final String SELECT_FIELDS = """
            SELECT m.id, m.public_id, m.model_key, m.model_version,
                   m.connection_version_id,
                   v.public_id AS connection_configuration_public_id,
                   c.public_id AS connection_public_id, c.display_name AS connection_name,
                   m.display_name, m.provider_model_identifier, m.status,
                   m.text_generation, m.image_understanding, m.image_generation,
                   m.video_generation, m.tool_calling, m.maximum_input_units,
                   m.maximum_output_units, m.last_validation_code,
                   m.last_validation_message, m.last_validated_at, m.enabled_at,
                   m.disabled_at, m.created_by, m.version, m.created_at, m.updated_at
            FROM ai_models m
            INNER JOIN ai_service_connection_versions v ON v.id = m.connection_version_id
            INNER JOIN ai_service_connections c ON c.id = v.connection_id
            """;

    public String page(PageQuery query) {
        final String column = switch (query.sortBy() == null ? "" : query.sortBy()) {
            case "updatedAt" -> "m.updated_at";
            case "modelVersion" -> "m.model_version";
            case "status" -> "m.status";
            case "modelKey" -> "m.model_key";
            default -> "m.created_at";
        };
        final String direction = query.sortDirection() == SortDirection.ASC ? "ASC" : "DESC";
        return SELECT_FIELDS + " ORDER BY " + column + " " + direction
                + ", m.id DESC LIMIT #{pageSize} OFFSET #{offset}";
    }

    public String findByPublicId() {
        return SELECT_FIELDS + " WHERE m.public_id = #{publicId}";
    }

    public String findById() {
        return SELECT_FIELDS + " WHERE m.id = #{id}";
    }
}
