package com.dongclaw.backend.common.api;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.web.RequestContext;

import java.util.List;
import java.util.Objects;

public record ApiResponse<T>(
        String code,
        String message,
        T data,
        List<ApiFieldError> errors,
        String requestId,
        String timestamp) {

    public ApiResponse {
        errors = List.copyOf(Objects.requireNonNull(errors, "errors 不能为空"));
    }

    public static <T> ApiResponse<T> success(T data) {
        return new ApiResponse<>(
                BusinessCode.COMMON_SUCCESS,
                "请求成功",
                data,
                List.of(),
                RequestContext.requestId(),
                RequestContext.timestamp());
    }

    public static <T> ApiResponse<T> failure(String code, String message, List<ApiFieldError> errors) {
        return new ApiResponse<>(
                code,
                message,
                null,
                errors,
                RequestContext.requestId(),
                RequestContext.timestamp());
    }
}
