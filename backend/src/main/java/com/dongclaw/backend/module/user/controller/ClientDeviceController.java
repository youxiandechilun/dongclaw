package com.dongclaw.backend.module.user.controller;

import com.dongclaw.backend.common.api.ApiResponse;
import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.module.local.service.ClientLocalCapabilityService;
import com.dongclaw.backend.module.user.model.request.ClientDeviceRequests;
import com.dongclaw.backend.module.user.model.response.ClientDeviceResponses;
import com.dongclaw.backend.module.user.service.ClientDeviceBindingService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Validated
@RestController
@RequestMapping("/api/client/v1/devices")
public class ClientDeviceController {

    private final ClientDeviceBindingService bindingService;
    private final ClientLocalCapabilityService localCapabilityService;

    public ClientDeviceController(
            ClientDeviceBindingService bindingService,
            ClientLocalCapabilityService localCapabilityService) {
        this.bindingService = bindingService;
        this.localCapabilityService = localCapabilityService;
    }

    @GetMapping("/binding")
    public ApiResponse<ClientDeviceResponses.Binding> currentBinding() {
        return ApiResponse.success(bindingService.current(RequestContext.user()));
    }

    @PostMapping("/binding")
    public ResponseEntity<ApiResponse<ClientDeviceResponses.Binding>> bind(
            @Valid @RequestBody ClientDeviceRequests.Bind request,
            @RequestHeader("Idempotency-Key") @NotBlank @Size(max = 128) String key) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                bindingService.bind(RequestContext.user(), request, key)));
    }

    @PostMapping("/binding/unbind")
    public ApiResponse<Void> unbind(
            @Valid @RequestBody ClientDeviceRequests.Unbind request,
            @RequestHeader("Idempotency-Key") @NotBlank @Size(max = 128) String key) {
        bindingService.unbind(RequestContext.user(), request, key);
        return ApiResponse.success(null);
    }

    @GetMapping("/binding/conflict")
    public ApiResponse<ClientDeviceResponses.Conflict> conflict() {
        return ApiResponse.success(bindingService.conflict(RequestContext.user()));
    }

    @GetMapping("/binding/authorization-check")
    public ApiResponse<ClientDeviceResponses.AuthorizationCheck> authorizationCheck(
            @RequestParam @NotBlank @Size(min = 16, max = 512) String deviceFingerprint) {
        return ApiResponse.success(bindingService.authorizationCheck(
                RequestContext.user(), deviceFingerprint));
    }

    @GetMapping("/login-records")
    public ApiResponse<List<ClientDeviceResponses.LoginDevice>> loginRecords() {
        return ApiResponse.success(bindingService.loginDevices(RequestContext.user()));
    }

    @GetMapping("/storage")
    public ApiResponse<Void> storage() {
        throw localCapabilityService.localFileUnavailable();
    }
}
