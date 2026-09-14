package com.dongclaw.backend.module.message.controller;

import com.dongclaw.backend.common.api.ApiResponse;
import com.dongclaw.backend.common.web.ClientIpResolver;
import com.dongclaw.backend.module.message.model.request.SendVerificationCodeRequest;
import com.dongclaw.backend.module.message.model.response.SendVerificationCodeResponse;
import com.dongclaw.backend.module.message.service.VerificationCodeService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/client/v1/auth/verification-codes")
public class VerificationCodeController {

    private final VerificationCodeService verificationCodeService;

    public VerificationCodeController(VerificationCodeService verificationCodeService) {
        this.verificationCodeService = verificationCodeService;
    }

    @PostMapping
    public ApiResponse<SendVerificationCodeResponse> send(
            @Valid @RequestBody SendVerificationCodeRequest request,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(verificationCodeService.send(
                request,
                ClientIpResolver.resolve(servletRequest)));
    }
}
