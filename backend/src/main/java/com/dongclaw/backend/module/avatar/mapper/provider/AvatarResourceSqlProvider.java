package com.dongclaw.backend.module.avatar.mapper.provider;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.api.SortDirection;

public final class AvatarResourceSqlProvider {

    public static final String SELECT_FIELDS = """
            SELECT r.id, r.public_id, r.owner_user_id, owner.public_id AS owner_public_id,
                   r.group_id, g.public_id AS group_public_id, g.label AS group_label,
                   r.source, r.label, r.media_type, r.byte_size, r.width, r.height,
                   r.content_sha256, r.status, r.sort_order, r.resource_version,
                   r.review_reason, r.reviewed_at, r.version, r.created_at, r.updated_at
            FROM avatar_resources r
            LEFT JOIN users owner ON owner.id = r.owner_user_id
            LEFT JOIN avatar_groups g ON g.id = r.group_id
            """;

    public String page(PageQuery query) {
        final String column = switch (query.sortBy() == null ? "" : query.sortBy()) {
            case "label" -> "r.label";
            case "status" -> "r.status";
            case "sortOrder" -> "r.sort_order";
            case "updatedAt" -> "r.updated_at";
            default -> "r.created_at";
        };
        final String direction = query.sortDirection() == SortDirection.ASC ? "ASC" : "DESC";
        return SELECT_FIELDS + " WHERE r.status <> 'DELETED' ORDER BY " + column + " "
                + direction + ", r.id DESC LIMIT #{pageSize} OFFSET #{offset}";
    }

    public String findByPublicId() {
        return SELECT_FIELDS + " WHERE r.public_id = #{publicId}";
    }

    public String findByPublicIdForUpdate() {
        return findByPublicId() + " FOR UPDATE";
    }

    public String listActiveLibrary() {
        return SELECT_FIELDS
                + " WHERE r.status = 'ACTIVE' AND r.source = 'ADMIN_UPLOAD'"
                + " AND r.owner_user_id IS NULL"
                + " ORDER BY r.sort_order, r.id";
    }
}
