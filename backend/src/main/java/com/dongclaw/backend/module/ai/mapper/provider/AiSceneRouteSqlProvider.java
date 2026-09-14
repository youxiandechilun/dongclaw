package com.dongclaw.backend.module.ai.mapper.provider;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.api.SortDirection;

public final class AiSceneRouteSqlProvider {

    public static final String SELECT_FIELDS = """
            SELECT r.id, r.public_id, r.scene_code, r.route_version, r.status,
                   r.required_capability, r.primary_model_id,
                   pm.public_id AS primary_model_public_id,
                   pm.display_name AS primary_model_name,
                   r.fallback_model_id, fm.public_id AS fallback_model_public_id,
                   fm.display_name AS fallback_model_name,
                   r.maximum_retries, r.task_timeout_seconds, r.published_at,
                   r.created_by, r.version, r.created_at, r.updated_at
            FROM ai_scene_routes r
            INNER JOIN ai_models pm ON pm.id = r.primary_model_id
            LEFT JOIN ai_models fm ON fm.id = r.fallback_model_id
            """;

    public String page(PageQuery query) {
        final String column = switch (query.sortBy() == null ? "" : query.sortBy()) {
            case "updatedAt" -> "r.updated_at";
            case "routeVersion" -> "r.route_version";
            case "status" -> "r.status";
            case "sceneCode" -> "r.scene_code";
            default -> "r.created_at";
        };
        final String direction = query.sortDirection() == SortDirection.ASC ? "ASC" : "DESC";
        return SELECT_FIELDS + " ORDER BY " + column + " " + direction
                + ", r.id DESC LIMIT #{pageSize} OFFSET #{offset}";
    }

    public String findByPublicId() {
        return SELECT_FIELDS + " WHERE r.public_id = #{publicId}";
    }

    public String findActiveBySceneCode() {
        return SELECT_FIELDS + " WHERE r.scene_code = #{sceneCode} AND r.status = 'ACTIVE'";
    }
}
