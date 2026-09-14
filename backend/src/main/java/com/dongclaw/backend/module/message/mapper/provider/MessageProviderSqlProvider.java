package com.dongclaw.backend.module.message.mapper.provider;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.api.SortDirection;

public final class MessageProviderSqlProvider {

    public String page(PageQuery query) {
        final String sortColumn = switch (query.sortBy() == null ? "" : query.sortBy()) {
            case "name" -> "p.provider_name";
            case "updatedAt" -> "p.updated_at";
            default -> "p.created_at";
        };
        final String direction = query.sortDirection() == SortDirection.ASC ? "ASC" : "DESC";
        return """
                SELECT p.public_id, p.provider_code, p.provider_name, p.channel_type,
                       a.public_id AS active_configuration_id,
                       COALESCE(a.status, l.status) AS status,
                       COALESCE(a.sms_signature, l.sms_signature) AS sms_signature,
                       COALESCE(a.login_template_code, l.login_template_code) AS login_template_code,
                       COALESCE(a.last_validated_at, l.last_validated_at) AS last_validated_at,
                       (
                           SELECT COUNT(*) FROM message_deliveries d
                           WHERE d.configuration_id = COALESCE(a.id, l.id)
                             AND d.created_at >= CURRENT_DATE
                       ) AS today_deliveries,
                       (
                           SELECT COUNT(*) FROM message_deliveries d
                           WHERE d.configuration_id = COALESCE(a.id, l.id)
                             AND d.status = 'SENT'
                             AND d.created_at >= CURRENT_DATE
                       ) AS today_successful_deliveries,
                       (
                           SELECT COALESCE(SUM(d.estimated_cost_micros_yuan), 0)
                           FROM message_deliveries d
                           WHERE d.configuration_id = COALESCE(a.id, l.id)
                             AND d.status = 'SENT'
                             AND d.created_at >= CURRENT_DATE
                       ) AS estimated_cost_micros_yuan,
                       COALESCE(a.configuration_version, l.configuration_version) AS configuration_version,
                       GREATEST(p.updated_at, COALESCE(a.updated_at, l.updated_at, p.updated_at)) AS updated_at
                FROM message_providers p
                LEFT JOIN message_provider_configurations a ON a.id = (
                    SELECT ca.id FROM message_provider_configurations ca
                    WHERE ca.provider_id = p.id AND ca.status = 'ACTIVE'
                    ORDER BY ca.configuration_version DESC LIMIT 1
                )
                LEFT JOIN message_provider_configurations l ON l.id = (
                    SELECT cl.id FROM message_provider_configurations cl
                    WHERE cl.provider_id = p.id
                    ORDER BY cl.configuration_version DESC LIMIT 1
                )
                ORDER BY %s %s, p.id DESC
                LIMIT #{pageSize} OFFSET #{offset}
                """.formatted(sortColumn, direction);
    }
}
