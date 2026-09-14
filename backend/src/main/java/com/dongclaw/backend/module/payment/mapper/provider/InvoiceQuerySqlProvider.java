package com.dongclaw.backend.module.payment.mapper.provider;

import com.dongclaw.backend.module.payment.model.request.PaymentAdminPageQuery;

public final class InvoiceQuerySqlProvider {

    public String page(PaymentAdminPageQuery query) {
        return com.dongclaw.backend.module.payment.mapper.PaymentInvoiceMapper.SELECT_FIELDS
                + where(query)
                + " ORDER BY ir.created_at DESC, ir.id DESC LIMIT #{pageSize} OFFSET #{offset}";
    }

    public String count(PaymentAdminPageQuery query) {
        return "SELECT COUNT(*) FROM invoice_requests ir"
                + " INNER JOIN users u ON u.id = ir.user_id"
                + " INNER JOIN recharge_orders ro ON ro.id = ir.order_id"
                + where(query);
    }

    private String where(PaymentAdminPageQuery query) {
        if (query.keyword() == null || query.keyword().isBlank()) {
            return "";
        }
        return " WHERE ir.public_id LIKE CONCAT('%', #{keyword}, '%')"
                + " OR u.public_id LIKE CONCAT('%', #{keyword}, '%')"
                + " OR ro.order_number LIKE CONCAT('%', #{keyword}, '%')"
                + " OR ir.title LIKE CONCAT('%', #{keyword}, '%')";
    }
}
