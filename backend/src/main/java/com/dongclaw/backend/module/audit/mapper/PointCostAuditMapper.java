package com.dongclaw.backend.module.audit.mapper;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.module.audit.model.PointCostAuditItemStatus;
import com.dongclaw.backend.module.audit.model.PointCostAuditMismatchType;
import com.dongclaw.backend.module.audit.model.PointCostAuditModels;
import com.dongclaw.backend.module.audit.model.PointCostAuditStatus;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

@Mapper
public interface PointCostAuditMapper {

    String AUDIT_FIELDS = """
            SELECT audit.id, audit.public_id, audit.audit_date, audit.status,
                   audit.point_transaction_count, audit.task_count,
                   audit.usage_record_count, audit.mismatch_count,
                   audit.mismatch_points, audit.mismatch_cost_minor,
                   audit.requested_by, requester.public_id AS requested_by_public_id,
                   audit.started_at, audit.completed_at, audit.failure_message,
                   audit.version, audit.created_at, audit.updated_at
            FROM point_cost_audits audit
            INNER JOIN administrators requester ON requester.id = audit.requested_by
            """;

    String ITEM_FIELDS = """
            SELECT item.id, item.public_id, item.audit_id, item.mismatch_type,
                   item.task_id, item.task_public_id,
                   item.point_transaction_public_id, item.usage_record_public_id,
                   item.provider_charge_id, item.point_amount,
                   item.upstream_cost_minor, item.currency, item.status,
                   item.resolution_reason, item.resolved_by,
                   resolver.public_id AS resolved_by_public_id, item.resolved_at,
                   item.version, item.created_at, item.updated_at
            FROM point_cost_audit_items item
            LEFT JOIN administrators resolver ON resolver.id = item.resolved_by
            """;

    @Insert("""
            INSERT IGNORE INTO point_cost_audits (
                public_id, audit_date, status, requested_by, started_at
            ) VALUES (
                #{publicId}, #{auditDate}, #{status}, #{requestedBy}, #{startedAt}
            )
            """)
    int insertAudit(PointCostAuditModels.AuditCreation creation);

    @Select(AUDIT_FIELDS + " WHERE audit.public_id = #{publicId}")
    PointCostAuditModels.AuditRecord findAudit(@Param("publicId") String publicId);

    @Select(AUDIT_FIELDS + " ORDER BY audit.created_at DESC, audit.id DESC"
            + " LIMIT #{pageSize} OFFSET #{offset}")
    List<PointCostAuditModels.AuditRecord> page(PageQuery query);

    @Select("SELECT COUNT(*) FROM point_cost_audits")
    long count();

    @Select("""
            SELECT
                (SELECT COUNT(*) FROM point_transactions
                 WHERE created_at >= #{date} AND created_at < DATE_ADD(#{date}, INTERVAL 1 DAY)
                   AND transaction_type IN ('TASK_RESERVATION', 'TASK_SETTLEMENT', 'TASK_REFUND'))
                    AS point_transaction_count,
                (SELECT COUNT(*) FROM ai_tasks
                 WHERE COALESCE(completed_at, created_at) >= #{date}
                   AND COALESCE(completed_at, created_at) < DATE_ADD(#{date}, INTERVAL 1 DAY))
                    AS task_count,
                (SELECT COUNT(*) FROM ai_usage_records
                 WHERE occurred_at >= #{date} AND occurred_at < DATE_ADD(#{date}, INTERVAL 1 DAY))
                    AS usage_record_count
            """)
    PointCostAuditModels.AuditCounts countsForDate(@Param("date") LocalDate date);

    @Select("""
            SELECT task.id AS task_id, task.public_id AS task_public_id,
                   task.status AS task_status, task.error_code,
                   task.reserved_points, task.settled_points, task.refunded_points,
                   COALESCE(rule.failure_charge_points, 0) AS failure_charge_points,
                   COALESCE(points.settlement_count, 0) AS settlement_count,
                   COALESCE(points.settlement_points, 0) AS settlement_points,
                   points.point_transaction_public_id,
                   COALESCE(costs.usage_count, 0) AS usage_count,
                   costs.upstream_cost_minor, costs.currency,
                   costs.usage_record_public_id, costs.provider_charge_id,
                   CASE WHEN duplicates.task_id IS NULL THEN FALSE ELSE TRUE END AS duplicate_charge
            FROM ai_tasks task
            LEFT JOIN point_billing_rules rule ON rule.id = task.billing_rule_id
            LEFT JOIN (
                SELECT SUBSTRING(business_reference, 17, 26) AS task_public_id,
                       COUNT(*) AS settlement_count,
                       SUM(ABS(points_delta)) AS settlement_points,
                       MIN(public_id) AS point_transaction_public_id
                FROM point_transactions
                WHERE transaction_type = 'TASK_SETTLEMENT'
                  AND business_reference REGEXP '^TASK_SETTLEMENT:[0-9A-HJKMNP-TV-Z]{26}'
                  AND created_at >= #{date}
                  AND created_at < DATE_ADD(#{date}, INTERVAL 1 DAY)
                GROUP BY SUBSTRING(business_reference, 17, 26)
            ) points ON points.task_public_id = task.public_id
            LEFT JOIN (
                SELECT task_id, COUNT(*) AS usage_count,
                       SUM(COALESCE(cost_minor, 0)) AS upstream_cost_minor,
                       MAX(currency) AS currency, MIN(public_id) AS usage_record_public_id,
                       MAX(provider_charge_id) AS provider_charge_id
                FROM ai_usage_records
                WHERE occurred_at >= #{date}
                  AND occurred_at < DATE_ADD(#{date}, INTERVAL 1 DAY)
                GROUP BY task_id
            ) costs ON costs.task_id = task.id
            LEFT JOIN (
                SELECT DISTINCT usage.task_id
                FROM ai_usage_records usage
                INNER JOIN (
                    SELECT provider_charge_id
                    FROM ai_usage_records
                    WHERE occurred_at >= #{date}
                      AND occurred_at < DATE_ADD(#{date}, INTERVAL 1 DAY)
                      AND provider_charge_id IS NOT NULL
                    GROUP BY provider_charge_id
                    HAVING COUNT(*) > 1
                ) repeated ON repeated.provider_charge_id = usage.provider_charge_id
                WHERE usage.occurred_at >= #{date}
                  AND usage.occurred_at < DATE_ADD(#{date}, INTERVAL 1 DAY)
            ) duplicates ON duplicates.task_id = task.id
            WHERE (COALESCE(task.completed_at, task.created_at) >= #{date}
                   AND COALESCE(task.completed_at, task.created_at) < DATE_ADD(#{date}, INTERVAL 1 DAY))
               OR points.task_public_id IS NOT NULL
               OR costs.task_id IS NOT NULL
            ORDER BY task.id
            """)
    List<PointCostAuditModels.SourceRecord> sourceRecords(@Param("date") LocalDate date);

    @Insert("""
            INSERT IGNORE INTO point_cost_audit_items (
                public_id, audit_id, mismatch_type, task_id, task_public_id,
                point_transaction_public_id, usage_record_public_id,
                provider_charge_id, point_amount, upstream_cost_minor, currency
            ) VALUES (
                #{publicId}, #{auditId}, #{mismatchType}, #{taskId}, #{taskPublicId},
                #{pointTransactionPublicId}, #{usageRecordPublicId},
                #{providerChargeId}, #{pointAmount}, #{upstreamCostMinor}, #{currency}
            )
            """)
    int insertItem(PointCostAuditModels.ItemCreation creation);

    @Update("""
            UPDATE point_cost_audits
            SET status = #{status}, point_transaction_count = #{counts.pointTransactionCount},
                task_count = #{counts.taskCount}, usage_record_count = #{counts.usageRecordCount},
                mismatch_count = #{mismatchCount}, mismatch_points = #{mismatchPoints},
                mismatch_cost_minor = #{mismatchCostMinor}, completed_at = #{completedAt},
                failure_message = NULL, version = version + 1
            WHERE id = #{auditId} AND status = 'RUNNING'
            """)
    int complete(
            @Param("auditId") long auditId,
            @Param("status") PointCostAuditStatus status,
            @Param("counts") PointCostAuditModels.AuditCounts counts,
            @Param("mismatchCount") long mismatchCount,
            @Param("mismatchPoints") long mismatchPoints,
            @Param("mismatchCostMinor") long mismatchCostMinor,
            @Param("completedAt") OffsetDateTime completedAt);

    @Update("""
            UPDATE point_cost_audits
            SET status = 'FAILED', failure_message = #{message},
                completed_at = #{completedAt}, version = version + 1
            WHERE id = #{auditId} AND status = 'RUNNING'
            """)
    int fail(
            @Param("auditId") long auditId,
            @Param("message") String message,
            @Param("completedAt") OffsetDateTime completedAt);

    @Select("""
            <script>
            SELECT COUNT(*) FROM point_cost_audit_items item
            WHERE item.audit_id = #{auditId}
            <if test="query.mismatchType != null">AND item.mismatch_type = #{query.mismatchType}</if>
            <if test="query.status != null">AND item.status = #{query.status}</if>
            </script>
            """)
    long countItems(
            @Param("auditId") long auditId,
            @Param("query") PointCostAuditModels.ItemQuery query);

    @Select("""
            <script>
            """ + ITEM_FIELDS + """
            WHERE item.audit_id = #{auditId}
            <if test="query.mismatchType != null">AND item.mismatch_type = #{query.mismatchType}</if>
            <if test="query.status != null">AND item.status = #{query.status}</if>
            ORDER BY item.created_at DESC, item.id DESC
            LIMIT #{pageSize} OFFSET #{offset}
            </script>
            """)
    List<PointCostAuditModels.ItemRecord> pageItems(
            @Param("auditId") long auditId,
            @Param("query") PointCostAuditModels.ItemQuery query,
            @Param("pageSize") int pageSize,
            @Param("offset") int offset);

    @Select(ITEM_FIELDS + " WHERE item.public_id = #{itemId} AND item.audit_id = #{auditId}")
    PointCostAuditModels.ItemRecord findItem(
            @Param("auditId") long auditId,
            @Param("itemId") String itemId);

    @Select("""
            SELECT mismatch_type, COUNT(*) AS count,
                   SUM(CASE WHEN status = 'OPEN' THEN 1 ELSE 0 END) AS open_count
            FROM point_cost_audit_items
            WHERE audit_id = #{auditId}
            GROUP BY mismatch_type
            ORDER BY mismatch_type
            """)
    List<PointCostAuditModels.MismatchSummary> summaries(@Param("auditId") long auditId);

    @Update("""
            UPDATE point_cost_audit_items
            SET status = #{status}, resolution_reason = #{reason},
                resolved_by = #{resolvedBy}, resolved_at = #{resolvedAt},
                version = version + 1
            WHERE id = #{itemId} AND audit_id = #{auditId}
              AND status = 'OPEN' AND version = #{version}
            """)
    int resolveItem(
            @Param("auditId") long auditId,
            @Param("itemId") long itemId,
            @Param("status") PointCostAuditItemStatus status,
            @Param("reason") String reason,
            @Param("resolvedBy") long resolvedBy,
            @Param("resolvedAt") OffsetDateTime resolvedAt,
            @Param("version") long version);
}
