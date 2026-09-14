package com.dongclaw.backend.common.error;

import org.springframework.http.HttpStatus;

import java.util.Objects;

public class BusinessException extends RuntimeException {

    private final String code;
    private final HttpStatus httpStatus;

    public BusinessException(String code, String message) {
        super(Objects.requireNonNull(message, "message 不能为空"));
        this.code = Objects.requireNonNull(code, "code 不能为空");
        this.httpStatus = BusinessCode.httpStatus(code);
    }

    public String code() {
        return code;
    }

    public HttpStatus httpStatus() {
        return httpStatus;
    }
}
