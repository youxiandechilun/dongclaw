package com.dongclaw.backend.module.point.model.request;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.module.point.model.response.ClientPointFlowType;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.OffsetDateTime;

/** 客户端可提交的积分明细筛选条件，不允许包含用户标识。 */
public record ClientPointFlowFilter(
        @NotNull @Min(1) Integer pageNo,
        @Min(1) @Max(100) Integer pageSize,
        ClientPointFlowType type,
        OffsetDateTime createdFrom,
        OffsetDateTime createdTo) {

    public ClientPointFlowFilter {
        if (pageSize == null) {
            pageSize = PageQuery.DEFAULT_PAGE_SIZE;
        }
    }
}
