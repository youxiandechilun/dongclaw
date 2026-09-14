package com.dongclaw.backend.module.skill.mapper.provider;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.module.skill.model.query.ClientSkillQuery;

public final class SkillCatalogSqlProvider {

    private static final String EXCLUDE_OFFICIAL_ASSISTANT_NAMES = """
             AND NOT EXISTS (
                 SELECT 1 FROM official_assistant_versions assistant_version
                 WHERE assistant_version.name = s.name
             )
            """;

    private static final String METRICS_JOIN = """
            LEFT JOIN (
                SELECT skill_id,
                       COUNT(DISTINCT CASE WHEN status IN ('ACTIVE', 'DISABLED')
                                           THEN user_id END) AS installed_users,
                       SUM(CASE WHEN status IN ('ACTIVE', 'DISABLED', 'UNINSTALLED')
                                THEN 1 ELSE 0 END) AS installations,
                       COUNT(DISTINCT CASE WHEN status = 'ACTIVE' THEN user_id END)
                           AS active_users
                FROM skill_installations GROUP BY skill_id
            ) metrics ON metrics.skill_id = s.id
            """;

    private static final String FIELDS = """
            SELECT s.id, s.public_id, s.skill_key, s.category_id,
                   c.public_id AS category_public_id, c.label AS category_label,
                   s.name, s.summary, s.description, s.icon_url, s.publisher,
                   s.publisher_verified, s.permission_level, s.status,
                   s.current_version_id, cv.public_id AS current_version_public_id,
                   cv.semantic_version AS current_version,
                   cv.requires_points, cv.signature_verified, cv.package_size_bytes,
                   COALESCE(metrics.installed_users, 0) AS installed_users,
                   COALESCE(metrics.installations, 0) AS installations,
                   COALESCE(metrics.active_users, 0) AS active_users,
                   s.version, s.created_at, s.updated_at
            FROM skills s
            INNER JOIN skill_categories c ON c.id = s.category_id
            LEFT JOIN skill_versions cv ON cv.id = s.current_version_id
            """ + METRICS_JOIN;

    public String adminPage(PageQuery query) {
        return FIELDS + " ORDER BY s.updated_at DESC, s.id DESC"
                + " LIMIT #{pageSize} OFFSET #{offset}";
    }

    public String adminCount() {
        return "SELECT COUNT(*) FROM skills";
    }

    public String findByPublicId() {
        return FIELDS + " WHERE s.public_id = #{publicId}";
    }

    public String findByPublicIdForUpdate() {
        return FIELDS + " WHERE s.public_id = #{publicId} FOR UPDATE";
    }

    public String clientPage(ClientSkillQuery query) {
        return clientSelect(query, false)
                + " ORDER BY s.updated_at DESC, s.id DESC"
                + " LIMIT #{pageSize} OFFSET #{offset}";
    }

    public String clientCount(ClientSkillQuery query) {
        return clientSelect(query, true);
    }

    public String listCategories() {
        return """
                SELECT c.id, c.public_id, c.category_key, c.label, c.status,
                       c.sort_order, COUNT(s.id) AS skill_count, c.version
                FROM skill_categories c
                LEFT JOIN skills s ON s.category_id = c.id
                    AND s.status IN ('PUBLISHED', 'PAUSED')
                """ + EXCLUDE_OFFICIAL_ASSISTANT_NAMES + """
                WHERE (#{activeOnly} = FALSE OR c.status = 'ACTIVE')
                GROUP BY c.id
                ORDER BY c.sort_order, c.id
                """;
    }

    private String clientSelect(ClientSkillQuery query, boolean count) {
        final StringBuilder sql = new StringBuilder(count
                ? "SELECT COUNT(*) FROM skills s INNER JOIN skill_categories c"
                    + " ON c.id = s.category_id LEFT JOIN skill_versions cv"
                    + " ON cv.id = s.current_version_id"
                : FIELDS);
        sql.append(" WHERE s.status IN ('PUBLISHED', 'PAUSED')")
                .append(" AND cv.status = 'PUBLISHED' AND c.status = 'ACTIVE'")
                .append(EXCLUDE_OFFICIAL_ASSISTANT_NAMES);
        if (query.keyword() != null && !query.keyword().isBlank()) {
            sql.append(" AND (s.public_id = #{keyword} OR s.name LIKE CONCAT('%', #{keyword}, '%')")
                    .append(" OR s.summary LIKE CONCAT('%', #{keyword}, '%'))");
        }
        if (query.categoryId() != null && !query.categoryId().isBlank()) {
            sql.append(" AND c.public_id = #{categoryId}");
        }
        if ("FREE".equals(query.pricing())) {
            sql.append(" AND cv.requires_points = FALSE");
        } else if ("REQUIRES_POINTS".equals(query.pricing())) {
            sql.append(" AND cv.requires_points = TRUE");
        }
        if (query.compatibleOnly()) {
            sql.append(" AND EXISTS (SELECT 1 FROM custom_assistants ca")
                    .append(" WHERE ca.user_id = #{userId} AND ca.status = 'ACTIVE')");
        }
        return sql.toString();
    }
}
