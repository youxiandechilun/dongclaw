package com.dongclaw.backend.module.security.mapper;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.api.SortDirection;

public final class SecurityPolicySqlProvider {

    static final String SELECT_FIELDS = """
            SELECT id, public_id, policy_key, policy_version, policy_type,
                   risk_level, subject, status, window_seconds, max_attempts,
                   lock_seconds, amount_threshold_fen, require_mfa,
                   retention_days, validation_code, validation_message,
                   last_validated_at, published_at, created_by, version,
                   created_at, updated_at
            FROM security_policy_versions
            """;

    public String page(PageQuery query) {
        final String column = switch (query.sortBy() == null ? "" : query.sortBy()) {
            case "policyVersion" -> "policy_version";
            case "riskLevel" -> "risk_level";
            case "status" -> "status";
            case "lastValidatedAt" -> "last_validated_at";
            default -> "created_at";
        };
        final String direction = query.sortDirection() == SortDirection.ASC ? "ASC" : "DESC";
        return SELECT_FIELDS + " ORDER BY " + column + " " + direction
                + ", id DESC LIMIT #{pageSize} OFFSET #{offset}";
    }

    public String findByPublicId() {
        return SELECT_FIELDS + " WHERE public_id = #{publicId}";
    }
}
