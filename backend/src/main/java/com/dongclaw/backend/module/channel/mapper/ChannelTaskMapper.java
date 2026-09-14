package com.dongclaw.backend.module.channel.mapper;

import com.dongclaw.backend.module.channel.model.ChannelEnums;
import com.dongclaw.backend.module.channel.model.command.ChannelCommands;
import com.dongclaw.backend.module.channel.model.record.ChannelRecords;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.OffsetDateTime;
import java.util.List;

@Mapper
public interface ChannelTaskMapper {

    String FIELDS = """
            SELECT task.id, task.public_id, task.channel_id,
                   channel.public_id AS channel_public_id, channel.platform_key,
                   channel_version.name AS channel_name,
                   task.binding_id, binding.public_id AS binding_public_id,
                   task.user_id, user.public_id AS user_public_id,
                   task.presence_session_id, presence.public_id AS presence_public_id,
                   task.platform_event_id_hash, task.source_type, task.content_sha256,
                   task.assistant_public_id, ai_task.public_id AS ai_task_public_id,
                   task.status, task.estimated_points, task.settled_points,
                   task.duration_ms, task.error_code, task.client_confirmed_at,
                   task.started_at, task.completed_at, task.version,
                   task.created_at, task.updated_at
            FROM chat_channel_tasks task
            INNER JOIN chat_channels channel ON channel.id = task.channel_id
            INNER JOIN chat_bindings binding ON binding.id = task.binding_id
            INNER JOIN users user ON user.id = task.user_id
            INNER JOIN client_presence_sessions presence ON presence.id = task.presence_session_id
            LEFT JOIN ai_tasks ai_task ON ai_task.id = task.ai_task_id
            INNER JOIN chat_channel_versions channel_version
                ON channel_version.channel_id = channel.id
               AND channel_version.configuration_version = (
                   SELECT MAX(candidate.configuration_version)
                   FROM chat_channel_versions candidate
                   WHERE candidate.channel_id = channel.id
               )
            """;

    @Select("""
            SELECT id, public_id, user_id FROM chat_bindings
            WHERE channel_id = #{channelId} AND platform_identity_hash = #{identityHash}
              AND status = 'ACTIVE' AND risk_status = 'NORMAL'
            """)
    ChannelRecords.DispatchBinding findBinding(
            @Param("channelId") long channelId, @Param("identityHash") String identityHash);

    @Select("""
            SELECT id, public_id FROM client_presence_sessions
            WHERE user_id = #{userId} AND status = 'ONLINE'
              AND self_check_passed = TRUE AND expires_at > #{now}
            LIMIT 1
            """)
    ChannelRecords.DispatchPresence findOnlinePresence(
            @Param("userId") long userId, @Param("now") OffsetDateTime now);

    @Insert("""
            INSERT IGNORE INTO chat_channel_tasks (
                public_id, channel_id, binding_id, user_id, presence_session_id,
                platform_event_id_hash, source_type, content_sha256, assistant_public_id
            ) VALUES (
                #{publicId}, #{channelId}, #{bindingId}, #{userId}, #{presenceSessionId},
                #{platformEventIdHash}, #{sourceType}, #{contentSha256}, #{assistantPublicId}
            )
            """)
    int insert(ChannelCommands.CreateTask creation);

    @Select(FIELDS + " WHERE task.channel_id = #{channelId} AND task.platform_event_id_hash = #{eventHash}")
    ChannelRecords.Task findByEvent(
            @Param("channelId") long channelId, @Param("eventHash") String eventHash);

    @Select(FIELDS + " WHERE task.public_id = #{publicId}")
    ChannelRecords.Task find(@Param("publicId") String publicId);

    @Select(FIELDS + " WHERE task.user_id = #{userId} AND task.public_id = #{publicId} FOR UPDATE")
    ChannelRecords.Task findOwnedForUpdate(
            @Param("userId") long userId, @Param("publicId") String publicId);

    @Select("SELECT id FROM ai_tasks WHERE public_id = #{publicId} AND user_id = #{userId}")
    Long findOwnedAiTaskId(
            @Param("userId") long userId, @Param("publicId") String publicId);

    @Update("""
            UPDATE chat_channel_tasks
            SET status = #{status}, ai_task_id = #{aiTaskId},
                estimated_points = #{estimatedPoints}, settled_points = #{settledPoints},
                duration_ms = #{durationMs}, error_code = #{errorCode},
                client_confirmed_at = CASE WHEN #{status} = 'ACCEPTED' THEN #{now}
                                           ELSE client_confirmed_at END,
                started_at = CASE WHEN #{status} = 'RUNNING' THEN #{now} ELSE started_at END,
                completed_at = CASE WHEN #{status} IN ('SUCCEEDED', 'FAILED', 'CANCELLED')
                                    THEN #{now} ELSE completed_at END,
                version = version + 1
            WHERE id = #{id} AND status = #{expectedStatus} AND version = #{version}
            """)
    int transition(
            @Param("id") long id, @Param("version") long version,
            @Param("expectedStatus") ChannelEnums.TaskStatus expectedStatus,
            @Param("status") ChannelEnums.TaskStatus status,
            @Param("aiTaskId") Long aiTaskId,
            @Param("estimatedPoints") Long estimatedPoints,
            @Param("settledPoints") Long settledPoints,
            @Param("durationMs") Long durationMs,
            @Param("errorCode") String errorCode,
            @Param("now") OffsetDateTime now);

    @Select(FIELDS + " ORDER BY task.created_at DESC, task.id DESC LIMIT #{limit} OFFSET #{offset}")
    List<ChannelRecords.Task> page(
            @Param("limit") int limit, @Param("offset") int offset);

    @Select("SELECT COUNT(*) FROM chat_channel_tasks")
    long count();
}
