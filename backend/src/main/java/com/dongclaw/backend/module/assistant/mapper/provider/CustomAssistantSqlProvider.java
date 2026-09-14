package com.dongclaw.backend.module.assistant.mapper.provider;

public final class CustomAssistantSqlProvider {

    public static final String SELECT_FIELDS = """
            SELECT assistant.id, assistant.public_id, assistant.user_id,
                   assistant.wizard_session_id, assistant.name,
                   assistant.normalized_name, assistant.avatar_resource_id,
                   avatar.public_id AS avatar_resource_public_id,
                   avatar.resource_version AS avatar_resource_version,
                   assistant.runtime_scene_code,
                   assistant.runtime_billing_rule_key,
                   role.role_positioning, assistant.status,
                   assistant.installed_skill_count, assistant.version,
                   assistant.created_at, assistant.updated_at
            FROM custom_assistants assistant
            INNER JOIN avatar_resources avatar
                ON avatar.id = assistant.avatar_resource_id
            INNER JOIN custom_assistant_role_versions role
                ON role.assistant_id = assistant.id AND role.status = 'ACTIVE'
            """;

    public String listByUser() {
        return SELECT_FIELDS
                + " WHERE assistant.user_id = #{userId} AND assistant.status = 'ACTIVE'"
                + " ORDER BY assistant.updated_at DESC, assistant.id DESC";
    }

    public String findOwned() {
        return SELECT_FIELDS
                + " WHERE assistant.user_id = #{userId}"
                + " AND assistant.public_id = #{publicId}"
                + " AND assistant.status = 'ACTIVE'";
    }

    public String findOwnedForUpdate() {
        return findOwned() + " FOR UPDATE";
    }
}
