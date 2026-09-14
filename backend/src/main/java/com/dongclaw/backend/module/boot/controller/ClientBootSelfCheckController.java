package com.dongclaw.backend.module.boot.controller;

import com.dongclaw.backend.common.api.ApiResponse;
import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.module.boot.model.BootSelfCheckModels;
import com.dongclaw.backend.module.boot.service.BootSelfCheckService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/client/v1/boot")
public class ClientBootSelfCheckController {

    private final BootSelfCheckService selfCheckService;

    public ClientBootSelfCheckController(BootSelfCheckService selfCheckService) {
        this.selfCheckService = selfCheckService;
    }

    @PostMapping("/self-check")
    public ApiResponse<BootSelfCheckModels.Report> check(
            @Valid @RequestBody BootSelfCheckModels.Request request) {
        return ApiResponse.success(selfCheckService.check(RequestContext.userOrNull(), request));
    }
}
