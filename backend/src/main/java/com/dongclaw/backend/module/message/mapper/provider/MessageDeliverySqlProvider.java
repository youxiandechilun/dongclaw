package com.dongclaw.backend.module.message.mapper.provider;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.api.SortDirection;

public final class MessageDeliverySqlProvider {

    private static final String SELECT_FIELDS = """
            SELECT d.id, d.public_id, c.public_id AS configuration_public_id,
                   p.provider_code, t.public_id AS template_public_id,
                   d.delivery_type, d.message_purpose, d.recipient_masked, d.status,
                   d.provider_request_id, d.provider_message_id,
                   d.provider_result_code, d.provider_result_message,
                   d.estimated_cost_micros_yuan, d.request_id,
                   d.sent_at, d.failed_at, d.created_at, d.updated_at
            FROM message_deliveries d
            INNER JOIN message_provider_configurations c ON c.id = d.configuration_id
            INNER JOIN message_providers p ON p.id = c.provider_id
            INNER JOIN message_templates t ON t.id = d.template_id
            """;

    public String page(PageQuery query) {
        final String sortColumn = switch (query.sortBy() == null ? "" : query.sortBy()) {
            case "updatedAt" -> "d.updated_at";
            case "status" -> "d.status";
            case "purpose" -> "d.message_purpose";
            default -> "d.created_at";
        };
        final String direction = query.sortDirection() == SortDirection.ASC ? "ASC" : "DESC";
        return SELECT_FIELDS + " ORDER BY " + sortColumn + " " + direction
                + ", d.id DESC LIMIT #{pageSize} OFFSET #{offset}";
    }

    public String findByPublicId() {
        return SELECT_FIELDS + " WHERE d.public_id = #{publicId}";
    }
}
