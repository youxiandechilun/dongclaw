package com.dongclaw.backend.module.system.mapper;

public final class SystemStatusSqlProvider {

    private SystemStatusSqlProvider() {
    }

    public static String dependencyEvidence() {
        return """
                SELECT 'AI_SERVICE_CONNECTION' AS dependency,
                       COUNT(*) AS configured_count,
                       COALESCE(SUM(status = 'ACTIVE'), 0) AS healthy_count,
                       MAX(CASE WHEN status = 'ACTIVE' THEN last_validated_at END)
                           AS last_succeeded_at,
                       COALESCE(SUM(status = 'ERROR'), 0) AS failure_count,
                       (SELECT snapshot.average_latency_ms
                        FROM ai_connection_snapshots snapshot
                        ORDER BY snapshot.synchronized_at DESC LIMIT 1) AS latency_ms
                FROM ai_service_connection_versions
                WHERE status IN ('ACTIVE', 'ERROR')

                UNION ALL

                SELECT 'PAYMENT_CALLBACK',
                       COUNT(*), COALESCE(SUM(status = 'ACTIVE'), 0),
                       MAX(last_callback_at),
                       (SELECT COUNT(*) FROM payment_callbacks
                        WHERE processing_status IN ('ERROR', 'REJECTED')
                          AND created_at >= DATE_SUB(NOW(3), INTERVAL 24 HOUR)),
                       NULL
                FROM payment_channel_configurations
                WHERE status IN ('ACTIVE', 'ERROR')

                UNION ALL

                SELECT 'AI_CREATION_WIZARD', COUNT(*),
                       COALESCE(SUM(route.status = 'ACTIVE'
                           AND model.status = 'ACTIVE'
                           AND connection.status = 'ACTIVE'), 0),
                       MAX(CASE WHEN model.status = 'ACTIVE'
                           THEN model.last_validated_at END),
                       COALESCE(SUM(model.status = 'ERROR'
                           OR connection.status = 'ERROR'), 0), NULL
                FROM custom_assistant_creation_settings settings
                LEFT JOIN ai_scene_routes route ON route.id = settings.scene_route_id
                LEFT JOIN ai_models model ON model.id = route.primary_model_id
                LEFT JOIN ai_service_connection_versions connection
                    ON connection.id = model.connection_version_id

                UNION ALL

                SELECT 'IMAGE_MODEL', COUNT(*),
                       COALESCE(SUM(model.status = 'ACTIVE'
                           AND connection.status = 'ACTIVE'), 0),
                       MAX(CASE WHEN model.status = 'ACTIVE'
                           THEN model.last_validated_at END),
                       COALESCE(SUM(model.status = 'ERROR'
                           OR connection.status = 'ERROR'), 0), NULL
                FROM ai_models model
                INNER JOIN ai_service_connection_versions connection
                    ON connection.id = model.connection_version_id
                WHERE model.image_generation = TRUE
                  AND model.status IN ('ACTIVE', 'ERROR')

                UNION ALL

                SELECT 'VIDEO_MODEL', COUNT(*),
                       COALESCE(SUM(model.status = 'ACTIVE'
                           AND connection.status = 'ACTIVE'), 0),
                       MAX(CASE WHEN model.status = 'ACTIVE'
                           THEN model.last_validated_at END),
                       COALESCE(SUM(model.status = 'ERROR'
                           OR connection.status = 'ERROR'), 0), NULL
                FROM ai_models model
                INNER JOIN ai_service_connection_versions connection
                    ON connection.id = model.connection_version_id
                WHERE model.video_generation = TRUE
                  AND model.status IN ('ACTIVE', 'ERROR')

                UNION ALL

                SELECT 'SMS_SERVICE', COUNT(*),
                       COALESCE(SUM(configuration.status = 'ACTIVE'), 0),
                       MAX(CASE WHEN configuration.status = 'ACTIVE'
                           THEN configuration.last_validated_at END),
                       COALESCE(SUM(configuration.status = 'ERROR'), 0), NULL
                FROM message_provider_configurations configuration
                INNER JOIN message_providers provider
                    ON provider.id = configuration.provider_id
                WHERE provider.channel_type = 'SMS'
                  AND configuration.status IN ('ACTIVE', 'ERROR')

                UNION ALL

                SELECT 'WECHAT_LOGIN_CALLBACK', COUNT(*),
                       COALESCE(SUM(status = 'ACTIVE'), 0),
                       MAX(CASE WHEN status = 'ACTIVE' THEN last_validated_at END),
                       COALESCE(SUM(status = 'ERROR'), 0), NULL
                FROM user_auth_configurations
                WHERE wechat_enabled = TRUE AND status IN ('ACTIVE', 'ERROR')

                UNION ALL

                SELECT channel.channel_code, COUNT(*),
                       COALESCE(SUM(configuration.status = 'ACTIVE'), 0),
                       MAX(CASE WHEN configuration.status = 'ACTIVE'
                           THEN configuration.last_validated_at END),
                       COALESCE(SUM(configuration.status = 'ERROR'), 0), NULL
                FROM payment_channel_configurations configuration
                INNER JOIN payment_channels channel ON channel.id = configuration.channel_id
                WHERE channel.channel_code IN ('WECHAT_PAY', 'ALIPAY')
                  AND configuration.status IN ('ACTIVE', 'ERROR')
                GROUP BY channel.channel_code

                UNION ALL

                SELECT 'CHAT_CHANNEL', COUNT(*),
                       COALESCE(SUM(status = 'ACTIVE'
                           AND validation_status = 'PASSED'), 0),
                       MAX(CASE WHEN validation_status = 'PASSED'
                           THEN last_validated_at END),
                       COALESCE(SUM(validation_status = 'FAILED'), 0), NULL
                FROM chat_channel_versions
                WHERE status IN ('ACTIVE', 'ERROR')

                UNION ALL

                SELECT 'SKILL_MARKETPLACE', COUNT(*),
                       COALESCE(SUM(version.status = 'PUBLISHED'
                           AND version.signature_verified = TRUE), 0),
                       MAX(version.released_at),
                       COALESCE(SUM(version.id IS NULL
                           OR version.status <> 'PUBLISHED'
                           OR version.signature_verified = FALSE), 0), NULL
                FROM skills skill
                LEFT JOIN skill_versions version ON version.id = skill.current_version_id
                WHERE skill.status IN ('PUBLISHED', 'PAUSED')

                UNION ALL

                SELECT 'CLIENT_RELEASE_SERVICE', 1, 1,
                       MAX(published_at),
                       COALESCE(SUM(signature_status = 'INVALID'), 0), NULL
                FROM client_releases

                UNION ALL

                SELECT 'RECENT_ERRORS', 1,
                       CASE WHEN totals.failure_count = 0 THEN 1 ELSE 0 END,
                       NULL, totals.failure_count, NULL
                FROM (
                    SELECT
                        (SELECT COUNT(*) FROM ai_tasks
                         WHERE status = 'FAILED'
                           AND updated_at >= DATE_SUB(NOW(3), INTERVAL 24 HOUR))
                        + (SELECT COUNT(*) FROM payment_callbacks
                           WHERE processing_status IN ('ERROR', 'REJECTED')
                             AND created_at >= DATE_SUB(NOW(3), INTERVAL 24 HOUR))
                        + (SELECT COUNT(*) FROM message_deliveries
                           WHERE status = 'FAILED'
                             AND created_at >= DATE_SUB(NOW(3), INTERVAL 24 HOUR))
                        + (SELECT COUNT(*) FROM chat_channel_events
                           WHERE processing_status = 'FAILED'
                             AND created_at >= DATE_SUB(NOW(3), INTERVAL 24 HOUR))
                        AS failure_count
                ) totals
                """;
    }
}
