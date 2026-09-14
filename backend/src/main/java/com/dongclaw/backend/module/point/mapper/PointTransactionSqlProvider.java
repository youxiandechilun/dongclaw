package com.dongclaw.backend.module.point.mapper;

import com.dongclaw.backend.common.api.SortDirection;
import com.dongclaw.backend.module.point.model.request.PointTransactionPageQuery;
import org.apache.ibatis.jdbc.SQL;

import java.util.Map;

public final class PointTransactionSqlProvider {

    private static final Map<String, String> SORT_COLUMNS = Map.of(
            "createdAt", "pt.created_at",
            "changeAmount", "pt.points_delta",
            "balanceAfter", "pt.balance_after");
    private static final String DEFAULT_SORT_COLUMN = "pt.created_at";

    public String pageBy(PointTransactionPageQuery query) {
        final SQL sql = baseSelect("""
                pt.id, pt.public_id, pt.account_id, u.public_id AS user_public_id,
                pt.transaction_type, pt.points_delta, pt.balance_after,
                pt.business_reference, pt.description, pt.source,
                admin.public_id AS administrator_public_id,
                pt.idempotency_key, pt.request_fingerprint, pt.created_at
                """);
        applyConditions(sql, query);
        sql.ORDER_BY(sortColumn(query) + " " + sortDirection(query), "pt.id DESC");
        return sql + " LIMIT #{pageSize} OFFSET #{offset}";
    }

    public String countBy(PointTransactionPageQuery query) {
        final SQL sql = baseSelect("COUNT(*)");
        applyConditions(sql, query);
        return sql.toString();
    }

    private SQL baseSelect(String columns) {
        return new SQL()
                .SELECT(columns)
                .FROM("point_transactions pt")
                .INNER_JOIN("point_accounts pa ON pa.id = pt.account_id")
                .INNER_JOIN("users u ON u.id = pa.user_id")
                .LEFT_OUTER_JOIN("administrators admin ON admin.id = pt.administrator_id");
    }

    private void applyConditions(SQL sql, PointTransactionPageQuery query) {
        if (query.userId() != null) {
            sql.WHERE("u.public_id = #{userId}");
        }
        if (query.type() != null) {
            sql.WHERE("pt.transaction_type = #{type}");
        }
        if (query.source() != null) {
            sql.WHERE("pt.source = #{source}");
        }
    }

    private String sortColumn(PointTransactionPageQuery query) {
        return query.sortBy() == null
                ? DEFAULT_SORT_COLUMN
                : SORT_COLUMNS.getOrDefault(query.sortBy(), DEFAULT_SORT_COLUMN);
    }

    private String sortDirection(PointTransactionPageQuery query) {
        return query.sortDirection() == SortDirection.ASC ? "ASC" : "DESC";
    }
}
