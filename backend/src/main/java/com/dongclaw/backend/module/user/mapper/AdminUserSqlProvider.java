package com.dongclaw.backend.module.user.mapper;

import com.dongclaw.backend.common.api.SortDirection;
import com.dongclaw.backend.module.user.model.request.AdminUserPageQuery;
import org.apache.ibatis.jdbc.SQL;

import java.util.Map;

public final class AdminUserSqlProvider {

    private static final Map<String, String> SORT_COLUMNS = Map.of(
            "createdAt", "u.created_at",
            "lastActiveAt", "u.last_active_at",
            "status", "u.status",
            "availablePoints", "available_points");
    private static final String DEFAULT_SORT_COLUMN = "u.created_at";

    public String pageBy(AdminUserPageQuery query) {
        final SQL sql = baseSelect();
        applyConditions(sql, query);
        sql.ORDER_BY(sortColumn(query) + " " + sortDirection(query), "u.id DESC");
        return sql + " LIMIT #{pageSize} OFFSET #{offset}";
    }

    public String countBy(AdminUserPageQuery query) {
        final SQL sql = new SQL()
                .SELECT("COUNT(*)")
                .FROM("users u");
        applyConditions(sql, query);
        return sql.toString();
    }

    private SQL baseSelect() {
        return new SQL()
                .SELECT("""
                        u.id, u.public_id, u.email, u.phone, u.status, u.last_active_at,
                        u.status_reason, u.created_at, u.version,
                        COALESCE(pa.available_points, 0) AS available_points,
                        COALESCE(pa.version, 0) AS point_account_version,
                        COALESCE((SELECT SUM(ro.amount_fen) FROM recharge_orders ro
                            WHERE ro.user_id = u.id
                              AND ro.status IN ('PAID', 'CREDITED', 'REFUNDING')), 0) AS total_recharge_fen,
                        COALESCE((SELECT SUM(-pt.points_delta) FROM point_transactions pt
                            WHERE pt.account_id = pa.id AND pt.points_delta < 0), 0) AS total_consumed_points,
                        COALESCE((SELECT COUNT(*) FROM ai_tasks task
                            WHERE task.user_id = u.id), 0) AS task_count
                        """)
                .FROM("users u")
                .LEFT_OUTER_JOIN("point_accounts pa ON pa.user_id = u.id");
    }

    private void applyConditions(SQL sql, AdminUserPageQuery query) {
        if (query.keyword() != null) {
            sql.WHERE("""
                    (u.public_id LIKE #{keywordPattern}
                     OR u.email LIKE #{keywordPattern}
                     OR u.phone LIKE #{keywordPattern})
                    """);
        }
        if (query.status() != null) {
            sql.WHERE("u.status = #{status}");
        }
    }

    private String sortColumn(AdminUserPageQuery query) {
        return query.sortBy() == null
                ? DEFAULT_SORT_COLUMN
                : SORT_COLUMNS.getOrDefault(query.sortBy(), DEFAULT_SORT_COLUMN);
    }

    private String sortDirection(AdminUserPageQuery query) {
        return query.sortDirection() == SortDirection.ASC ? "ASC" : "DESC";
    }
}
