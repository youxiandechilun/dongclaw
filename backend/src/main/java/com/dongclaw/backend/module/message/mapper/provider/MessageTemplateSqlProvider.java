package com.dongclaw.backend.module.message.mapper.provider;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.api.SortDirection;

public final class MessageTemplateSqlProvider {

    private static final String SELECT_FIELDS = """
            SELECT t.id, t.public_id, t.configuration_id,
                   c.public_id AS configuration_public_id, t.template_purpose,
                   t.provider_template_code, t.sms_signature, t.review_status,
                   t.provider_status_code, t.validation_message, t.last_validated_at,
                   t.created_at, t.updated_at
            FROM message_templates t
            INNER JOIN message_provider_configurations c ON c.id = t.configuration_id
            """;

    public String page(PageQuery query) {
        final String sortColumn = switch (query.sortBy() == null ? "" : query.sortBy()) {
            case "updatedAt" -> "t.updated_at";
            case "purpose" -> "t.template_purpose";
            case "reviewStatus" -> "t.review_status";
            default -> "t.created_at";
        };
        final String direction = query.sortDirection() == SortDirection.ASC ? "ASC" : "DESC";
        return SELECT_FIELDS + " ORDER BY " + sortColumn + " " + direction
                + ", t.id DESC LIMIT #{pageSize} OFFSET #{offset}";
    }

    public String findByConfigurationAndPurpose() {
        return SELECT_FIELDS + """
                 WHERE t.configuration_id = #{configurationId}
                   AND t.template_purpose = #{purpose}
                """;
    }
}
