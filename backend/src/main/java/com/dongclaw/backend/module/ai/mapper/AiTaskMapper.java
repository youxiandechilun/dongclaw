package com.dongclaw.backend.module.ai.mapper;

import com.dongclaw.backend.module.ai.mapper.provider.AiTaskSqlProvider;
import com.dongclaw.backend.module.ai.model.request.task.AiTaskPageQuery;
import com.dongclaw.backend.module.ai.model.request.task.UserAiTaskPageCriteria;
import com.dongclaw.backend.module.ai.model.task.AiTaskCreation;
import com.dongclaw.backend.module.ai.model.task.AiTaskPointRefundClaim;
import com.dongclaw.backend.module.ai.model.task.AiTaskPointRefundRecord;
import com.dongclaw.backend.module.ai.model.task.AiTaskRecord;
import com.dongclaw.backend.module.ai.model.task.AiTaskRetryCreation;
import com.dongclaw.backend.module.ai.model.task.AiTaskStageRecord;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.SelectProvider;
import org.apache.ibatis.annotations.Update;

import java.util.List;
import java.time.OffsetDateTime;

@Mapper
public interface AiTaskMapper {

    @Insert("""
            INSERT INTO ai_tasks (
                public_id, user_id, device_id, assistant_version_id,
                custom_assistant_role_version_id, assistant_code, assistant_type,
                assistant_public_id, task_type, input_type, status, reserved_points,
                connection_version_id, model_id, scene_route_id, billing_rule_id,
                client_version, idempotency_key_hash, request_id
            ) VALUES (
                #{publicId}, #{userId}, #{deviceId}, #{assistantVersionId},
                #{customAssistantRoleVersionId}, #{assistantCode}, #{assistantType},
                #{assistantPublicId}, #{taskType}, #{inputType}, #{status}, #{reservedPoints},
                #{connectionVersionId}, #{modelId}, #{sceneRouteId}, #{billingRuleId},
                #{clientVersion}, #{idempotencyKeyHash}, #{requestId}
            )
            """)
    int insert(AiTaskCreation creation);

    @SelectProvider(type = AiTaskSqlProvider.class, method = "page")
    List<AiTaskRecord> page(AiTaskPageQuery query);

    @SelectProvider(type = AiTaskSqlProvider.class, method = "count")
    long count(AiTaskPageQuery query);

    @SelectProvider(type = AiTaskSqlProvider.class, method = "pageByUser")
    List<AiTaskRecord> pageByUser(UserAiTaskPageCriteria criteria);

    @SelectProvider(type = AiTaskSqlProvider.class, method = "countByUser")
    long countByUser(UserAiTaskPageCriteria criteria);

    @SelectProvider(type = AiTaskSqlProvider.class, method = "findByPublicId")
    AiTaskRecord findByPublicId(@Param("publicId") String publicId);

    @SelectProvider(type = AiTaskSqlProvider.class, method = "findByPublicIdForUpdate")
    AiTaskRecord findByPublicIdForUpdate(@Param("publicId") String publicId);

    @SelectProvider(type = AiTaskSqlProvider.class, method = "findByUserAndIdempotencyHash")
    AiTaskRecord findByUserAndIdempotencyHash(
            @Param("userId") long userId,
            @Param("hash") String hash);

    @Insert("""
            INSERT IGNORE INTO ai_tasks (
                public_id, user_id, device_id, assistant_version_id,
                custom_assistant_role_version_id, assistant_code, assistant_type,
                assistant_public_id, task_type, input_type, status,
                connection_version_id, model_id, scene_route_id, billing_rule_id,
                retry_of_task_id, attempt_number, client_version,
                idempotency_key_hash, request_id
            ) VALUES (
                #{publicId}, #{userId}, #{deviceId}, #{assistantVersionId},
                #{customAssistantRoleVersionId}, #{assistantCode}, #{assistantType},
                #{assistantPublicId}, #{taskType}, #{inputType}, 'CREATED',
                #{connectionVersionId}, #{modelId}, #{sceneRouteId}, #{billingRuleId},
                #{retryOfTaskId}, #{attemptNumber}, #{clientVersion},
                #{idempotencyKeyHash}, #{requestId}
            )
            """)
    int insertRetry(AiTaskRetryCreation creation);

    @Update("""
            UPDATE ai_tasks
            SET status = 'SETTLED', settled_points = #{settledPoints},
                error_code = #{errorCode}, error_message = #{errorMessage},
                completed_at = #{completedAt}, version = version + 1
            WHERE id = #{id} AND status IN ('SUCCEEDED', 'FAILED', 'CANCELLED')
              AND version = #{version} AND #{settledPoints} <= reserved_points
            """)
    int settle(
            @Param("id") long id,
            @Param("version") long version,
            @Param("settledPoints") long settledPoints,
            @Param("errorCode") String errorCode,
            @Param("errorMessage") String errorMessage,
            @Param("completedAt") OffsetDateTime completedAt);

    @Select("""
            SELECT public_id, stage_number, stage_code, status, provider_request_id,
                   error_code, started_at, completed_at, created_at, updated_at
            FROM ai_task_stages WHERE task_id = #{taskId}
            ORDER BY stage_number, id
            """)
    List<AiTaskStageRecord> findStages(@Param("taskId") long taskId);

    @Update("""
            UPDATE ai_tasks
            SET refunded_points = refunded_points + #{points}, version = version + 1
            WHERE id = #{taskId} AND version = #{version}
              AND refunded_points + #{points} <= settled_points
            """)
    int addRefundedPoints(
            @Param("taskId") long taskId,
            @Param("version") long version,
            @Param("points") long points);

    @Insert("""
            INSERT IGNORE INTO ai_task_point_refunds (
                public_id, task_id, points, reason, idempotency_key_hash,
                status, request_fingerprint, requested_by, point_transaction_id
            ) VALUES (
                #{publicId}, #{taskId}, #{points}, #{reason}, #{idempotencyKeyHash},
                #{status}, #{requestFingerprint}, #{requestedBy}, NULL
            )
            """)
    int insertRefundClaim(AiTaskPointRefundClaim claim);

    @Select("""
            SELECT r.id, r.public_id, r.task_id, r.points, r.reason,
                   r.idempotency_key_hash, r.status, r.request_fingerprint,
                   r.requested_by, r.point_transaction_id,
                   pt.public_id AS point_transaction_public_id,
                   r.created_at, r.updated_at
            FROM ai_task_point_refunds r
            LEFT JOIN point_transactions pt ON pt.id = r.point_transaction_id
            WHERE r.idempotency_key_hash = #{hash}
            """)
    AiTaskPointRefundRecord findRefundByHash(@Param("hash") String hash);

    @Update("""
            UPDATE ai_task_point_refunds
            SET status = 'COMPLETED', point_transaction_id = #{transactionId}
            WHERE id = #{id} AND status = 'PROCESSING' AND point_transaction_id IS NULL
            """)
    int completeRefund(
            @Param("id") long id,
            @Param("transactionId") long transactionId);
}
