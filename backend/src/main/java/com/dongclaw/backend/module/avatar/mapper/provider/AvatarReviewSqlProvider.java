package com.dongclaw.backend.module.avatar.mapper.provider;

import com.dongclaw.backend.module.avatar.model.request.admin.AvatarReviewPageQuery;

public final class AvatarReviewSqlProvider {

    public static final String SELECT_FIELDS = """
            SELECT review.id, review.public_id, review.resource_id,
                   resource.public_id AS resource_public_id,
                   review.user_id, user.public_id AS user_public_id,
                   user.public_id AS user_account,
                   review.status, review.decision_reason,
                   resource.media_type, resource.byte_size, resource.width, resource.height,
                   review.reviewed_at, review.version, review.created_at, review.updated_at
            FROM avatar_reviews review
            INNER JOIN avatar_resources resource ON resource.id = review.resource_id
            INNER JOIN users user ON user.id = review.user_id
            """;

    public String page(AvatarReviewPageQuery query) {
        return SELECT_FIELDS + conditions(query)
                + " ORDER BY review.created_at DESC, review.id DESC"
                + " LIMIT #{pageSize} OFFSET #{offset}";
    }

    public String count(AvatarReviewPageQuery query) {
        return "SELECT COUNT(*) FROM avatar_reviews review" + conditions(query);
    }

    public String findByPublicIdForUpdate() {
        return findByPublicId() + " FOR UPDATE";
    }

    public String findByPublicId() {
        return SELECT_FIELDS + " WHERE review.public_id = #{publicId}";
    }

    private String conditions(AvatarReviewPageQuery query) {
        return query.status() == null ? " WHERE 1 = 1" : " WHERE review.status = #{status}";
    }
}
