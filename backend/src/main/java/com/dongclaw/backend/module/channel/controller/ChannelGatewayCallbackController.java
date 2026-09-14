package com.dongclaw.backend.module.channel.controller;

import com.dongclaw.backend.common.api.ApiResponse;
import com.dongclaw.backend.module.channel.model.request.ClientChannelRequests;
import com.dongclaw.backend.module.channel.model.response.ChannelResponses;
import com.dongclaw.backend.module.channel.service.callback.ChannelBindingCallbackService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/channel-gateway/v1/callbacks")
public class ChannelGatewayCallbackController {

    private final ChannelBindingCallbackService callbackService;

    public ChannelGatewayCallbackController(ChannelBindingCallbackService callbackService) {
        this.callbackService = callbackService;
    }

    @PostMapping("/binding-scans")
    public ApiResponse<ChannelResponses.CallbackAcknowledgement> bindingScanned(
            @Valid @RequestBody ClientChannelRequests.BindingScanCallback request,
            @RequestHeader("X-Channel-Timestamp") @NotBlank @Pattern(regexp = "[0-9]{10}")
            String timestamp,
            @RequestHeader("X-Channel-Signature") @NotBlank
            @Pattern(regexp = "[0-9a-f]{64}") String signature) {
        return ApiResponse.success(callbackService.scanned(request, timestamp, signature));
    }
}
