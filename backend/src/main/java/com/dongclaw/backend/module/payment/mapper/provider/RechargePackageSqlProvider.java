package com.dongclaw.backend.module.payment.mapper.provider;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.api.SortDirection;

public final class RechargePackageSqlProvider {

    public static final String SELECT_FIELDS = """
            SELECT id, public_id, package_key, package_version, status, title,
                   price_fen, base_points, bonus_points, recommended,
                   purchase_limit_per_user, effective_at, expires_at, published_at,
                   created_by, version, created_at, updated_at
            FROM recharge_packages
            """;

    public String page(PageQuery query) {
        final String column = switch (query.sortBy() == null ? "" : query.sortBy()) {
            case "updatedAt" -> "updated_at";
            case "packageVersion" -> "package_version";
            case "priceFen" -> "price_fen";
            case "status" -> "status";
            default -> "created_at";
        };
        final String direction = query.sortDirection() == SortDirection.ASC ? "ASC" : "DESC";
        return SELECT_FIELDS + " WHERE status <> 'REMOVED' ORDER BY " + column + " " + direction
                + ", id DESC LIMIT #{pageSize} OFFSET #{offset}";
    }
}
