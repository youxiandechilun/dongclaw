package com.dongclaw.backend.module.point.model.request;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.module.point.model.response.ClientPointFlowType;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.OffsetDateTime;

public record ClientPointFlowQuery(
        @NotNull @Min(1) Integer pageNo,
        @Min(1) @Max(100) Integer pageSize,
        ClientPointFlowType type,
        OffsetDateTime createdFrom,
        OffsetDateTime createdTo,
        long userId) {

    public ClientPointFlowQuery {
        if (pageSize == null) {
            pageSize = PageQuery.DEFAULT_PAGE_SIZE;
        }
    }

    public int offset() {
        return (pageNo - 1) * pageSize;
    }
}
