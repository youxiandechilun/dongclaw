package com.dongclaw.backend.module.local.mapper;

import com.dongclaw.backend.module.local.model.ClientLocalActions;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.OffsetDateTime;
import java.util.List;

@Mapper
public interface ClientLocalActionMapper {

    @Insert("""
            INSERT INTO ai_local_action_batches (
                public_id, task_id, local_stage_id, assistant_draft,
                first_input_units, first_output_units
            ) VALUES (
                #{publicId}, #{taskId}, #{localStageId}, #{assistantDraft},
                #{inputUnits}, #{outputUnits}
            )
            """)
    int insertBatch(
            @Param("publicId") String publicId, @Param("taskId") long taskId,
            @Param("localStageId") long localStageId,
            @Param("assistantDraft") String assistantDraft,
            @Param("inputUnits") Long inputUnits, @Param("outputUnits") Long outputUnits);

    @Select("SELECT id FROM ai_local_action_batches WHERE public_id = #{publicId}")
    Long findBatchId(@Param("publicId") String publicId);

    @Insert("""
            INSERT INTO ai_local_actions (
                public_id, batch_id, sequence_number, action_type, relative_path,
                search_pattern, content, arguments_json
            ) VALUES (
                #{publicId}, #{batchId}, #{sequenceNumber}, #{actionType}, #{relativePath},
                #{searchPattern}, #{content}, #{argumentsJson}
            )
            """)
    int insertAction(
            @Param("publicId") String publicId, @Param("batchId") long batchId,
            @Param("sequenceNumber") int sequenceNumber,
            @Param("actionType") ClientLocalActions.Type actionType,
            @Param("relativePath") String relativePath,
            @Param("searchPattern") String searchPattern,
            @Param("content") String content, @Param("argumentsJson") String argumentsJson);

    @Select("""
            SELECT batch.id, batch.public_id, batch.task_id, batch.local_stage_id,
                   task.public_id AS task_public_id, task.user_id,
                   session.public_id AS session_public_id,
                   batch.assistant_draft, batch.status,
                   batch.first_input_units, batch.first_output_units,
                   batch.created_at, batch.completed_at
            FROM ai_local_action_batches batch
            INNER JOIN ai_tasks task ON task.id = batch.task_id
            INNER JOIN chat_sessions session ON session.id = task.session_id
            WHERE task.user_id = #{userId} AND task.public_id = #{taskPublicId}
            ORDER BY batch.id DESC
            LIMIT 1
            """)
    ClientLocalActions.BatchRecord findBatch(
            @Param("userId") long userId, @Param("taskPublicId") String taskPublicId);

    @Select("""
            SELECT id, public_id, batch_id, sequence_number, action_type,
                   relative_path, search_pattern, content, arguments_json,
                   status, exit_code, stdout, stderr, error_message
            FROM ai_local_actions
            WHERE batch_id = #{batchId}
            ORDER BY sequence_number
            """)
    List<ClientLocalActions.ActionRecord> findActions(@Param("batchId") long batchId);

    @Update("""
            UPDATE ai_local_actions
            SET status = #{status}, exit_code = #{exitCode}, stdout = #{stdout},
                stderr = #{stderr}, error_message = #{errorMessage}, completed_at = #{completedAt}
            WHERE id = #{id} AND batch_id = #{batchId} AND status = 'PENDING'
            """)
    int completeAction(
            @Param("id") long id, @Param("batchId") long batchId,
            @Param("status") String status, @Param("exitCode") Integer exitCode,
            @Param("stdout") String stdout, @Param("stderr") String stderr,
            @Param("errorMessage") String errorMessage,
            @Param("completedAt") OffsetDateTime completedAt);

    @Update("""
            UPDATE ai_local_action_batches
            SET status = #{status}, completed_at = #{completedAt}
            WHERE id = #{id} AND status = #{expectedStatus}
            """)
    int updateBatchStatus(
            @Param("id") long id, @Param("expectedStatus") String expectedStatus,
            @Param("status") String status, @Param("completedAt") OffsetDateTime completedAt);
}
