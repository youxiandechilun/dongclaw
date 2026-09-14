package com.dongclaw.backend.module.skill.mapper.provider;

public final class SkillInstallationSqlProvider {

    public static final String BATCH_FIELDS = """
            SELECT b.id, b.public_id, b.user_id, b.skill_id,
                   s.public_id AS skill_public_id, s.name AS skill_name,
                   b.skill_version_id, v.semantic_version, v.package_sha256,
                   v.package_size_bytes, b.status, b.idempotency_key_hash,
                   b.request_fingerprint, b.failure_reason,
                   CASE WHEN COUNT(i.id) = 1 THEN MAX(COALESCE(a.name, ov.name))
                        ELSE CONCAT(COUNT(i.id), ' 只 dong虾') END
                       AS target_assistant_name,
                   COUNT(i.id) AS target_count, b.version, b.completed_at,
                   b.created_at, b.updated_at
            FROM skill_installation_batches b
            INNER JOIN skills s ON s.id = b.skill_id
            INNER JOIN skill_versions v ON v.id = b.skill_version_id
            LEFT JOIN skill_installation_batch_items item ON item.batch_id = b.id
            LEFT JOIN skill_installations i ON i.id = item.installation_id
            LEFT JOIN custom_assistants a ON a.id = i.custom_assistant_id
            LEFT JOIN official_assistants oa ON oa.id = i.official_assistant_id
            LEFT JOIN official_assistant_versions ov
                ON ov.assistant_id = oa.id AND ov.status = 'ACTIVE'
            """;

    public static final String INSTALLATION_FIELDS = """
            SELECT i.id, i.public_id, i.batch_id, i.user_id,
                   i.assistant_type, i.official_assistant_id, i.custom_assistant_id,
                   i.assistant_target_key,
                   COALESCE(a.public_id, oa.public_id) AS assistant_public_id,
                   COALESCE(a.name, ov.name) AS assistant_name,
                   CASE WHEN i.assistant_type = 'OFFICIAL' THEN ov.avatar_url
                        ELSE CONCAT('/api/public/v1/avatar-resources/', avatar.public_id,
                            '/content?v=', avatar.resource_version) END AS assistant_avatar_url,
                   i.skill_id, s.public_id AS skill_public_id, s.name AS skill_name,
                   s.icon_url AS skill_icon_url, i.skill_version_id,
                   i.pending_skill_version_id, i.resume_status,
                   v.semantic_version, latest.semantic_version AS latest_version,
                   v.package_sha256, v.package_size_bytes, i.status, i.enabled,
                   i.installed_package_sha256, i.idempotency_key_hash,
                   i.request_fingerprint, i.failure_reason, i.version,
                   i.completed_at, i.created_at, i.updated_at
            FROM skill_installations i
            LEFT JOIN custom_assistants a ON a.id = i.custom_assistant_id
            LEFT JOIN avatar_resources avatar ON avatar.id = a.avatar_resource_id
            LEFT JOIN official_assistants oa ON oa.id = i.official_assistant_id
            LEFT JOIN official_assistant_versions ov
                ON ov.assistant_id = oa.id AND ov.status = 'ACTIVE'
            INNER JOIN skills s ON s.id = i.skill_id
            INNER JOIN skill_versions v ON v.id = i.skill_version_id
            LEFT JOIN skill_versions latest ON latest.id = s.current_version_id
            """;

    private static final String CUSTOM_TARGET = """
            SELECT a.id, 'CUSTOM' AS assistant_type,
                   CONCAT('CUSTOM:', a.id) AS assistant_target_key,
                   a.public_id, a.name, role.role_positioning AS role_summary,
                   CONCAT('/api/public/v1/avatar-resources/', avatar.public_id,
                       '/content?v=', avatar.resource_version) AS avatar_url,
                   (SELECT COUNT(*) FROM skill_installations installation
                    WHERE installation.user_id = #{userId}
                      AND installation.assistant_target_key = CONCAT('CUSTOM:', a.id)
                      AND installation.status IN ('ACTIVE', 'DISABLED'))
                       AS installed_skill_count,
                   a.created_at, a.updated_at
            FROM custom_assistants a
            INNER JOIN custom_assistant_role_versions role
                ON role.assistant_id = a.id AND role.status = 'ACTIVE'
            INNER JOIN avatar_resources avatar ON avatar.id = a.avatar_resource_id
            """;

    public String listTargets() {
        return CUSTOM_TARGET + " WHERE a.user_id = #{userId} AND a.status = 'ACTIVE'"
                + " ORDER BY updated_at DESC, id DESC";
    }

    public String findTarget() {
        return CUSTOM_TARGET + " WHERE a.user_id = #{userId} AND a.public_id = #{publicId}"
                + " AND a.status = 'ACTIVE'";
    }
}
