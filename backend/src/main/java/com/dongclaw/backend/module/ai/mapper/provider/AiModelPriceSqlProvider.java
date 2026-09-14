package com.dongclaw.backend.module.ai.mapper.provider;

import com.dongclaw.backend.module.ai.model.request.price.AiModelPricePageQuery;

public final class AiModelPriceSqlProvider {

    public static final String SELECT_FIELDS = """
            SELECT p.id, p.public_id, p.model_id, m.public_id AS model_public_id,
                   m.display_name AS model_name, p.price_version, p.status, p.currency,
                   p.input_cost_per_million_minor, p.output_cost_per_million_minor,
                   p.image_cost_minor, p.video_second_cost_minor, p.effective_at,
                   p.published_at, p.created_by, p.version, p.created_at, p.updated_at
            FROM ai_model_price_versions p
            INNER JOIN ai_models m ON m.id = p.model_id
            """;

    public String page(AiModelPricePageQuery query) {
        return SELECT_FIELDS + conditions(query)
                + " ORDER BY p.created_at DESC, p.id DESC LIMIT #{pageSize} OFFSET #{offset}";
    }

    public String count(AiModelPricePageQuery query) {
        return "SELECT COUNT(*) FROM ai_model_price_versions p"
                + " INNER JOIN ai_models m ON m.id = p.model_id" + conditions(query);
    }

    public String findByPublicId() {
        return SELECT_FIELDS + " WHERE p.public_id = #{publicId}";
    }

    public String findByPublicIdForUpdate() {
        return findByPublicId() + " FOR UPDATE";
    }

    public String findActiveByModelId() {
        return SELECT_FIELDS + " WHERE p.model_id = #{modelId} AND p.status = 'ACTIVE'";
    }

    private String conditions(AiModelPricePageQuery query) {
        final StringBuilder sql = new StringBuilder(" WHERE 1 = 1");
        if (query.modelId() != null) {
            sql.append(" AND m.public_id = #{modelId}");
        }
        if (query.status() != null) {
            sql.append(" AND p.status = #{status}");
        }
        return sql.toString();
    }
}
