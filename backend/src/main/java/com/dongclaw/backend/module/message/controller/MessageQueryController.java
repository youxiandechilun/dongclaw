package com.dongclaw.backend.module.message.controller;

import com.dongclaw.backend.common.api.ApiResponse;
import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.module.message.model.response.MessageDeliveryResponse;
import com.dongclaw.backend.module.message.model.response.MessageProviderResponse;
import com.dongclaw.backend.module.message.model.response.MessageTemplateResponse;
import com.dongclaw.backend.module.message.service.MessageQueryService;
import jakarta.validation.Valid;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/admin/v1")
public class MessageQueryController {

    private final MessageQueryService messageQueryService;

    public MessageQueryController(MessageQueryService messageQueryService) {
        this.messageQueryService = messageQueryService;
    }

    @GetMapping("/message-providers")
    public ApiResponse<PageResult<MessageProviderResponse>> providers(@Valid PageQuery query) {
        return ApiResponse.success(messageQueryService.pageProviders(query));
    }

    @GetMapping("/message-templates")
    public ApiResponse<PageResult<MessageTemplateResponse>> templates(@Valid PageQuery query) {
        return ApiResponse.success(messageQueryService.pageTemplates(query));
    }

    @GetMapping("/message-deliveries")
    public ApiResponse<PageResult<MessageDeliveryResponse>> deliveries(@Valid PageQuery query) {
        return ApiResponse.success(messageQueryService.pageDeliveries(query));
    }
}
