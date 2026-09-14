package com.dongclaw.backend.module.system.controller;

import com.dongclaw.backend.common.api.ApiResponse;
import com.dongclaw.backend.common.web.ClientIpResolver;
import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.module.system.model.SystemMetadataModels;
import com.dongclaw.backend.module.system.service.SystemMetadataService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin/v1/system")
public class AdminSystemMetadataController {

    private final SystemMetadataService metadataService;

    public AdminSystemMetadataController(SystemMetadataService metadataService) {
        this.metadataService = metadataService;
    }

    @GetMapping("/capabilities")
    public ApiResponse<List<SystemMetadataModels.Capability>> capabilities() {
        return ApiResponse.success(metadataService.capabilities());
    }

    @GetMapping("/dictionaries")
    public ApiResponse<List<SystemMetadataModels.Dictionary>> dictionaries() {
        return ApiResponse.success(metadataService.dictionaries());
    }

    @GetMapping("/settings")
    public ApiResponse<List<SystemMetadataModels.Setting>> settings() {
        return ApiResponse.success(metadataService.settings());
    }

    @PatchMapping("/settings")
    public ApiResponse<List<SystemMetadataModels.Setting>> updateSettings(
            @Valid @RequestBody SystemMetadataModels.UpdateSettings request,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(metadataService.updateSettings(
                request, RequestContext.administrator(),
                ClientIpResolver.resolve(servletRequest)));
    }
}
