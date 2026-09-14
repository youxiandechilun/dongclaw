package com.dongclaw.backend.module.point.controller;

import com.dongclaw.backend.common.api.ApiResponse;
import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.common.web.ClientIpResolver;
import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.module.point.model.GiftRuleModels;
import com.dongclaw.backend.module.point.service.GiftRuleService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/admin/v1/gift-rules")
public class GiftRuleController {
    private static final String ID = "[0-9A-HJKMNP-TV-Z]{26}";
    private final GiftRuleService service;

    public GiftRuleController(GiftRuleService service) {
        this.service = service;
    }

    @GetMapping
    public ApiResponse<PageResult<GiftRuleModels.Response>> page(@Valid PageQuery query) {
        return ApiResponse.success(service.page(query));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<GiftRuleModels.Response>> create(
            @Valid @RequestBody GiftRuleModels.Create request, HttpServletRequest servletRequest) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(service.create(
                request, RequestContext.administrator(), ClientIpResolver.resolve(servletRequest))));
    }

    @PostMapping("/{ruleId}/publish")
    public ApiResponse<GiftRuleModels.Response> publish(
            @PathVariable @Pattern(regexp = ID) String ruleId, HttpServletRequest servletRequest) {
        return ApiResponse.success(service.publish(ruleId, RequestContext.administrator(),
                ClientIpResolver.resolve(servletRequest)));
    }
}
