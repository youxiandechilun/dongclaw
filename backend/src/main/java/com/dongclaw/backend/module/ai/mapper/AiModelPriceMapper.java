package com.dongclaw.backend.module.ai.mapper;

import com.dongclaw.backend.module.ai.mapper.provider.AiModelPriceSqlProvider;
import com.dongclaw.backend.module.ai.model.price.AiModelPriceCreation;
import com.dongclaw.backend.module.ai.model.price.AiModelPriceRecord;
import com.dongclaw.backend.module.ai.model.price.AiModelPriceUpdate;
import com.dongclaw.backend.module.ai.model.request.price.AiModelPricePageQuery;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.SelectProvider;
import org.apache.ibatis.annotations.Update;

import java.time.OffsetDateTime;
import java.util.List;

@Mapper
public interface AiModelPriceMapper {

    @SelectProvider(type = AiModelPriceSqlProvider.class, method = "count")
    long count(AiModelPricePageQuery query);

    @SelectProvider(type = AiModelPriceSqlProvider.class, method = "page")
    List<AiModelPriceRecord> page(AiModelPricePageQuery query);

    @SelectProvider(type = AiModelPriceSqlProvider.class, method = "findByPublicId")
    AiModelPriceRecord findByPublicId(@Param("publicId") String publicId);

    @SelectProvider(type = AiModelPriceSqlProvider.class, method = "findByPublicIdForUpdate")
    AiModelPriceRecord findByPublicIdForUpdate(@Param("publicId") String publicId);

    @SelectProvider(type = AiModelPriceSqlProvider.class, method = "findActiveByModelId")
    AiModelPriceRecord findActiveByModelId(@Param("modelId") long modelId);

    @Select("""
            SELECT COALESCE(MAX(price_version), 0)
            FROM ai_model_price_versions WHERE model_id = #{modelId} FOR UPDATE
            """)
    long maxVersionForUpdate(@Param("modelId") long modelId);

    @Insert("""
            INSERT INTO ai_model_price_versions (
                public_id, model_id, price_version, status, currency,
                input_cost_per_million_minor, output_cost_per_million_minor,
                image_cost_minor, video_second_cost_minor, effective_at, created_by
            ) VALUES (
                #{publicId}, #{modelId}, #{priceVersion}, 'DRAFT', #{currency},
                #{inputCostPerMillionMinor}, #{outputCostPerMillionMinor},
                #{imageCostMinor}, #{videoSecondCostMinor}, #{effectiveAt}, #{createdBy}
            )
            """)
    int insert(AiModelPriceCreation creation);

    @Update("""
            UPDATE ai_model_price_versions
            SET currency = #{currency},
                input_cost_per_million_minor = #{inputCostPerMillionMinor},
                output_cost_per_million_minor = #{outputCostPerMillionMinor},
                image_cost_minor = #{imageCostMinor},
                video_second_cost_minor = #{videoSecondCostMinor},
                effective_at = #{effectiveAt}, version = version + 1
            WHERE id = #{id} AND status = 'DRAFT' AND version = #{version}
            """)
    int updateDraft(AiModelPriceUpdate update);

    @Update("""
            UPDATE ai_model_price_versions
            SET status = 'DISABLED', version = version + 1
            WHERE model_id = #{modelId} AND status = 'ACTIVE' AND id <> #{exceptId}
            """)
    int disableOtherActive(
            @Param("modelId") long modelId,
            @Param("exceptId") long exceptId);

    @Update("""
            UPDATE ai_model_price_versions
            SET status = 'ACTIVE', effective_at = #{effectiveAt},
                published_at = #{publishedAt}, version = version + 1
            WHERE id = #{id} AND status = 'DRAFT' AND version = #{version}
            """)
    int publish(
            @Param("id") long id,
            @Param("version") long version,
            @Param("effectiveAt") OffsetDateTime effectiveAt,
            @Param("publishedAt") OffsetDateTime publishedAt);

    @Update("""
            UPDATE ai_model_price_versions
            SET status = 'DISABLED', version = version + 1
            WHERE id = #{id} AND status = 'ACTIVE' AND version = #{version}
            """)
    int disable(@Param("id") long id, @Param("version") long version);
}
