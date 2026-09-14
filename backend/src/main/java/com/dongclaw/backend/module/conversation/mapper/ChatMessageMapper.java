package com.dongclaw.backend.module.conversation.mapper;

import com.dongclaw.backend.module.conversation.mapper.provider.ChatMessageSqlProvider;
import com.dongclaw.backend.module.conversation.model.message.ChatMessageCreation;
import com.dongclaw.backend.module.conversation.model.message.ChatMessagePageCriteria;
import com.dongclaw.backend.module.conversation.model.message.ChatMessageRecord;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.SelectProvider;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface ChatMessageMapper {

    @Insert("""
            INSERT IGNORE INTO chat_messages (
                public_id, session_id, role, origin, origin_channel_label,
                content, content_sha256, content_expires_at,
                task_id, idempotency_key_hash, request_fingerprint
            ) VALUES (
                #{publicId}, #{sessionId}, #{role}, #{origin}, #{originChannelLabel},
                #{content}, #{contentSha256}, #{contentExpiresAt},
                #{taskId}, #{idempotencyKeyHash}, #{requestFingerprint}
            )
            """)
    int insert(ChatMessageCreation creation);

    @SelectProvider(type = ChatMessageSqlProvider.class, method = "findByUserSessionAndPublicId")
    ChatMessageRecord findByUserSessionAndPublicId(
            @Param("userId") long userId,
            @Param("sessionPublicId") String sessionPublicId,
            @Param("messagePublicId") String messagePublicId);

    @SelectProvider(type = ChatMessageSqlProvider.class, method = "findBySessionAndIdempotencyHash")
    ChatMessageRecord findBySessionAndIdempotencyHash(
            @Param("userId") long userId,
            @Param("sessionPublicId") String sessionPublicId,
            @Param("hash") String hash);

    @SelectProvider(type = ChatMessageSqlProvider.class, method = "page")
    List<ChatMessageRecord> page(ChatMessagePageCriteria criteria);

    @Update("""
            UPDATE chat_messages
            SET task_id = #{taskId}
            WHERE id = #{messageId} AND task_id IS NULL
            """)
    int attachTask(
            @Param("messageId") long messageId,
            @Param("taskId") long taskId);

    @Update("""
            UPDATE chat_messages message
            INNER JOIN chat_sessions session ON session.id = message.session_id
            LEFT JOIN ai_tasks task ON task.id = message.task_id
            SET message.content = NULL,
                message.content_acknowledged_at = #{now},
                message.content_cleared_at = #{now}
            WHERE session.user_id = #{userId}
              AND session.public_id = #{sessionPublicId}
              AND session.deleted_at IS NULL
              AND message.public_id = #{messagePublicId}
              AND message.content_sha256 = #{contentSha256}
              AND message.content IS NOT NULL
              AND (message.task_id IS NULL OR task.status IN ('SETTLED', 'CANCELLED'))
            """)
    int acknowledgeContent(
            @Param("userId") long userId,
            @Param("sessionPublicId") String sessionPublicId,
            @Param("messagePublicId") String messagePublicId,
            @Param("contentSha256") String contentSha256,
            @Param("now") java.time.OffsetDateTime now);

    @Update("""
            UPDATE chat_messages message
            LEFT JOIN ai_tasks task ON task.id = message.task_id
            SET message.content = NULL,
                message.content_cleared_at = #{now}
            WHERE message.content IS NOT NULL
              AND message.content_expires_at <= #{now}
              AND (message.task_id IS NULL OR task.status IN ('SETTLED', 'CANCELLED'))
            """)
    int clearExpiredContent(@Param("now") java.time.OffsetDateTime now);
}
