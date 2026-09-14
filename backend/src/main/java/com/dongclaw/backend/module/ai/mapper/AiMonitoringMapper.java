package com.dongclaw.backend.module.ai.mapper;

import com.dongclaw.backend.module.ai.mapper.provider.AiMonitoringSqlProvider;
import com.dongclaw.backend.module.ai.model.monitoring.AiCostAmountRecord;
import com.dongclaw.backend.module.ai.model.monitoring.AiCostStatisticRecord;
import com.dongclaw.backend.module.ai.model.monitoring.AiMonitoringSummaryRecord;
import com.dongclaw.backend.module.ai.model.request.monitoring.AiCostStatisticsQuery;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.SelectProvider;

import java.time.OffsetDateTime;
import java.util.List;

@Mapper
public interface AiMonitoringMapper {

    @SelectProvider(type = AiMonitoringSqlProvider.class, method = "costStatistics")
    List<AiCostStatisticRecord> costStatistics(AiCostStatisticsQuery query);

    @Select("""
            SELECT
                (SELECT COUNT(*) FROM ai_service_connection_versions WHERE status = 'ACTIVE')
                    AS active_connection_count,
                (SELECT COUNT(*) FROM ai_models WHERE status = 'ACTIVE')
                    AS active_model_count,
                (SELECT COUNT(*) FROM ai_scene_routes WHERE status = 'ACTIVE')
                    AS active_route_count,
                (SELECT COUNT(*) FROM point_billing_rules WHERE status = 'ACTIVE')
                    AS active_billing_rule_count,
                (SELECT COUNT(*) FROM ai_tasks
                 WHERE status IN (
                     'CREATED', 'POINTS_RESERVED', 'RUNNING',
                     'WAITING_LOCAL', 'WAITING_DOWNLOAD'
                 ))
                    AS running_task_count,
                (SELECT COUNT(*) FROM ai_tasks
                 WHERE (status = 'FAILED' OR (status = 'SETTLED' AND error_code IS NOT NULL))
                   AND COALESCE(completed_at, updated_at) >= #{startAt}
                   AND COALESCE(completed_at, updated_at) < #{endAt})
                    AS failed_task_count24h,
                (SELECT COUNT(*) FROM ai_usage_records
                 WHERE occurred_at >= #{startAt} AND occurred_at < #{endAt})
                    AS request_count24h,
                (SELECT COUNT(*) FROM ai_usage_records
                 WHERE occurred_at >= #{startAt} AND occurred_at < #{endAt}
                   AND succeeded = FALSE) AS failed_request_count24h,
                (SELECT COUNT(*) FROM ai_usage_records
                 WHERE occurred_at >= #{startAt} AND occurred_at < #{endAt}
                   AND cost_basis = 'UNKNOWN') AS unknown_cost_record_count24h,
                (SELECT COUNT(DISTINCT snapshot.connection_version_id)
                 FROM ai_connection_snapshots snapshot
                 INNER JOIN ai_service_connection_versions connection_version
                    ON connection_version.id = snapshot.connection_version_id
                 INNER JOIN (
                    SELECT connection_version_id, MAX(synchronized_at) AS synchronized_at
                    FROM ai_connection_snapshots GROUP BY connection_version_id
                 ) latest ON latest.connection_version_id = snapshot.connection_version_id
                    AND latest.synchronized_at = snapshot.synchronized_at
                 WHERE connection_version.status = 'ACTIVE'
                   AND snapshot.status <> 'HEALTHY') AS unhealthy_connection_count,
                (SELECT MAX(synchronized_at) FROM ai_connection_snapshots) AS latest_snapshot_at
            """)
    AiMonitoringSummaryRecord summary(
            @Param("startAt") OffsetDateTime startAt,
            @Param("endAt") OffsetDateTime endAt);

    @Select("""
            SELECT cost_basis, currency, SUM(cost_minor) AS cost_minor
            FROM ai_usage_records
            WHERE occurred_at >= #{startAt} AND occurred_at < #{endAt}
              AND cost_basis IN ('ACTUAL', 'ESTIMATED')
            GROUP BY cost_basis, currency
            ORDER BY cost_basis, currency
            """)
    List<AiCostAmountRecord> costsByCurrency(
            @Param("startAt") OffsetDateTime startAt,
            @Param("endAt") OffsetDateTime endAt);
}
