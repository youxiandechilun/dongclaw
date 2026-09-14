package com.dongclaw.backend.module.point.mapper;

import com.dongclaw.backend.module.point.model.request.ClientPointFlowQuery;
import com.dongclaw.backend.module.point.model.response.ClientPointFlowType;

public final class ClientPointFlowSqlProvider {

    private static final String FROM_AND_WHERE = """
            FROM point_transactions pt
            INNER JOIN point_accounts pa ON pa.id = pt.account_id
            LEFT JOIN recharge_orders ro
              ON pt.business_reference = CONCAT('RECHARGE:', ro.order_number)
            WHERE pa.user_id = #{userId}
              AND pt.transaction_type <> 'TASK_RESERVATION'
              AND NOT (
                  pt.transaction_type = 'TASK_REFUND'
                  AND (
                      pt.business_reference LIKE 'TASK_CANCEL_RELEASE:%'
                      OR pt.business_reference LIKE 'ASSISTANT_WIZARD_EXPIRATION:%'
                      OR pt.business_reference LIKE 'ASSISTANT_WIZARD_RESERVE_ADJ:%'
                  )
              )
            """;

    public String page(ClientPointFlowQuery query) {
        return """
                SELECT pt.public_id, pt.transaction_type, pt.points_delta,
                       pt.balance_after, pt.business_reference, pt.description,
                       ro.order_number, pt.created_at
                """ + FROM_AND_WHERE + conditions(query)
                + " ORDER BY pt.created_at DESC, pt.id DESC LIMIT #{pageSize} OFFSET #{offset}";
    }

    public String count(ClientPointFlowQuery query) {
        return "SELECT COUNT(*) " + FROM_AND_WHERE + conditions(query);
    }

    private String conditions(ClientPointFlowQuery query) {
        final StringBuilder sql = new StringBuilder();
        if (query.type() != null) {
            sql.append(typeCondition(query.type()));
        }
        if (query.createdFrom() != null) {
            sql.append(" AND pt.created_at >= #{createdFrom}");
        }
        if (query.createdTo() != null) {
            sql.append(" AND pt.created_at <= #{createdTo}");
        }
        return sql.toString();
    }

    private String typeCondition(ClientPointFlowType type) {
        return switch (type) {
            case RECHARGE -> " AND pt.transaction_type = 'RECHARGE'";
            case GRANT -> " AND pt.transaction_type IN ('GIFT', 'ADMIN_ADJUSTMENT') AND pt.points_delta > 0";
            case CONSUME -> " AND pt.transaction_type IN ('TASK_SETTLEMENT', 'ADMIN_ADJUSTMENT') AND pt.points_delta < 0";
            case RELEASE -> " AND 1 = 0";
            case REFUND -> " AND pt.transaction_type IN ('TASK_REFUND', 'RECHARGE_REFUND')";
        };
    }
}
