package com.dongclaw.backend.module.payment.model.request;

import com.dongclaw.backend.common.api.PageQuery;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record PaymentAdminPageQuery(
        @NotNull @Min(1) Integer pageNo,
        @Min(1) @Max(100) Integer pageSize,
        @Size(max = 128) String keyword) {

    public PaymentAdminPageQuery {
        if (pageSize == null) {
            pageSize = PageQuery.DEFAULT_PAGE_SIZE;
        }
        if (keyword != null) {
            keyword = keyword.strip();
        }
    }

    public int offset() {
        return (pageNo - 1) * pageSize;
    }
}
