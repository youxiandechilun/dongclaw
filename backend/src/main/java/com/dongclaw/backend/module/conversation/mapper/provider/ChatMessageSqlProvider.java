package com.dongclaw.backend.module.conversation.mapper.provider;

import com.dongclaw.backend.module.conversation.model.message.ChatMessagePageCriteria;

public final class ChatMessageSqlProvider {

    private static final String SELECT_FIELDS = """
            SELECT message.id, message.public_id, message.session_id,
                   session.public_id AS session_public_id, session.user_id,
                   message.role, message.origin, message.origin_channel_label,
                   message.content, message.content_sha256,
                   message.content_expires_at, message.content_acknowledged_at,
                   message.content_cleared_at,
                   message.task_id, task.public_id AS task_public_id,
                   message.idempotency_key_hash, message.request_fingerprint,
                   message.created_at, message.updated_at
            FROM chat_messages message
            INNER JOIN chat_sessions session ON session.id = message.session_id
            LEFT JOIN ai_tasks task ON task.id = message.task_id
            """;

    public String findByUserSessionAndPublicId() {
        return SELECT_FIELDS
                + " WHERE session.user_id = #{userId}"
                + " AND session.public_id = #{sessionPublicId}"
                + " AND session.deleted_at IS NULL"
                + " AND message.public_id = #{messagePublicId}";
    }

    public String findBySessionAndIdempotencyHash() {
        return SELECT_FIELDS
                + " WHERE session.user_id = #{userId}"
                + " AND session.public_id = #{sessionPublicId}"
                + " AND session.deleted_at IS NULL"
                + " AND message.idempotency_key_hash = #{hash}";
    }

    public String page(ChatMessagePageCriteria criteria) {
        final StringBuilder sql = new StringBuilder(SELECT_FIELDS)
                .append(" WHERE session.user_id = #{userId}")
                .append(" AND session.public_id = #{sessionPublicId}")
                .append(" AND session.deleted_at IS NULL");
        if (criteria.beforeMessagePublicId() != null) {
            sql.append(" AND message.id < (")
                    .append("SELECT cursor_message.id FROM chat_messages cursor_message ")
                    .append("WHERE cursor_message.public_id = #{beforeMessagePublicId})");
        }
        return sql.append(" ORDER BY message.id DESC LIMIT #{fetchLimit}").toString();
    }
}
