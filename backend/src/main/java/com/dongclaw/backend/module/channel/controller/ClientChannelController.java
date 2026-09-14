package com.dongclaw.backend.module.channel.controller;

import com.dongclaw.backend.common.api.ApiResponse;
import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.module.channel.model.request.ClientChannelRequests;
import com.dongclaw.backend.module.channel.model.response.ChannelResponses;
import com.dongclaw.backend.module.channel.service.client.ClientChannelBindingService;
import com.dongclaw.backend.module.channel.service.client.ClientPresenceService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/client/v1/chat-channels")
public class ClientChannelController {

    private static final String PUBLIC_ID_PATTERN = "[0-9A-HJKMNP-TV-Z]{26}";

    private final ClientChannelBindingService bindingService;
    private final ClientPresenceService presenceService;

    public ClientChannelController(
            ClientChannelBindingService bindingService,
            ClientPresenceService presenceService) {
        this.bindingService = bindingService;
        this.presenceService = presenceService;
    }

    @GetMapping
    public ApiResponse<ChannelResponses.Overview> overview() {
        return ApiResponse.success(bindingService.overview(RequestContext.user()));
    }

    @PostMapping("/binding-sessions")
    public ResponseEntity<ApiResponse<ChannelResponses.BindingQr>> createBinding(
            @Valid @RequestBody ClientChannelRequests.CreateBinding request,
            @RequestHeader("Idempotency-Key") @NotBlank @Size(max = 128) String idempotencyKey) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                bindingService.create(RequestContext.user(), request, idempotencyKey)));
    }

    @GetMapping("/binding-sessions/{sessionId}")
    public ApiResponse<ChannelResponses.BindingPoll> poll(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String sessionId) {
        return ApiResponse.success(bindingService.poll(RequestContext.user(), sessionId));
    }

    @PostMapping("/binding-sessions/{sessionId}/confirm")
    public ApiResponse<Void> confirm(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String sessionId,
            @Valid @RequestBody ClientChannelRequests.ConfirmBinding request) {
        bindingService.confirm(RequestContext.user(), sessionId, request);
        return ApiResponse.success(null);
    }

    @PostMapping("/{channelId}/unbind")
    public ApiResponse<Void> unbind(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String channelId,
            @Valid @RequestBody ClientChannelRequests.Unbind request) {
        if (!channelId.equals(request.channelId())) {
            throw new com.dongclaw.backend.common.error.BusinessException(
                    com.dongclaw.backend.common.error.BusinessCode.COMMON_VALIDATION_FAILED,
                    "路径渠道编号与请求体不一致");
        }
        bindingService.unbind(RequestContext.user(), channelId);
        return ApiResponse.success(null);
    }

    @PostMapping("/presence-sessions")
    public ResponseEntity<ApiResponse<ChannelResponses.Presence>> connect(
            @Valid @RequestBody ClientChannelRequests.Presence request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
                presenceService.connect(RequestContext.user(), request)));
    }

    @PatchMapping("/presence-sessions/{sessionId}")
    public ApiResponse<ChannelResponses.Presence> heartbeat(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String sessionId,
            @RequestHeader("X-Connection-Token") @NotBlank @Size(max = 128) String token,
            @Valid @RequestBody ClientChannelRequests.PresenceHeartbeat request) {
        return ApiResponse.success(presenceService.heartbeat(
                RequestContext.user(), sessionId, token, request));
    }

    @DeleteMapping("/presence-sessions/{sessionId}")
    public ApiResponse<Void> disconnect(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String sessionId,
            @RequestHeader("X-Connection-Token") @NotBlank @Size(max = 128) String token) {
        presenceService.disconnect(RequestContext.user(), sessionId, token);
        return ApiResponse.success(null);
    }
}
