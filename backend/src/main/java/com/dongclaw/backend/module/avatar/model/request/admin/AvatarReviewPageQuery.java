package com.dongclaw.backend.module.avatar.model.request.admin;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.module.avatar.model.enums.AvatarReviewStatus;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record AvatarReviewPageQuery(
        @NotNull @Min(1) Integer pageNo,
        @Min(1) @Max(100) Integer pageSize,
        AvatarReviewStatus status) {

    public AvatarReviewPageQuery {
        if (pageSize == null) {
            pageSize = PageQuery.DEFAULT_PAGE_SIZE;
        }
    }

    public int offset() {
        return (pageNo - 1) * pageSize;
    }
}
