package com.dongclaw.backend.module.channel.controller;

import com.dongclaw.backend.common.api.ApiResponse;
import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.common.web.ClientIpResolver;
import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.module.channel.model.request.AdminChannelRequests;
import com.dongclaw.backend.module.channel.model.response.ChannelResponses;
import com.dongclaw.backend.module.channel.service.admin.AdminChannelQueryService;
import com.dongclaw.backend.module.channel.service.admin.AdminChannelService;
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
@RequestMapping("/api/admin/v1/chat-channels")
public class AdminChannelController {

    private static final String PUBLIC_ID_PATTERN = "[0-9A-HJKMNP-TV-Z]{26}";

    private final AdminChannelQueryService queryService;
    private final AdminChannelService channelService;

    public AdminChannelController(
            AdminChannelQueryService queryService,
            AdminChannelService channelService) {
        this.queryService = queryService;
        this.channelService = channelService;
    }

    @GetMapping
    public ApiResponse<PageResult<ChannelResponses.AdminListItem>> page(
            @Valid PageQuery query) {
        return ApiResponse.success(queryService.page(query));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<ChannelResponses.AdminDetail>> create(
            @Valid @RequestBody AdminChannelRequests.Save request,
            HttpServletRequest servletRequest) {
        final ChannelResponses.AdminDetail response = channelService.create(
                request, RequestContext.administrator(), ClientIpResolver.resolve(servletRequest));
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(response));
    }

    @GetMapping("/{configurationId}")
    public ApiResponse<ChannelResponses.AdminDetail> detail(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String configurationId) {
        return ApiResponse.success(queryService.detail(configurationId));
    }

    @PatchMapping("/{configurationId}")
    public ApiResponse<ChannelResponses.AdminDetail> update(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String configurationId,
            @Valid @RequestBody AdminChannelRequests.Save request,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(channelService.update(
                configurationId, request, RequestContext.administrator(),
                ClientIpResolver.resolve(servletRequest)));
    }

    @PostMapping("/{configurationId}/validate")
    public ApiResponse<ChannelResponses.AdminDetail> validate(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String configurationId,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(channelService.validate(
                configurationId, RequestContext.administrator(),
                ClientIpResolver.resolve(servletRequest)));
    }

    @PostMapping("/{configurationId}/publish")
    public ApiResponse<ChannelResponses.AdminDetail> publish(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String configurationId,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(channelService.publish(
                configurationId, RequestContext.administrator(),
                ClientIpResolver.resolve(servletRequest)));
    }

    @PostMapping("/{configurationId}/disable")
    public ApiResponse<ChannelResponses.AdminDetail> disable(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String configurationId,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(channelService.disable(
                configurationId, RequestContext.administrator(),
                ClientIpResolver.resolve(servletRequest)));
    }

    @PostMapping("/{configurationId}/test-messages")
    public ApiResponse<ChannelResponses.TestMessage> testMessage(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String configurationId,
            @Valid @RequestBody AdminChannelRequests.TestMessage request,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(channelService.testMessage(
                configurationId, request, RequestContext.administrator(),
                ClientIpResolver.resolve(servletRequest)));
    }
}
