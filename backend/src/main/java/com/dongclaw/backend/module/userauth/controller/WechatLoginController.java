package com.dongclaw.backend.module.userauth.controller;

import com.dongclaw.backend.common.api.ApiResponse;
import com.dongclaw.backend.common.web.ClientIpResolver;
import com.dongclaw.backend.module.userauth.model.wechat.WechatLoginModels;
import com.dongclaw.backend.module.userauth.service.WechatLoginCompletionService;
import com.dongclaw.backend.module.userauth.service.WechatLoginService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/client/v1/auth/login/wechat")
public class WechatLoginController {

    private static final String SUCCESS_PAGE = """
            <!doctype html>
            <html lang="zh-CN"><head><meta charset="UTF-8"><title>微信授权完成</title></head>
            <body><main><h1>授权已完成</h1><p>可以返回 dongclaw 客户端继续登录。</p></main></body></html>
            """;

    private final WechatLoginService wechatLoginService;
    private final WechatLoginCompletionService completionService;

    public WechatLoginController(
            WechatLoginService wechatLoginService,
            WechatLoginCompletionService completionService) {
        this.wechatLoginService = wechatLoginService;
        this.completionService = completionService;
    }

    @PostMapping("/qr-codes")
    public ApiResponse<WechatLoginModels.QrCode> create(
            @Valid @RequestBody(required = false) WechatLoginModels.CreateRequest request,
            HttpServletRequest servletRequest) {
        final WechatLoginModels.CreateRequest effectiveRequest = request == null
                ? new WechatLoginModels.CreateRequest(null) : request;
        return ApiResponse.success(wechatLoginService.create(
                effectiveRequest, ClientIpResolver.resolve(servletRequest)));
    }

    @GetMapping("/qr-codes/{qrCodeId}")
    public ApiResponse<WechatLoginModels.Poll> poll(
            @PathVariable String qrCodeId,
            HttpServletRequest servletRequest) {
        return ApiResponse.success(completionService.poll(
                qrCodeId, ClientIpResolver.resolve(servletRequest)));
    }

    @GetMapping(value = "/callback", produces = MediaType.TEXT_HTML_VALUE)
    public String callback(
            @RequestParam String code,
            @RequestParam String state) {
        wechatLoginService.callback(code, state);
        return SUCCESS_PAGE;
    }
}
