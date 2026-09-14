package com.dongclaw.backend.module.ai.mapper.provider;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.api.SortDirection;

public final class PointBillingRuleSqlProvider {

    public static final String SELECT_FIELDS = """
            SELECT id, public_id, rule_key, display_name, scene_code, rule_version, status,
                   reserved_points, base_points, input_units_per_point,
                   output_units_per_point, image_points, video_second_points,
                   maximum_settled_points, failure_charge_points, published_at,
                   created_by, version, created_at, updated_at
            FROM point_billing_rules
            """;

    public String page(PageQuery query) {
        final String column = switch (query.sortBy() == null ? "" : query.sortBy()) {
            case "updatedAt" -> "updated_at";
            case "ruleVersion" -> "rule_version";
            case "status" -> "status";
            case "ruleKey" -> "rule_key";
            case "sceneCode" -> "scene_code";
            default -> "created_at";
        };
        final String direction = query.sortDirection() == SortDirection.ASC ? "ASC" : "DESC";
        return SELECT_FIELDS + " ORDER BY " + column + " " + direction
                + ", id DESC LIMIT #{pageSize} OFFSET #{offset}";
    }

    public String findByPublicId() {
        return SELECT_FIELDS + " WHERE public_id = #{publicId}";
    }

    public String findActiveByKey() {
        return SELECT_FIELDS + " WHERE rule_key = #{ruleKey} AND status = 'ACTIVE'";
    }
}
