package com.dongclaw.backend.module.security.model.request;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.api.SortDirection;
import com.dongclaw.backend.module.security.model.enums.SecurityCredentialPurpose;
import com.dongclaw.backend.module.security.model.enums.SecurityCredentialStatus;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record SecurityCredentialPageQuery(
        @NotNull(message = "页码不能为空")
        @Min(value = 1, message = "页码从 1 开始")
        Integer pageNo,
        @Min(value = 1, message = "每页条数至少 1")
        @Max(value = 100, message = "每页条数最多 100")
        Integer pageSize,
        SecurityCredentialPurpose purpose,
        SecurityCredentialStatus status,
        String sortBy,
        SortDirection sortDirection) {

    public SecurityCredentialPageQuery {
        if (pageSize == null) {
            pageSize = PageQuery.DEFAULT_PAGE_SIZE;
        }
    }

    public int offset() {
        return (pageNo - 1) * pageSize;
    }
}
