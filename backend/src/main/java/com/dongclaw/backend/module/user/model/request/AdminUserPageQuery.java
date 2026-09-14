package com.dongclaw.backend.module.user.model.request;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.api.SortDirection;
import com.dongclaw.backend.module.user.model.enums.UserStatus;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record AdminUserPageQuery(
        @NotNull(message = "页码不能为空")
        @Min(value = 1, message = "页码从 1 开始")
        Integer pageNo,
        @Min(value = 1, message = "每页条数至少 1")
        @Max(value = 100, message = "每页条数最多 100")
        Integer pageSize,
        @Size(max = 64, message = "关键词最长 64 个字符")
        String keyword,
        UserStatus status,
        String sortBy,
        SortDirection sortDirection) {

    public AdminUserPageQuery {
        if (pageSize == null) {
            pageSize = PageQuery.DEFAULT_PAGE_SIZE;
        }
        keyword = keyword == null || keyword.isBlank() ? null : keyword.strip();
    }

    public int offset() {
        return (pageNo - 1) * pageSize;
    }

    public String keywordPattern() {
        return keyword == null ? null : "%" + keyword + "%";
    }
}
