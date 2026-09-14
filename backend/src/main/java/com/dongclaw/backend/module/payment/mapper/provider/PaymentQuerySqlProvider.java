package com.dongclaw.backend.module.payment.mapper.provider;

import com.dongclaw.backend.module.payment.model.request.PaymentAdminPageQuery;

public final class PaymentQuerySqlProvider {

    public static final String ORDER_SELECT = """
            SELECT ro.public_id AS order_id, u.public_id AS user_id,
                   ro.amount_fen AS amount, ro.base_points, ro.bonus_points AS gift_points,
                   ro.payment_channel, ro.channel_order_id, ro.status AS payment_status,
                   CASE WHEN ro.status IN ('CREDITED', 'REFUNDING', 'REFUNDED')
                        THEN 'CREDITED' ELSE 'PENDING' END AS credit_status,
                   ro.created_at, ro.paid_at,
                   (SELECT pr.public_id FROM payment_refunds pr WHERE pr.order_id = ro.id
                    ORDER BY pr.created_at DESC, pr.id DESC LIMIT 1) AS latest_refund_id,
                   (SELECT pr.status FROM payment_refunds pr WHERE pr.order_id = ro.id
                    ORDER BY pr.created_at DESC, pr.id DESC LIMIT 1) AS refund_status
            FROM recharge_orders ro
            INNER JOIN users u ON u.id = ro.user_id
            """;

    public static final String CALLBACK_SELECT = """
            SELECT cb.public_id AS callback_id, pc.channel_code,
                   pcc.public_id AS configuration_id, ro.public_id AS order_id,
                   cb.provider_event_id, cb.provider_order_id, cb.merchant_order_number,
                   cb.event_type, cb.amount_fen, cb.paid_at, cb.payload_sha256,
                   cb.signature_valid, cb.processing_status, cb.processing_code,
                   cb.processing_message, cb.processed_at, cb.created_at
            FROM payment_callbacks cb
            INNER JOIN payment_channels pc ON pc.id = cb.channel_id
            INNER JOIN payment_channel_configurations pcc ON pcc.id = cb.configuration_id
            LEFT JOIN recharge_orders ro ON ro.id = cb.order_id
            """;

    public String pageOrders(PaymentAdminPageQuery query) {
        return ORDER_SELECT + orderWhere(query)
                + " ORDER BY ro.created_at DESC, ro.id DESC LIMIT #{pageSize} OFFSET #{offset}";
    }

    public String countOrders(PaymentAdminPageQuery query) {
        return "SELECT COUNT(*) FROM recharge_orders ro INNER JOIN users u ON u.id = ro.user_id"
                + orderWhere(query);
    }

    public String pageCallbacks(PaymentAdminPageQuery query) {
        return CALLBACK_SELECT + callbackWhere(query)
                + " ORDER BY cb.created_at DESC, cb.id DESC LIMIT #{pageSize} OFFSET #{offset}";
    }

    public String countCallbacks(PaymentAdminPageQuery query) {
        return "SELECT COUNT(*) FROM payment_callbacks cb"
                + " LEFT JOIN recharge_orders ro ON ro.id = cb.order_id"
                + callbackWhere(query);
    }

    private String orderWhere(PaymentAdminPageQuery query) {
        return hasKeyword(query)
                ? " WHERE ro.public_id LIKE CONCAT('%', #{keyword}, '%')"
                + " OR ro.order_number LIKE CONCAT('%', #{keyword}, '%')"
                + " OR u.public_id LIKE CONCAT('%', #{keyword}, '%')"
                : "";
    }

    private String callbackWhere(PaymentAdminPageQuery query) {
        return hasKeyword(query)
                ? " WHERE cb.public_id LIKE CONCAT('%', #{keyword}, '%')"
                + " OR cb.provider_event_id LIKE CONCAT('%', #{keyword}, '%')"
                + " OR cb.merchant_order_number LIKE CONCAT('%', #{keyword}, '%')"
                : "";
    }

    private boolean hasKeyword(PaymentAdminPageQuery query) {
        return query.keyword() != null && !query.keyword().isBlank();
    }
}
