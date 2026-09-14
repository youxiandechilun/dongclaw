package com.dongclaw.backend.common.api;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record PageQuery(
        @NotNull(message = "页码不能为空")
        @Min(value = 1, message = "页码从 1 开始")
        Integer pageNo,
        @Min(value = 1, message = "每页条数至少 1")
        @Max(value = 100, message = "每页条数最多 100")
        Integer pageSize,
        String sortBy,
        SortDirection sortDirection) {

    public static final int DEFAULT_PAGE_SIZE = 20;
    public static final int MAX_PAGE_SIZE = 100;

    public PageQuery {
        if (pageSize == null) {
            pageSize = DEFAULT_PAGE_SIZE;
        }
    }

    public int offset() {
        return (pageNo - 1) * pageSize;
    }
}
