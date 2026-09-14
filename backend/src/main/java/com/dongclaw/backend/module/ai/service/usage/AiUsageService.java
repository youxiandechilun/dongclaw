package com.dongclaw.backend.module.ai.service.usage;

import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.module.ai.mapper.AiUsageMapper;
import com.dongclaw.backend.module.ai.model.request.usage.AiUsagePageQuery;
import com.dongclaw.backend.module.ai.model.response.usage.AiUsageRecordResponse;
import com.dongclaw.backend.module.ai.model.usage.AiUsageRecord;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class AiUsageService {

    private final AiUsageMapper usageMapper;

    public AiUsageService(AiUsageMapper usageMapper) {
        this.usageMapper = usageMapper;
    }

    public PageResult<AiUsageRecordResponse> page(AiUsagePageQuery query) {
        final long total = usageMapper.count(query);
        if (total == 0) {
            return PageResult.empty(query.pageNo(), query.pageSize());
        }
        return PageResult.of(usageMapper.page(query).stream().map(this::response).toList(),
                query.pageNo(), query.pageSize(), total);
    }

    public List<AiUsageRecordResponse> findByTaskId(long taskId) {
        return usageMapper.findByTaskId(taskId).stream().map(this::response).toList();
    }

    private AiUsageRecordResponse response(AiUsageRecord usage) {
        return new AiUsageRecordResponse(
                usage.publicId(), usage.taskPublicId(), usage.stagePublicId(),
                usage.connectionConfigurationPublicId(), usage.modelPublicId(),
                usage.modelName(), usage.priceVersionPublicId(), usage.providerRequestId(),
                usage.providerChargeId(), string(usage.inputUnits()), string(usage.outputUnits()),
                usage.imageCount(), string(usage.videoSeconds()), usage.costBasis(),
                string(usage.costMinor()), usage.currency(), string(usage.latencyMs()),
                usage.succeeded(), usage.resultCode(), usage.occurredAt(), usage.createdAt());
    }

    private String string(Long value) {
        return value == null ? null : Long.toString(value);
    }
}
