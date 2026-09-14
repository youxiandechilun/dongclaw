package com.dongclaw.backend.module.conversation.mapper;

import com.dongclaw.backend.module.conversation.mapper.provider.ChatSessionSqlProvider;
import com.dongclaw.backend.module.conversation.model.session.ChatSessionCreation;
import com.dongclaw.backend.module.conversation.model.session.ChatSessionListCriteria;
import com.dongclaw.backend.module.conversation.model.session.ChatSessionRecord;
import com.dongclaw.backend.module.conversation.model.session.ChatSessionSearchCriteria;
import com.dongclaw.backend.module.conversation.model.session.AssistantSearchRecord;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.SelectProvider;
import org.apache.ibatis.annotations.Update;

import java.time.OffsetDateTime;
import java.util.List;

@Mapper
public interface ChatSessionMapper {

    @Insert("""
            INSERT INTO chat_sessions (
                public_id, user_id, assistant_type, official_assistant_id,
                custom_assistant_id, title, pinned, last_active_at
            ) VALUES (
                #{publicId}, #{userId}, #{assistantType}, #{officialAssistantId},
                #{customAssistantId}, #{title}, FALSE, #{lastActiveAt}
            )
            """)
    int insert(ChatSessionCreation creation);

    @SelectProvider(type = ChatSessionSqlProvider.class, method = "findByUserAndPublicId")
    ChatSessionRecord findByUserAndPublicId(
            @Param("userId") long userId,
            @Param("sessionPublicId") String sessionPublicId);

    @SelectProvider(type = ChatSessionSqlProvider.class, method = "findByUserAndPublicIdForUpdate")
    ChatSessionRecord findByUserAndPublicIdForUpdate(
            @Param("userId") long userId,
            @Param("sessionPublicId") String sessionPublicId);

    @SelectProvider(type = ChatSessionSqlProvider.class, method = "list")
    List<ChatSessionRecord> list(ChatSessionListCriteria criteria);

    @SelectProvider(type = ChatSessionSqlProvider.class, method = "searchAssistants")
    List<AssistantSearchRecord> searchAssistants(ChatSessionSearchCriteria criteria);

    @SelectProvider(type = ChatSessionSqlProvider.class, method = "searchSessions")
    List<ChatSessionRecord> searchSessions(ChatSessionSearchCriteria criteria);

    @Update("""
            UPDATE chat_sessions
            SET title = #{title}, version = version + 1
            WHERE user_id = #{userId} AND public_id = #{sessionPublicId}
              AND deleted_at IS NULL
            """)
    int rename(
            @Param("userId") long userId,
            @Param("sessionPublicId") String sessionPublicId,
            @Param("title") String title);

    @Update("""
            UPDATE chat_sessions session
            SET session.title = #{newTitle}, session.version = session.version + 1
            WHERE session.id = #{id} AND session.user_id = #{userId}
              AND session.title = #{expectedTitle} AND session.deleted_at IS NULL
              AND NOT EXISTS (
                  SELECT 1
                  FROM chat_messages message
                  WHERE message.session_id = session.id
                    AND message.role = 'USER'
                    AND message.public_id != #{firstMessagePublicId}
              )
            """)
    int renameFirstMessageTitle(
            @Param("id") long id,
            @Param("userId") long userId,
            @Param("expectedTitle") String expectedTitle,
            @Param("firstMessagePublicId") String firstMessagePublicId,
            @Param("newTitle") String newTitle);

    @Update("""
            UPDATE chat_sessions
            SET pinned = #{pinned}, version = version + 1
            WHERE user_id = #{userId} AND public_id = #{sessionPublicId}
              AND deleted_at IS NULL
            """)
    int updatePinned(
            @Param("userId") long userId,
            @Param("sessionPublicId") String sessionPublicId,
            @Param("pinned") boolean pinned);

    @Update("""
            UPDATE chat_sessions
            SET deleted_at = #{deletedAt}, pinned = FALSE, version = version + 1
            WHERE user_id = #{userId} AND public_id = #{sessionPublicId}
              AND deleted_at IS NULL
            """)
    int softDelete(
            @Param("userId") long userId,
            @Param("sessionPublicId") String sessionPublicId,
            @Param("deletedAt") OffsetDateTime deletedAt);

    @Update("""
            UPDATE chat_sessions
            SET last_active_at = #{lastActiveAt}, version = version + 1
            WHERE id = #{id} AND user_id = #{userId} AND deleted_at IS NULL
            """)
    int touch(
            @Param("id") long id,
            @Param("userId") long userId,
            @Param("lastActiveAt") OffsetDateTime lastActiveAt);
}
