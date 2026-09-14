package com.dongclaw.backend.module.exception.mapper;

import com.dongclaw.backend.module.exception.model.ExceptionModels;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.OffsetDateTime;
import java.util.List;

@Mapper
public interface SystemExceptionMapper {

    @Select("""
            SELECT 'PAYMENT_CALLBACK_ABNORMAL' AS type, 'HIGH' AS level,
                   'PAYMENT_CALLBACK' AS related_object_type,
                   public_id AS related_object_public_id,
                   '支付回调未通过验签或处理失败' AS impact,
                   '核对供应商通知、验签配置和订单状态后再决定是否重处理' AS suggested_action,
                   COALESCE(processing_code, processing_status) AS evidence_code,
                   CONCAT('PAYMENT_CALLBACK:', public_id) AS fingerprint,
                   created_at AS occurred_at
            FROM payment_callbacks
            WHERE processing_status IN ('ERROR', 'REJECTED') OR signature_valid = FALSE
            UNION ALL
            SELECT 'RECHARGE_CREDIT_DELAY', 'CRITICAL', 'RECHARGE_ORDER', public_id,
                   '支付已经成功但积分在五分钟后仍未到账',
                   '核对支付回调和积分流水，确认后执行受控补偿',
                   status, CONCAT('RECHARGE_CREDIT_DELAY:', public_id), paid_at
            FROM recharge_orders
            WHERE status = 'PAID' AND credited_at IS NULL
              AND paid_at < DATE_SUB(NOW(3), INTERVAL 5 MINUTE)
            UNION ALL
            SELECT 'AI_TASK_SETTLEMENT_DELAY', 'HIGH', 'AI_TASK', public_id,
                   'AI 任务已经成功但在五分钟后仍未完成积分结算',
                   '核对任务执行证据、上游用量和积分账户后执行结算或退款',
                   status, CONCAT('AI_TASK_SETTLEMENT_DELAY:', public_id), completed_at
            FROM ai_tasks
            WHERE status = 'SUCCEEDED'
              AND completed_at < DATE_SUB(NOW(3), INTERVAL 5 MINUTE)
            ORDER BY occurred_at DESC
            LIMIT 300
            """)
    List<ExceptionModels.Candidate> detectedCandidates();

    @Insert("""
            INSERT IGNORE INTO system_exceptions (
                public_id, exception_type, level, related_object_type,
                related_object_public_id, impact, suggested_action,
                evidence_code, fingerprint, status, occurred_at
            ) VALUES (
                #{publicId}, #{candidate.type}, #{candidate.level},
                #{candidate.relatedObjectType}, #{candidate.relatedObjectPublicId},
                #{candidate.impact}, #{candidate.suggestedAction},
                #{candidate.evidenceCode}, #{candidate.fingerprint}, 'OPEN',
                #{candidate.occurredAt}
            )
            """)
    int insertDetected(
            @Param("publicId") String publicId,
            @Param("candidate") ExceptionModels.Candidate candidate);

    @Select("SELECT COUNT(*) FROM system_exceptions")
    long count();

    @Select("""
            SELECT public_id AS exception_id, level, exception_type AS type,
                   CONCAT(related_object_type, ':', related_object_public_id)
                       AS related_object,
                   impact, status, occurred_at, suggested_action
            FROM system_exceptions
            ORDER BY occurred_at DESC, id DESC
            LIMIT #{limit} OFFSET #{offset}
            """)
    List<ExceptionModels.ListItem> page(
            @Param("limit") int limit,
            @Param("offset") int offset);

    @Select("""
            SELECT id, public_id, exception_type, level, related_object_type,
                   related_object_public_id, impact, suggested_action,
                   evidence_code, fingerprint, status, occurred_at,
                   handled_by, handling_reason, handled_at, version,
                   created_at, updated_at
            FROM system_exceptions
            WHERE public_id = #{publicId}
            FOR UPDATE
            """)
    ExceptionModels.Record findForUpdate(@Param("publicId") String publicId);

    @Select("""
            SELECT action.public_id AS action_id, action.action_type,
                   action.previous_status, action.resulting_status,
                   action.reason, administrator.public_id AS administrator_id,
                   action.created_at
            FROM system_exception_actions action
            INNER JOIN administrators administrator
                ON administrator.id = action.administrator_id
            WHERE action.exception_id = #{exceptionId}
            ORDER BY action.created_at, action.id
            """)
    List<ExceptionModels.Action> actions(@Param("exceptionId") long exceptionId);

    @Update("""
            UPDATE system_exceptions
            SET status = #{status}, handled_by = #{administratorId},
                handling_reason = #{reason}, handled_at = #{handledAt},
                version = version + 1
            WHERE id = #{id} AND version = #{version}
            """)
    int updateStatus(
            @Param("id") long id,
            @Param("version") long version,
            @Param("status") ExceptionModels.Status status,
            @Param("administratorId") long administratorId,
            @Param("reason") String reason,
            @Param("handledAt") OffsetDateTime handledAt);

    @Insert("""
            INSERT INTO system_exception_actions (
                public_id, exception_id, action_type, previous_status,
                resulting_status, reason, administrator_id
            ) VALUES (
                #{publicId}, #{exceptionId}, #{actionType}, #{previousStatus},
                #{resultingStatus}, #{reason}, #{administratorId}
            )
            """)
    int insertAction(
            @Param("publicId") String publicId,
            @Param("exceptionId") long exceptionId,
            @Param("actionType") ExceptionModels.ActionType actionType,
            @Param("previousStatus") ExceptionModels.Status previousStatus,
            @Param("resultingStatus") ExceptionModels.Status resultingStatus,
            @Param("reason") String reason,
            @Param("administratorId") long administratorId);

    @Select("""
            SELECT public_id FROM system_exceptions
            WHERE status IN ('OPEN', 'PROCESSING', 'WATCHING')
            ORDER BY level = 'CRITICAL' DESC, level = 'HIGH' DESC,
                     occurred_at DESC, id DESC
            LIMIT 1
            """)
    String latestOpenPublicId();
}
