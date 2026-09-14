package com.dongclaw.backend.module.conversation.mapper.provider;

import com.dongclaw.backend.module.conversation.model.session.ChatSessionListCriteria;
import com.dongclaw.backend.module.conversation.model.session.ChatSessionSearchCriteria;

public final class ChatSessionSqlProvider {

    private static final String SELECT_FIELDS = """
            SELECT session.id, session.public_id, session.user_id,
                   session.assistant_type, session.official_assistant_id,
                   session.custom_assistant_id,
                   CASE session.assistant_type
                       WHEN 'OFFICIAL' THEN official.public_id
                       ELSE custom.public_id
                   END AS assistant_public_id,
                   CASE session.assistant_type
                       WHEN 'OFFICIAL' THEN official_version.name
                       ELSE custom.name
                   END AS assistant_name,
                   CASE session.assistant_type
                       WHEN 'OFFICIAL' THEN official_version.avatar_url
                       ELSE CONCAT('/api/public/v1/avatar-resources/',
                                   custom_avatar.public_id, '/content?v=',
                                   custom_avatar.resource_version)
                   END AS assistant_avatar_url,
                   CASE session.assistant_type
                       WHEN 'OFFICIAL' THEN official_version.greeting
                       ELSE custom_role.greeting
                   END AS assistant_greeting,
                   session.title, session.pinned, session.last_active_at,
                   (SELECT COUNT(*) FROM ai_tasks task
                    WHERE task.session_id = session.id
                      AND task.status IN (
                          'CREATED', 'POINTS_RESERVED', 'RUNNING',
                          'WAITING_LOCAL', 'WAITING_DOWNLOAD'
                      )) AS unfinished_task_count,
                   session.version, session.created_at, session.updated_at
            FROM chat_sessions session
            LEFT JOIN official_assistants official
                ON official.id = session.official_assistant_id
            LEFT JOIN official_assistant_versions official_version
                ON official_version.id = (
                    SELECT candidate.id
                    FROM official_assistant_versions candidate
                    WHERE candidate.assistant_id = session.official_assistant_id
                      AND candidate.status IN ('ACTIVE', 'DISABLED')
                    ORDER BY CASE candidate.status WHEN 'ACTIVE' THEN 0 ELSE 1 END,
                             candidate.configuration_version DESC
                    LIMIT 1
                )
            LEFT JOIN custom_assistants custom
                ON custom.id = session.custom_assistant_id
            LEFT JOIN custom_assistant_role_versions custom_role
                ON custom_role.id = (
                    SELECT candidate.id
                    FROM custom_assistant_role_versions candidate
                    WHERE candidate.assistant_id = session.custom_assistant_id
                    ORDER BY CASE candidate.status WHEN 'ACTIVE' THEN 0 ELSE 1 END,
                             candidate.configuration_version DESC
                    LIMIT 1
                )
            LEFT JOIN avatar_resources custom_avatar
                ON custom_avatar.id = custom.avatar_resource_id
            """;

    public String findByUserAndPublicId() {
        return SELECT_FIELDS
                + " WHERE session.user_id = #{userId}"
                + " AND session.public_id = #{sessionPublicId}"
                + " AND session.deleted_at IS NULL";
    }

    public String findByUserAndPublicIdForUpdate() {
        return findByUserAndPublicId() + " FOR UPDATE";
    }

    public String list(ChatSessionListCriteria criteria) {
        final StringBuilder sql = new StringBuilder(SELECT_FIELDS)
                .append(" WHERE session.user_id = #{userId}")
                .append(" AND session.deleted_at IS NULL");
        if (criteria.assistantPublicId() != null) {
            sql.append(" AND CASE session.assistant_type")
                    .append(" WHEN 'OFFICIAL' THEN official.public_id")
                    .append(" ELSE custom.public_id END = #{assistantPublicId}");
        }
        if (criteria.recent()) {
            sql.append(" ORDER BY session.last_active_at DESC, session.id DESC");
        } else if (criteria.assistantPublicId() != null) {
            sql.append(" ORDER BY session.pinned DESC,")
                    .append(" session.last_active_at DESC, session.id DESC");
        } else {
            sql.append(" ORDER BY session.assistant_type DESC,")
                    .append(" COALESCE(official_version.sort_order, 100000),")
                    .append(" assistant_name, session.pinned DESC,")
                    .append(" session.last_active_at DESC, session.id DESC");
        }
        return sql.append(" LIMIT #{limit}").toString();
    }

    public String searchAssistants(ChatSessionSearchCriteria criteria) {
        return """
                SELECT matched.assistant_id, matched.assistant_kind,
                       matched.name, matched.role_summary, matched.avatar_url
                FROM (
                    SELECT official.public_id AS assistant_id,
                           'OFFICIAL' AS assistant_kind,
                           version.name, version.role_summary,
                           version.avatar_url
                    FROM official_assistants official
                    INNER JOIN official_assistant_versions version
                        ON version.assistant_id = official.id
                       AND version.status = 'ACTIVE'
                    WHERE version.name LIKE #{keywordPattern} ESCAPE '!'
                       OR version.role_summary LIKE #{keywordPattern} ESCAPE '!'
                    UNION ALL
                    SELECT custom.public_id AS assistant_id,
                           'CUSTOM' AS assistant_kind,
                           custom.name, role_version.role_positioning AS role_summary,
                           CONCAT('/api/public/v1/avatar-resources/',
                                  avatar.public_id, '/content?v=', avatar.resource_version)
                               AS avatar_url
                    FROM custom_assistants custom
                    INNER JOIN custom_assistant_role_versions role_version
                        ON role_version.id = (
                            SELECT candidate.id
                            FROM custom_assistant_role_versions candidate
                            WHERE candidate.assistant_id = custom.id
                            ORDER BY CASE candidate.status WHEN 'ACTIVE' THEN 0 ELSE 1 END,
                                     candidate.configuration_version DESC
                            LIMIT 1
                        )
                    LEFT JOIN avatar_resources avatar
                        ON avatar.id = custom.avatar_resource_id
                    WHERE custom.user_id = #{userId}
                      AND custom.deleted_at IS NULL
                      AND (custom.name LIKE #{keywordPattern} ESCAPE '!'
                           OR role_version.role_positioning LIKE #{keywordPattern} ESCAPE '!')
                ) matched
                ORDER BY matched.name, matched.assistant_id
                LIMIT #{assistantLimit}
                """;
    }

    public String searchSessions(ChatSessionSearchCriteria criteria) {
        return SELECT_FIELDS
                + " WHERE session.user_id = #{userId}"
                + " AND session.deleted_at IS NULL"
                + " AND (session.title LIKE #{keywordPattern} ESCAPE '!'"
                + " OR CASE session.assistant_type"
                + " WHEN 'OFFICIAL' THEN official_version.name"
                + " ELSE custom.name END LIKE #{keywordPattern} ESCAPE '!')"
                + " ORDER BY session.pinned DESC, session.last_active_at DESC, session.id DESC"
                + " LIMIT #{sessionLimit}";
    }
}
