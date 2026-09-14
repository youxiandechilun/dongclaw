package com.dongclaw.backend.module.message.model.exception;

import com.dongclaw.backend.common.error.BusinessException;

public class VerificationCodeException extends BusinessException {

    public VerificationCodeException(String code, String message) {
        super(code, message);
    }
}
