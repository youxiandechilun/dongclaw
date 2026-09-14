package com.dongclaw.backend.module.ai.mapper.client;

import com.dongclaw.backend.module.ai.mapper.provider.client.ClientAiTaskSqlProvider;
import com.dongclaw.backend.module.ai.model.task.AiTaskStatus;
import com.dongclaw.backend.module.ai.model.task.AiTaskStageRecord;
import com.dongclaw.backend.module.ai.model.task.client.ClientAiTaskCreation;
import com.dongclaw.backend.module.ai.model.task.client.ClientAiTaskRecord;
import com.dongclaw.backend.module.ai.model.task.client.ClientAiTaskRetryCreation;
import com.dongclaw.backend.module.ai.model.task.client.ClientTaskStageCreation;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.SelectProvider;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.OffsetDateTime;
import java.util.List;

@Mapper
public interface ClientAiTaskMapper {

    @Insert("""
            INSERT IGNORE INTO ai_tasks (
                public_id, user_id, device_id, session_id, source_message_id,
                assistant_version_id, custom_assistant_role_version_id,
                assistant_code, assistant_type,
                assistant_public_id, task_type, input_type, local_workspace_enabled, status,
                connection_version_id, model_id, scene_route_id, billing_rule_id,
                reserved_points, idempotency_key_hash, request_fingerprint, request_id
            ) VALUES (
                #{publicId}, #{userId}, NULL, #{sessionId}, #{sourceMessageId},
                #{assistantVersionId}, #{customAssistantRoleVersionId},
                #{assistantCode}, #{assistantType},
                #{assistantPublicId}, #{taskType}, #{inputType}, #{localWorkspaceEnabled}, 'CREATED',
                #{connectionVersionId}, #{modelId}, #{sceneRouteId}, #{billingRuleId},
                0, #{idempotencyKeyHash}, #{requestFingerprint}, #{requestId}
            )
            """)
    int insert(ClientAiTaskCreation creation);

    @Insert("""
            INSERT IGNORE INTO ai_tasks (
                public_id, user_id, device_id, session_id, source_message_id,
                assistant_version_id, custom_assistant_role_version_id,
                assistant_code, assistant_type,
                assistant_public_id, task_type, input_type, local_workspace_enabled, status,
                connection_version_id, model_id, scene_route_id, billing_rule_id,
                retry_of_task_id, attempt_number, reserved_points,
                idempotency_key_hash, request_fingerprint, request_id
            ) VALUES (
                #{publicId}, #{userId}, NULL, #{sessionId}, #{sourceMessageId},
                #{assistantVersionId}, #{customAssistantRoleVersionId},
                #{assistantCode}, #{assistantType},
                #{assistantPublicId}, #{taskType}, #{inputType}, #{localWorkspaceEnabled}, 'CREATED',
                #{connectionVersionId}, #{modelId}, #{sceneRouteId}, #{billingRuleId},
                #{sourceTaskId}, #{attemptNumber}, 0,
                #{idempotencyKeyHash}, #{requestFingerprint}, #{requestId}
            )
            """)
    int insertRetry(ClientAiTaskRetryCreation creation);

    @SelectProvider(type = ClientAiTaskSqlProvider.class, method = "findByUserAndPublicId")
    ClientAiTaskRecord findByUserAndPublicId(
            @Param("userId") long userId, @Param("publicId") String publicId);

    @SelectProvider(type = ClientAiTaskSqlProvider.class, method = "findByUserAndPublicIdForUpdate")
    ClientAiTaskRecord findByUserAndPublicIdForUpdate(
            @Param("userId") long userId, @Param("publicId") String publicId);

    @SelectProvider(type = ClientAiTaskSqlProvider.class, method = "findByUserAndIdempotencyHash")
    ClientAiTaskRecord findByUserAndIdempotencyHash(
            @Param("userId") long userId, @Param("hash") String hash);

    @SelectProvider(type = ClientAiTaskSqlProvider.class, method = "findByUserAndSourceMessage")
    ClientAiTaskRecord findByUserAndSourceMessage(
            @Param("userId") long userId, @Param("messageId") long messageId);

    @SelectProvider(type = ClientAiTaskSqlProvider.class, method = "runningByUser")
    List<ClientAiTaskRecord> runningByUser(@Param("userId") long userId);

    @Select("""
            SELECT task.public_id
            FROM ai_tasks task
            INNER JOIN chat_sessions session ON session.id = task.session_id
            WHERE task.user_id = #{userId}
              AND session.public_id = #{sessionPublicId}
              AND session.deleted_at IS NULL
              AND task.status IN (
                  'CREATED', 'POINTS_RESERVED', 'RUNNING', 'WAITING_LOCAL', 'WAITING_DOWNLOAD'
              )
            ORDER BY task.id
            FOR UPDATE
            """)
    List<String> findActivePublicIdsBySession(
            @Param("userId") long userId,
            @Param("sessionPublicId") String sessionPublicId);

    @Select("""
            SELECT status
            FROM ai_tasks
            WHERE user_id = #{userId} AND public_id = #{publicId}
            """)
    AiTaskStatus findStatus(
            @Param("userId") long userId,
            @Param("publicId") String publicId);

    @Select("""
            SELECT public_id, stage_number, stage_code, status, provider_request_id,
                   error_code, started_at, completed_at, created_at, updated_at
            FROM ai_task_stages
            WHERE task_id = #{taskId}
            ORDER BY stage_number, id
            """)
    List<AiTaskStageRecord> findStages(@Param("taskId") long taskId);

    @Update("""
            UPDATE ai_tasks
            SET status = 'POINTS_RESERVED', reserved_points = #{points},
                confirmation_idempotency_key_hash = #{keyHash},
                confirmation_request_fingerprint = #{fingerprint}, version = version + 1
            WHERE id = #{id} AND status = 'CREATED' AND version = #{version}
            """)
    int confirm(
            @Param("id") long id, @Param("version") long version,
            @Param("points") long points, @Param("keyHash") String keyHash,
            @Param("fingerprint") String fingerprint);

    @Update("""
            UPDATE ai_tasks
            SET reserved_points = reserved_points + #{points}
            WHERE id = #{id} AND status = 'RUNNING'
              AND reserved_points = #{expectedReservedPoints}
            """)
    int increaseReservation(
            @Param("id") long id,
            @Param("expectedReservedPoints") long expectedReservedPoints,
            @Param("points") long points);

    @Update("""
            UPDATE ai_tasks
            SET status = 'CANCELLED', error_code = 'USER_CANCELLED',
                error_message = #{reason}, completed_at = #{completedAt}, version = version + 1
            WHERE id = #{id} AND status = #{expectedStatus} AND version = #{version}
            """)
    int cancel(
            @Param("id") long id, @Param("version") long version,
            @Param("expectedStatus") AiTaskStatus expectedStatus,
            @Param("reason") String reason,
            @Param("completedAt") OffsetDateTime completedAt);

    @Update("""
            UPDATE ai_task_stages
            SET status = 'SKIPPED', error_code = 'USER_CANCELLED',
                completed_at = #{completedAt}
            WHERE task_id = #{taskId} AND status = 'RUNNING'
            """)
    int cancelRunningStages(
            @Param("taskId") long taskId,
            @Param("completedAt") OffsetDateTime completedAt);

    @Update("""
            UPDATE ai_tasks
            SET status = 'RUNNING', started_at = #{startedAt}, version = version + 1
            WHERE id = #{id} AND status = 'POINTS_RESERVED' AND version = #{version}
            """)
    int markRunning(
            @Param("id") long id,
            @Param("version") long version,
            @Param("startedAt") OffsetDateTime startedAt);

    @Update("""
            UPDATE ai_tasks
            SET status = 'WAITING_LOCAL', version = version + 1
            WHERE id = #{id} AND status = 'RUNNING' AND version = #{version}
            """)
    int markWaitingLocal(@Param("id") long id, @Param("version") long version);

    @Update("""
            UPDATE ai_tasks
            SET status = 'RUNNING', version = version + 1
            WHERE id = #{id} AND status = 'WAITING_LOCAL' AND version = #{version}
            """)
    int resumeLocal(@Param("id") long id, @Param("version") long version);

    @Update("""
            UPDATE ai_tasks
            SET status = #{status}, provider_task_id = #{providerTaskId},
                error_code = #{errorCode}, error_message = #{errorMessage},
                completed_at = #{completedAt}, version = version + 1
            WHERE id = #{id} AND status = 'RUNNING' AND version = #{version}
              AND #{status} IN ('SUCCEEDED', 'FAILED')
            """)
    int completeExecution(
            @Param("id") long id,
            @Param("version") long version,
            @Param("status") AiTaskStatus status,
            @Param("providerTaskId") String providerTaskId,
            @Param("errorCode") String errorCode,
            @Param("errorMessage") String errorMessage,
            @Param("completedAt") OffsetDateTime completedAt);

    @Insert("""
            INSERT INTO ai_task_stages (
                public_id, task_id, stage_number, stage_code, status, started_at
            ) VALUES (
                #{publicId}, #{taskId}, #{stageNumber}, #{stageCode}, #{status}, #{startedAt}
            )
            """)
    int insertStage(ClientTaskStageCreation creation);

    @Select("""
            SELECT id FROM ai_task_stages
            WHERE public_id = #{publicId}
            """)
    Long findStageId(@Param("publicId") String publicId);

    @Update("""
            UPDATE ai_task_stages
            SET status = #{status}, provider_request_id = #{providerRequestId},
                error_code = #{errorCode}, completed_at = #{completedAt}
            WHERE id = #{id} AND status = 'RUNNING'
            """)
    int completeStage(
            @Param("id") long id,
            @Param("status") String status,
            @Param("providerRequestId") String providerRequestId,
            @Param("errorCode") String errorCode,
            @Param("completedAt") OffsetDateTime completedAt);
}
