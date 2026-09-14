package com.dongclaw.backend.module.ai.mapper.provider;

import com.dongclaw.backend.module.ai.model.request.task.AiTaskPageQuery;
import com.dongclaw.backend.module.ai.model.request.task.UserAiTaskPageCriteria;
import org.apache.ibatis.jdbc.SQL;

public final class AiTaskSqlProvider {

    public static final String SELECT_FIELDS = """
            SELECT t.id, t.public_id, t.user_id, u.public_id AS user_public_id,
                   t.device_id, d.public_id AS device_public_id,
                   t.assistant_version_id, t.custom_assistant_role_version_id,
                   t.assistant_code,
                   t.assistant_type, t.assistant_public_id, t.task_type, t.input_type,
                   t.status, t.connection_version_id,
                   cv.public_id AS connection_configuration_public_id,
                   t.model_id, m.public_id AS model_public_id, m.display_name AS model_name,
                   t.scene_route_id, sr.public_id AS scene_route_public_id,
                   t.billing_rule_id, br.public_id AS billing_rule_public_id,
                   t.retry_of_task_id, original.public_id AS retry_of_task_public_id,
                   t.attempt_number, t.reserved_points, t.settled_points,
                   t.refunded_points, t.provider_task_id, t.result_downloaded,
                   t.result_expires_at, t.client_version, t.request_id,
                   t.error_code, t.error_message, t.version, t.created_at,
                   t.started_at, t.completed_at, t.updated_at
            FROM ai_tasks t
            INNER JOIN users u ON u.id = t.user_id
            LEFT JOIN usb_devices d ON d.id = t.device_id
            LEFT JOIN ai_service_connection_versions cv ON cv.id = t.connection_version_id
            LEFT JOIN ai_models m ON m.id = t.model_id
            LEFT JOIN ai_scene_routes sr ON sr.id = t.scene_route_id
            LEFT JOIN point_billing_rules br ON br.id = t.billing_rule_id
            LEFT JOIN ai_tasks original ON original.id = t.retry_of_task_id
            """;

    public String page(AiTaskPageQuery query) {
        return select(query, false) + " ORDER BY t.created_at DESC, t.id DESC"
                + " LIMIT #{pageSize} OFFSET #{offset}";
    }

    public String count(AiTaskPageQuery query) {
        return select(query, true);
    }

    private String select(AiTaskPageQuery query, boolean count) {
        final SQL sql = new SQL().SELECT(count ? "COUNT(*)" : SELECT_FIELDS)
                .FROM(count ? taskJoins() : "(" + SELECT_FIELDS + ") task_rows");
        if (!count) {
            return filteredSelectFields(query);
        }
        filters(sql, query);
        return sql.toString();
    }

    private String filteredSelectFields(AiTaskPageQuery query) {
        final StringBuilder sql = new StringBuilder(SELECT_FIELDS).append(" WHERE 1 = 1");
        if (query.status() != null) {
            sql.append(" AND t.status = #{status}");
        }
        if (query.taskType() != null && !query.taskType().isBlank()) {
            sql.append(" AND t.task_type = #{taskType}");
        }
        if (query.keyword() != null && !query.keyword().isBlank()) {
            sql.append(" AND (t.public_id = #{keyword} OR u.public_id = #{keyword}")
                    .append(" OR t.provider_task_id = #{keyword})");
        }
        return sql.toString();
    }

    private String taskJoins() {
        return "ai_tasks t INNER JOIN users u ON u.id = t.user_id";
    }

    private void filters(SQL sql, AiTaskPageQuery query) {
        if (query.status() != null) {
            sql.WHERE("t.status = #{status}");
        }
        if (query.taskType() != null && !query.taskType().isBlank()) {
            sql.WHERE("t.task_type = #{taskType}");
        }
        if (query.keyword() != null && !query.keyword().isBlank()) {
            sql.WHERE("(t.public_id = #{keyword} OR u.public_id = #{keyword}"
                    + " OR t.provider_task_id = #{keyword})");
        }
    }

    public String findByPublicId() {
        return SELECT_FIELDS + " WHERE t.public_id = #{publicId}";
    }

    public String findByPublicIdForUpdate() {
        return SELECT_FIELDS + " WHERE t.public_id = #{publicId} FOR UPDATE";
    }

    public String findByUserAndIdempotencyHash() {
        return SELECT_FIELDS
                + " WHERE t.user_id = #{userId} AND t.idempotency_key_hash = #{hash}";
    }

    public String pageByUser(UserAiTaskPageCriteria criteria) {
        return byUser(criteria.query(), false) + " ORDER BY t.created_at DESC, t.id DESC"
                + " LIMIT #{query.pageSize} OFFSET #{query.offset}";
    }

    public String countByUser(UserAiTaskPageCriteria criteria) {
        return byUser(criteria.query(), true);
    }

    private String byUser(AiTaskPageQuery query, boolean count) {
        final StringBuilder sql = new StringBuilder(count
                ? "SELECT COUNT(*) FROM ai_tasks t INNER JOIN users u ON u.id = t.user_id"
                : SELECT_FIELDS);
        sql.append(" WHERE u.public_id = #{userId}");
        if (query.status() != null) {
            sql.append(" AND t.status = #{query.status}");
        }
        if (query.taskType() != null && !query.taskType().isBlank()) {
            sql.append(" AND t.task_type = #{query.taskType}");
        }
        return sql.toString();
    }
}
