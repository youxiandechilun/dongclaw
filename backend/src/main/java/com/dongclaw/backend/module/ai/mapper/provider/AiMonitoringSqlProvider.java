package com.dongclaw.backend.module.ai.mapper.provider;

import com.dongclaw.backend.module.ai.model.request.monitoring.AiCostStatisticsQuery;

public final class AiMonitoringSqlProvider {

    public String costStatistics(AiCostStatisticsQuery query) {
        final Dimension dimension = switch (query.groupBy()) {
            case DAY -> new Dimension(
                    "DATE_FORMAT(ur.occurred_at, '%Y-%m-%d')",
                    "DATE_FORMAT(ur.occurred_at, '%Y-%m-%d')");
            case MODEL -> new Dimension("m.public_id", "m.display_name");
            case CONNECTION -> new Dimension("c.public_id", "c.display_name");
            case COST_BASIS -> new Dimension("ur.cost_basis", "ur.cost_basis");
        };
        return "SELECT " + dimension.key() + " AS dimension_key, "
                + dimension.name() + " AS dimension_name, ur.cost_basis, ur.currency,"
                + " COUNT(*) AS request_count, SUM(CASE WHEN ur.succeeded THEN 1 ELSE 0 END)"
                + " AS succeeded_count, COALESCE(SUM(ur.input_units), 0) AS input_units,"
                + " COALESCE(SUM(ur.output_units), 0) AS output_units,"
                + " COALESCE(SUM(ur.image_count), 0) AS image_count,"
                + " COALESCE(SUM(ur.video_seconds), 0) AS video_seconds,"
                + " SUM(ur.cost_minor) AS cost_minor FROM ai_usage_records ur"
                + " INNER JOIN ai_models m ON m.id = ur.model_id"
                + " INNER JOIN ai_service_connection_versions cv"
                + " ON cv.id = ur.connection_version_id"
                + " INNER JOIN ai_service_connections c ON c.id = cv.connection_id"
                + " WHERE ur.occurred_at >= #{startAt} AND ur.occurred_at < #{endAt}"
                + " GROUP BY " + dimension.key() + ", " + dimension.name()
                + ", ur.cost_basis, ur.currency"
                + " ORDER BY " + dimension.key() + ", ur.cost_basis, ur.currency";
    }

    private record Dimension(String key, String name) {
    }
}
