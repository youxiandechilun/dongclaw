package com.dongclaw.backend.module.ai.mapper.provider.client;

public final class ClientAiTaskSqlProvider {

    public static final String SELECT_FIELDS = """
            SELECT task.id, task.public_id, task.user_id, task.device_id,
                   device.public_id AS device_public_id,
                   task.session_id, session.public_id AS session_public_id,
                   task.source_message_id,
                   source_message.public_id AS source_message_public_id,
                   task.assistant_version_id,
                   task.custom_assistant_role_version_id,
                   task.assistant_public_id, task.assistant_code, task.assistant_type,
                   CASE task.assistant_type
                       WHEN 'OFFICIAL' THEN official_version.name
                       ELSE custom.name
                   END AS assistant_name,
                   CASE task.assistant_type
                       WHEN 'OFFICIAL' THEN official_version.avatar_url
                       ELSE CONCAT('/api/public/v1/avatar-resources/',
                                   custom_avatar.public_id, '/content?v=',
                                   custom_avatar.resource_version)
                   END AS assistant_avatar_url,
                   CASE task.assistant_type
                       WHEN 'OFFICIAL' THEN official_version.role_instruction
                       ELSE custom_role.role_instruction
                   END AS assistant_role_instruction,
                   task.connection_version_id, task.model_id,
                   model.provider_model_identifier, model.maximum_output_units,
                   task.scene_route_id, route.scene_code AS route_scene_code,
                   route.fallback_model_id,
                   route.maximum_retries, route.task_timeout_seconds,
                   task.retry_of_task_id,
                   retry_source.public_id AS retry_of_task_public_id,
                   task.attempt_number, task.task_type, task.input_type,
                   task.local_workspace_enabled,
                   task.status, task.billing_rule_id,
                   billing.reserved_points AS estimated_points,
                   billing.base_points, billing.input_units_per_point,
                   billing.output_units_per_point, billing.image_points,
                   billing.video_second_points, billing.maximum_settled_points,
                   billing.failure_charge_points,
                   task.reserved_points, task.settled_points, task.refunded_points,
                   source_message.content AS source_message_content,
                   source_message.origin AS source_message_origin,
                   source_message.origin_channel_label, task.error_code, task.error_message,
                   task.idempotency_key_hash, task.request_fingerprint,
                   task.confirmation_idempotency_key_hash,
                   task.confirmation_request_fingerprint,
                   task.version, task.created_at, task.completed_at, task.updated_at
            FROM ai_tasks task
            LEFT JOIN usb_devices device ON device.id = task.device_id
            INNER JOIN chat_sessions session ON session.id = task.session_id
            INNER JOIN chat_messages source_message ON source_message.id = task.source_message_id
            LEFT JOIN official_assistant_versions official_version
                ON official_version.id = task.assistant_version_id
            LEFT JOIN official_assistants official
                ON official.id = official_version.assistant_id
            LEFT JOIN custom_assistant_role_versions custom_role
                ON custom_role.id = task.custom_assistant_role_version_id
            LEFT JOIN custom_assistants custom ON custom.id = custom_role.assistant_id
            LEFT JOIN avatar_resources custom_avatar
                ON custom_avatar.id = custom.avatar_resource_id
            INNER JOIN point_billing_rules billing ON billing.id = task.billing_rule_id
            INNER JOIN ai_models model ON model.id = task.model_id
            INNER JOIN ai_scene_routes route ON route.id = task.scene_route_id
            LEFT JOIN ai_tasks retry_source ON retry_source.id = task.retry_of_task_id
            """;

    public String findByUserAndPublicId() {
        return SELECT_FIELDS + " WHERE task.user_id = #{userId} AND task.public_id = #{publicId}";
    }

    public String findByUserAndPublicIdForUpdate() {
        return findByUserAndPublicId() + " FOR UPDATE";
    }

    public String findByUserAndIdempotencyHash() {
        return SELECT_FIELDS
                + " WHERE task.user_id = #{userId} AND task.idempotency_key_hash = #{hash}";
    }

    public String findByUserAndSourceMessage() {
        return SELECT_FIELDS
                + " WHERE task.user_id = #{userId} AND task.source_message_id = #{messageId}"
                + " ORDER BY task.id LIMIT 1";
    }

    public String runningByUser() {
        return SELECT_FIELDS
                + " WHERE task.user_id = #{userId}"
                + " AND task.status IN ('CREATED', 'POINTS_RESERVED', 'RUNNING', 'WAITING_LOCAL', 'WAITING_DOWNLOAD')"
                + " ORDER BY task.updated_at DESC, task.id DESC";
    }
}
