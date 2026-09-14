package com.dongclaw.backend.module.message.controller;

import com.dongclaw.backend.common.api.ApiResponse;
import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.common.web.ClientIpResolver;
import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.module.message.model.request.MessageConfigurationCreateRequest;
import com.dongclaw.backend.module.message.model.request.MessageConfigurationUpdateRequest;
import com.dongclaw.backend.module.message.model.request.MessageTestSendRequest;
import com.dongclaw.backend.module.message.model.response.MessageConfigurationResponse;
import com.dongclaw.backend.module.message.model.response.MessageTestSendResponse;
import com.dongclaw.backend.module.message.service.MessageConfigurationService;
import com.dongclaw.backend.module.message.service.MessageQueryService;
import com.dongclaw.backend.module.message.service.MessageTestSendService;
import com.dongclaw.backend.module.message.service.MessageValidationService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/admin/v1/message-provider-configurations")
public class MessageConfigurationController {

    private static final String PUBLIC_ID_PATTERN = "[0-9A-HJKMNP-TV-Z]{26}";

    private final MessageQueryService messageQueryService;
    private final MessageConfigurationService messageConfigurationService;
    private final MessageValidationService messageValidationService;
    private final MessageTestSendService messageTestSendService;

    public MessageConfigurationController(
            MessageQueryService messageQueryService,
            MessageConfigurationService messageConfigurationService,
            MessageValidationService messageValidationService,
            MessageTestSendService messageTestSendService) {
        this.messageQueryService = messageQueryService;
        this.messageConfigurationService = messageConfigurationService;
        this.messageValidationService = messageValidationService;
        this.messageTestSendService = messageTestSendService;
    }

    @GetMapping
    public ApiResponse<PageResult<MessageConfigurationResponse>> page(@Valid PageQuery query) {
        return ApiResponse.success(messageQueryService.pageConfigurations(query));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<MessageConfigurationResponse>> create(
            @Valid @RequestBody MessageConfigurationCreateRequest request,
            HttpServletRequest servletRequest) {
        final MessageConfigurationResponse response = messageConfigurationService.create(
                request,
                RequestContext.administrator(),
                ClientIpResolver.resolve(servletRequest));
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(response));
    }

    @GetMapping("/{configurationId}")
    public ApiResponse<MessageConfigurationResponse> detail(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String configurationId) {
        return ApiResponse.success(messageQueryService.configuration(configurationId));
    }

    @PatchMapping("/{configurationId}")
    public ApiResponse<MessageConfigurationResponse> update(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String configurationId,
            @Valid @RequestBody MessageConfigurationUpdateRequest request,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(messageConfigurationService.update(
                configurationId,
                request,
                RequestContext.administrator(),
                ClientIpResolver.resolve(servletRequest)));
    }

    @PostMapping("/{configurationId}/validate")
    public ApiResponse<MessageConfigurationResponse> validateConfiguration(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String configurationId,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(messageValidationService.validate(
                configurationId,
                RequestContext.administrator(),
                ClientIpResolver.resolve(servletRequest)));
    }

    @PostMapping("/{configurationId}/publish")
    public ApiResponse<MessageConfigurationResponse> publish(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String configurationId,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(messageConfigurationService.publish(
                configurationId,
                RequestContext.administrator(),
                ClientIpResolver.resolve(servletRequest)));
    }

    @PostMapping("/{configurationId}/disable")
    public ApiResponse<MessageConfigurationResponse> disable(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String configurationId,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(messageConfigurationService.disable(
                configurationId,
                RequestContext.administrator(),
                ClientIpResolver.resolve(servletRequest)));
    }

    @PostMapping("/{configurationId}/test-sends")
    public ApiResponse<MessageTestSendResponse> testSend(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String configurationId,
            @Valid @RequestBody MessageTestSendRequest request,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(messageTestSendService.send(
                configurationId,
                request,
                RequestContext.administrator(),
                ClientIpResolver.resolve(servletRequest)));
    }
}
