package com.dongclaw.backend.module.assistant.mapper.provider;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.api.SortDirection;

public final class OfficialAssistantSqlProvider {

    private static final String SELECT_FIELDS = """
            SELECT v.id, v.public_id AS configuration_public_id, v.assistant_id,
                   a.public_id AS assistant_public_id, a.assistant_code,
                   v.configuration_version, v.status, v.name, v.role_summary,
                   v.role_instruction, v.greeting, v.scene_code, v.billing_rule_key,
                   billing.display_name AS billing_rule_name,
                   v.avatar_url, v.avatar_resource_version, v.sort_order,
                   (SELECT COUNT(*) FROM official_assistant_builtin_skills skill
                    WHERE skill.assistant_version_id = v.id) AS built_in_skill_count,
                   v.published_at, v.disabled_at, v.created_by, v.version,
                   v.created_at, v.updated_at
            FROM official_assistant_versions v
            INNER JOIN official_assistants a ON a.id = v.assistant_id
            LEFT JOIN point_billing_rules billing
                   ON billing.rule_key = v.billing_rule_key AND billing.status = 'ACTIVE'
            """;

    public String page(PageQuery query) {
        final String column = switch (query.sortBy() == null ? "" : query.sortBy()) {
            case "name" -> "v.name";
            case "status" -> "v.status";
            case "updatedAt" -> "v.updated_at";
            default -> "v.sort_order";
        };
        final String direction = query.sortDirection() == SortDirection.DESC ? "DESC" : "ASC";
        return SELECT_FIELDS + preferredVersionCondition("a.id")
                + " ORDER BY " + column + " " + direction
                + ", a.id LIMIT #{pageSize} OFFSET #{offset}";
    }

    public String findPreferred() {
        return SELECT_FIELDS + " WHERE a.public_id = #{assistantPublicId}"
                + preferredVersionCondition("a.id").replaceFirst(" WHERE", " AND");
    }

    public String findActive() {
        return SELECT_FIELDS
                + " WHERE a.public_id = #{assistantPublicId} AND v.status = 'ACTIVE'";
    }

    public String findByConfigurationId() {
        return SELECT_FIELDS + " WHERE v.public_id = #{configurationPublicId}";
    }

    private String preferredVersionCondition(String assistantIdExpression) {
        return " WHERE v.id = (SELECT candidate.id FROM official_assistant_versions candidate"
                + " WHERE candidate.assistant_id = " + assistantIdExpression
                + " ORDER BY CASE candidate.status WHEN 'DRAFT' THEN 0"
                + " WHEN 'ACTIVE' THEN 1 ELSE 2 END, candidate.configuration_version DESC"
                + " LIMIT 1)";
    }
}
