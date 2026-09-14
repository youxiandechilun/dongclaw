package com.dongclaw.backend.module.conversation.mapper;

import com.dongclaw.backend.module.conversation.model.context.ChatContextMessageRecord;
import com.dongclaw.backend.module.conversation.model.context.ChatSessionContextRecord;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.OffsetDateTime;
import java.util.List;

@Mapper
public interface ChatContextMapper {

    @Select("""
            SELECT context.session_id, context.summary, context.through_message_id,
                   context.estimated_units, context.compacted_at, context.version
            FROM chat_session_contexts context
            INNER JOIN chat_sessions session ON session.id = context.session_id
            WHERE session.user_id = #{userId}
              AND session.public_id = #{sessionPublicId}
              AND session.deleted_at IS NULL
            """)
    ChatSessionContextRecord find(
            @Param("userId") long userId,
            @Param("sessionPublicId") String sessionPublicId);

    @Select("""
            SELECT message.id, message.public_id, message.role, message.content
            FROM chat_messages message
            INNER JOIN chat_sessions session ON session.id = message.session_id
            WHERE session.user_id = #{userId}
              AND session.public_id = #{sessionPublicId}
              AND session.deleted_at IS NULL
              AND message.content IS NOT NULL
              AND (#{afterMessageId} IS NULL OR message.id > #{afterMessageId})
            ORDER BY message.id
            """)
    List<ChatContextMessageRecord> messagesAfter(
            @Param("userId") long userId,
            @Param("sessionPublicId") String sessionPublicId,
            @Param("afterMessageId") Long afterMessageId);

    @Insert("""
            INSERT INTO chat_session_contexts (
                session_id, summary, through_message_id, estimated_units, compacted_at
            ) VALUES (
                #{sessionId}, #{summary}, #{throughMessageId}, #{estimatedUnits}, #{compactedAt}
            )
            """)
    int insert(
            @Param("sessionId") long sessionId,
            @Param("summary") String summary,
            @Param("throughMessageId") long throughMessageId,
            @Param("estimatedUnits") long estimatedUnits,
            @Param("compactedAt") OffsetDateTime compactedAt);

    @Update("""
            UPDATE chat_session_contexts
            SET summary = #{summary}, through_message_id = #{throughMessageId},
                estimated_units = #{estimatedUnits}, compacted_at = #{compactedAt},
                version = version + 1
            WHERE session_id = #{sessionId} AND version = #{version}
            """)
    int update(
            @Param("sessionId") long sessionId,
            @Param("summary") String summary,
            @Param("throughMessageId") long throughMessageId,
            @Param("estimatedUnits") long estimatedUnits,
            @Param("compactedAt") OffsetDateTime compactedAt,
            @Param("version") long version);
}
