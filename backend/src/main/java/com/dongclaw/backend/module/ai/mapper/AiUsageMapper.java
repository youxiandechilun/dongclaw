package com.dongclaw.backend.module.ai.mapper;

import com.dongclaw.backend.module.ai.mapper.provider.AiUsageSqlProvider;
import com.dongclaw.backend.module.ai.model.request.usage.AiUsagePageQuery;
import com.dongclaw.backend.module.ai.model.usage.AiUsageCreation;
import com.dongclaw.backend.module.ai.model.usage.AiUsageRecord;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.SelectProvider;

import java.util.List;

@Mapper
public interface AiUsageMapper {

    @Insert("""
            INSERT INTO ai_usage_records (
                public_id, task_id, stage_id, connection_version_id, model_id,
                price_version_id, provider_request_id, provider_charge_id,
                input_units, output_units, image_count, video_seconds,
                cost_basis, cost_minor, currency, latency_ms, succeeded,
                result_code, occurred_at
            ) VALUES (
                #{publicId}, #{taskId}, #{stageId}, #{connectionVersionId}, #{modelId},
                #{priceVersionId}, #{providerRequestId}, #{providerChargeId},
                #{inputUnits}, #{outputUnits}, #{imageCount}, #{videoSeconds},
                #{costBasis}, #{costMinor}, #{currency}, #{latencyMs}, #{succeeded},
                #{resultCode}, #{occurredAt}
            )
            """)
    int insert(AiUsageCreation creation);

    @SelectProvider(type = AiUsageSqlProvider.class, method = "page")
    List<AiUsageRecord> page(AiUsagePageQuery query);

    @SelectProvider(type = AiUsageSqlProvider.class, method = "count")
    long count(AiUsagePageQuery query);

    @Select(AiUsageSqlProvider.SELECT_FIELDS + " WHERE ur.task_id = #{taskId}"
            + " ORDER BY ur.occurred_at, ur.id")
    List<AiUsageRecord> findByTaskId(@Param("taskId") long taskId);
}
