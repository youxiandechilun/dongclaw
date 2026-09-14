package com.dongclaw.backend.module.dashboard.mapper;

import com.dongclaw.backend.module.dashboard.model.DashboardModels;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDate;
import java.util.List;

@Mapper
public interface DashboardMapper {

    @Select("""
            SELECT
                (SELECT COUNT(*) FROM users) AS total_users,
                (SELECT COUNT(*) FROM users WHERE created_at >= CURRENT_DATE()) AS today_new_users,
                (SELECT COALESCE(SUM(amount_fen), 0) FROM recharge_orders
                 WHERE status IN ('PAID', 'CREDITED', 'REFUNDING')
                   AND paid_at >= CURRENT_DATE()) AS today_recharge_amount,
                (SELECT COALESCE(SUM(amount_fen), 0) FROM recharge_orders
                 WHERE status IN ('PAID', 'CREDITED', 'REFUNDING')
                   AND paid_at >= DATE_FORMAT(CURRENT_DATE(), '%Y-%m-01')) AS month_recharge_amount,
                (SELECT COALESCE(SUM(settled_points), 0) FROM ai_tasks
                 WHERE completed_at >= CURRENT_DATE()) AS today_point_consumption,
                (SELECT COALESCE(SUM(settled_points), 0) FROM ai_tasks
                 WHERE completed_at >= CURRENT_DATE() - INTERVAL 1 DAY
                   AND completed_at < CURRENT_DATE()) AS yesterday_point_consumption,
                (SELECT COALESCE(SUM(cost_minor), 0) FROM ai_usage_records
                 WHERE currency = 'CNY' AND occurred_at >= CURRENT_DATE()) AS today_upstream_cost,
                (SELECT latest.balance_minor FROM (
                    SELECT snapshot.balance_minor, connection.display_name,
                           ROW_NUMBER() OVER (
                               PARTITION BY snapshot.connection_version_id
                               ORDER BY snapshot.synchronized_at DESC, snapshot.id DESC
                           ) AS snapshot_rank
                    FROM ai_connection_snapshots snapshot
                    INNER JOIN ai_service_connection_versions version
                        ON version.id = snapshot.connection_version_id
                    INNER JOIN ai_service_connections connection
                        ON connection.id = version.connection_id
                    WHERE snapshot.currency = 'CNY'
                ) latest WHERE latest.snapshot_rank = 1
                  ORDER BY latest.balance_minor LIMIT 1) AS lowest_service_balance,
                (SELECT latest.display_name FROM (
                    SELECT snapshot.balance_minor, connection.display_name,
                           ROW_NUMBER() OVER (
                               PARTITION BY snapshot.connection_version_id
                               ORDER BY snapshot.synchronized_at DESC, snapshot.id DESC
                           ) AS snapshot_rank
                    FROM ai_connection_snapshots snapshot
                    INNER JOIN ai_service_connection_versions version
                        ON version.id = snapshot.connection_version_id
                    INNER JOIN ai_service_connections connection
                        ON connection.id = version.connection_id
                    WHERE snapshot.currency = 'CNY'
                ) latest WHERE latest.snapshot_rank = 1
                  ORDER BY latest.balance_minor LIMIT 1) AS lowest_service_name
            """)
    DashboardModels.SummaryAggregate summary();

    @Select("""
            SELECT COUNT(*) AS total_tasks,
                   COALESCE(SUM(status IN ('SUCCEEDED', 'SETTLED')), 0) AS success_tasks
            FROM ai_tasks WHERE created_at >= CURRENT_DATE()
            """)
    DashboardModels.TaskCounts todayTaskCounts();

    @Select("""
            SELECT days.time,
                   COALESCE(recharge.amount, 0) AS recharge_amount,
                   COALESCE(task_aggregate.points, 0) AS point_consumption,
                   COALESCE(usage_aggregate.cost, 0) AS upstream_cost
            FROM (
                SELECT DATE(created_at) AS time FROM users
                WHERE created_at >= #{startDate}
                UNION SELECT DATE(paid_at) FROM recharge_orders
                WHERE paid_at >= #{startDate}
                UNION SELECT DATE(completed_at) FROM ai_tasks
                WHERE completed_at >= #{startDate}
                UNION SELECT DATE(occurred_at) FROM ai_usage_records
                WHERE occurred_at >= #{startDate}
            ) days
            LEFT JOIN (
                SELECT DATE(paid_at) AS time, SUM(amount_fen) AS amount
                FROM recharge_orders
                WHERE paid_at >= #{startDate}
                  AND status IN ('PAID', 'CREDITED', 'REFUNDING')
                GROUP BY DATE(paid_at)
            ) recharge ON recharge.time = days.time
            LEFT JOIN (
                SELECT DATE(completed_at) AS time, SUM(settled_points) AS points
                FROM ai_tasks WHERE completed_at >= #{startDate}
                GROUP BY DATE(completed_at)
            ) task_aggregate ON task_aggregate.time = days.time
            LEFT JOIN (
                SELECT DATE(occurred_at) AS time, SUM(cost_minor) AS cost
                FROM ai_usage_records
                WHERE occurred_at >= #{startDate} AND currency = 'CNY'
                GROUP BY DATE(occurred_at)
            ) usage_aggregate ON usage_aggregate.time = days.time
            ORDER BY days.time
            """)
    List<DashboardModels.BusinessAggregate> businessTrends(
            @Param("startDate") LocalDate startDate);

    @Select("""
            WITH dates AS (
                SELECT DATE(created_at) AS time FROM users WHERE created_at >= #{startDate}
                UNION SELECT DATE(created_at) FROM ai_tasks WHERE created_at >= #{startDate}
                UNION SELECT DATE(paid_at) FROM recharge_orders WHERE paid_at >= #{startDate}
            ), first_recharge AS (
                SELECT user_id, DATE(MIN(paid_at)) AS first_date
                FROM recharge_orders
                WHERE paid_at IS NOT NULL AND status IN ('PAID', 'CREDITED', 'REFUNDING')
                GROUP BY user_id
            )
            SELECT dates.time,
                   (SELECT COUNT(*) FROM users u WHERE DATE(u.created_at) = dates.time) AS new_users,
                   (SELECT COUNT(*) FROM users u WHERE DATE(u.last_active_at) = dates.time) AS active_users,
                   (SELECT COUNT(DISTINCT r.user_id) FROM recharge_orders r
                    WHERE DATE(r.paid_at) = dates.time
                      AND r.status IN ('PAID', 'CREDITED', 'REFUNDING')) AS recharge_users,
                   (SELECT COUNT(*) FROM first_recharge f WHERE f.first_date = dates.time)
                       AS first_recharge_users,
                   (SELECT COUNT(*) FROM ai_tasks t WHERE DATE(t.created_at) = dates.time)
                       AS total_tasks,
                   (SELECT COUNT(*) FROM ai_tasks t WHERE DATE(t.created_at) = dates.time
                      AND t.status IN ('SUCCEEDED', 'SETTLED')) AS success_tasks,
                   (SELECT COUNT(*) FROM ai_tasks t WHERE DATE(t.created_at) = dates.time
                      AND t.status = 'FAILED') AS failed_tasks,
                   (SELECT CAST(AVG(TIMESTAMPDIFF(MICROSECOND, t.started_at, t.completed_at)) / 1000
                        AS UNSIGNED) FROM ai_tasks t WHERE DATE(t.created_at) = dates.time
                      AND t.started_at IS NOT NULL AND t.completed_at IS NOT NULL)
                       AS average_duration_millis
            FROM dates ORDER BY dates.time
            """)
    List<DashboardModels.UserTaskAggregate> userTaskTrends(
            @Param("startDate") LocalDate startDate);

    @Select("""
            SELECT assistant.public_id AS assistant_id,
                   COALESCE(active_version.name, assistant.assistant_code) AS name,
                   COALESCE(task_metric.users, 0) AS users,
                   COALESCE(task_metric.tasks, 0) AS tasks,
                   COALESCE(task_metric.point_consumption, 0) AS point_consumption,
                   COALESCE(cost_metric.upstream_cost, 0) AS upstream_cost,
                   COALESCE(task_metric.success_tasks, 0) AS success_tasks
            FROM official_assistants assistant
            LEFT JOIN official_assistant_versions active_version
                ON active_version.assistant_id = assistant.id AND active_version.status = 'ACTIVE'
            LEFT JOIN (
                SELECT task_version.assistant_id,
                       COUNT(DISTINCT task.user_id) AS users,
                       COUNT(*) AS tasks,
                       SUM(task.settled_points) AS point_consumption,
                       SUM(task.status IN ('SUCCEEDED', 'SETTLED')) AS success_tasks
                FROM ai_tasks task
                INNER JOIN official_assistant_versions task_version
                    ON task_version.id = task.assistant_version_id
                GROUP BY task_version.assistant_id
            ) task_metric ON task_metric.assistant_id = assistant.id
            LEFT JOIN (
                SELECT task_version.assistant_id, SUM(usage_record.cost_minor) AS upstream_cost
                FROM ai_usage_records usage_record
                INNER JOIN ai_tasks task ON task.id = usage_record.task_id
                INNER JOIN official_assistant_versions task_version
                    ON task_version.id = task.assistant_version_id
                WHERE usage_record.currency = 'CNY'
                GROUP BY task_version.assistant_id
            ) cost_metric ON cost_metric.assistant_id = assistant.id
            ORDER BY tasks DESC, assistant.id
            LIMIT 10
            """)
    List<DashboardModels.AssistantRankingAggregate> officialAssistantRanking();

    @Select("""
            SELECT
                (SELECT COUNT(*) FROM custom_assistants) AS total_assistants,
                (SELECT COUNT(*) FROM custom_assistants
                 WHERE created_at >= CURRENT_DATE()) AS today_assistants,
                (SELECT COUNT(*) FROM custom_assistants
                 WHERE status = 'ACTIVE') AS active_assistants,
                (SELECT COUNT(*) FROM assistant_wizard_sessions) AS wizard_sessions,
                (SELECT COUNT(*) FROM assistant_wizard_sessions
                 WHERE status = 'COMPLETED') AS completed_wizard_sessions,
                (SELECT COUNT(*) FROM skill_installations) AS total_skill_installations,
                (SELECT COUNT(*) FROM skill_installations
                 WHERE created_at >= CURRENT_DATE()) AS today_skill_installations
            """)
    DashboardModels.CustomMetricAggregate customMetrics();
}
