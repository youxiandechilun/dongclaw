package com.dongclaw.backend.module.ai.mapper.provider;

import com.dongclaw.backend.module.ai.model.request.usage.AiUsagePageQuery;

public final class AiUsageSqlProvider {

    public static final String SELECT_FIELDS = """
            SELECT ur.id, ur.public_id, ur.task_id, t.public_id AS task_public_id,
                   ur.stage_id, s.public_id AS stage_public_id,
                   ur.connection_version_id,
                   cv.public_id AS connection_configuration_public_id,
                   ur.model_id, m.public_id AS model_public_id,
                   m.display_name AS model_name, ur.price_version_id,
                   pv.public_id AS price_version_public_id, ur.provider_request_id,
                   ur.provider_charge_id, ur.input_units, ur.output_units,
                   ur.image_count, ur.video_seconds, ur.cost_basis, ur.cost_minor,
                   ur.currency, ur.latency_ms, ur.succeeded, ur.result_code,
                   ur.occurred_at, ur.created_at, ur.updated_at
            FROM ai_usage_records ur
            INNER JOIN ai_tasks t ON t.id = ur.task_id
            LEFT JOIN ai_task_stages s ON s.id = ur.stage_id
            INNER JOIN ai_service_connection_versions cv
                ON cv.id = ur.connection_version_id
            INNER JOIN ai_models m ON m.id = ur.model_id
            LEFT JOIN ai_model_price_versions pv ON pv.id = ur.price_version_id
            """;

    public String page(AiUsagePageQuery query) {
        return filtered(query, false) + " ORDER BY ur.occurred_at DESC, ur.id DESC"
                + " LIMIT #{pageSize} OFFSET #{offset}";
    }

    public String count(AiUsagePageQuery query) {
        return filtered(query, true);
    }

    private String filtered(AiUsagePageQuery query, boolean count) {
        final StringBuilder sql = new StringBuilder(count
                ? "SELECT COUNT(*) FROM ai_usage_records ur"
                + " INNER JOIN ai_tasks t ON t.id = ur.task_id"
                + " INNER JOIN ai_models m ON m.id = ur.model_id WHERE 1 = 1"
                : SELECT_FIELDS + " WHERE 1 = 1");
        if (query.taskId() != null) {
            sql.append(" AND t.public_id = #{taskId}");
        }
        if (query.modelId() != null) {
            sql.append(" AND m.public_id = #{modelId}");
        }
        if (query.costBasis() != null) {
            sql.append(" AND ur.cost_basis = #{costBasis}");
        }
        if (query.succeeded() != null) {
            sql.append(" AND ur.succeeded = #{succeeded}");
        }
        return sql.toString();
    }
}
