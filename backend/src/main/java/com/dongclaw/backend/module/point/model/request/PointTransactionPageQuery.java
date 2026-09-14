package com.dongclaw.backend.module.point.model.request;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.api.SortDirection;
import com.dongclaw.backend.module.point.model.enums.PointTransactionSource;
import com.dongclaw.backend.module.point.model.enums.PointTransactionType;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record PointTransactionPageQuery(
        @NotNull(message = "页码不能为空")
        @Min(value = 1, message = "页码从 1 开始")
        Integer pageNo,
        @Min(value = 1, message = "每页条数至少 1")
        @Max(value = 100, message = "每页条数最多 100")
        Integer pageSize,
        @Pattern(regexp = "[0-9A-HJKMNP-TV-Z]{26}", message = "用户编号格式错误")
        String userId,
        PointTransactionType type,
        PointTransactionSource source,
        String sortBy,
        SortDirection sortDirection) {

    public PointTransactionPageQuery {
        if (pageSize == null) {
            pageSize = PageQuery.DEFAULT_PAGE_SIZE;
        }
    }

    public int offset() {
        return (pageNo - 1) * pageSize;
    }
}
