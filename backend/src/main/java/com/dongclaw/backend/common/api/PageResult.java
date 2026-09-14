package com.dongclaw.backend.common.api;

import java.util.List;
import java.util.Objects;

public record PageResult<T>(
        List<T> items,
        int pageNo,
        int pageSize,
        String total,
        int totalPages) {

    public PageResult {
        items = List.copyOf(Objects.requireNonNull(items, "items 不能为空"));
    }

    public static <T> PageResult<T> of(List<T> items, int pageNo, int pageSize, long total) {
        validatePaging(pageNo, pageSize, total);
        final long totalPages = total / pageSize + (total % pageSize == 0 ? 0 : 1);
        return new PageResult<>(items, pageNo, pageSize, Long.toString(total), Math.toIntExact(totalPages));
    }

    public static <T> PageResult<T> empty(int pageNo, int pageSize) {
        validatePaging(pageNo, pageSize, 0);
        return new PageResult<>(List.of(), pageNo, pageSize, "0", 0);
    }

    private static void validatePaging(int pageNo, int pageSize, long total) {
        if (pageNo < 1) {
            throw new IllegalArgumentException("pageNo 必须大于等于 1");
        }
        if (pageSize < 1 || pageSize > PageQuery.MAX_PAGE_SIZE) {
            throw new IllegalArgumentException("pageSize 必须在 1 到 100 之间");
        }
        if (total < 0) {
            throw new IllegalArgumentException("total 不能为负数");
        }
    }
}
