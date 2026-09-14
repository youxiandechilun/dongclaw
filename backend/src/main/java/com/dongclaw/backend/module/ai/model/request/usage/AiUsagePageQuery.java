package com.dongclaw.backend.module.ai.model.request.usage;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.module.ai.model.usage.AiCostBasis;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record AiUsagePageQuery(
        @NotNull @Min(1) Integer pageNo,
        @Min(1) @Max(100) Integer pageSize,
        @Pattern(regexp = "[0-9A-HJKMNP-TV-Z]{26}") String taskId,
        @Pattern(regexp = "[0-9A-HJKMNP-TV-Z]{26}") String modelId,
        AiCostBasis costBasis,
        Boolean succeeded) {

    public AiUsagePageQuery {
        if (pageSize == null) {
            pageSize = PageQuery.DEFAULT_PAGE_SIZE;
        }
    }

    public int offset() {
        return (pageNo - 1) * pageSize;
    }
}
