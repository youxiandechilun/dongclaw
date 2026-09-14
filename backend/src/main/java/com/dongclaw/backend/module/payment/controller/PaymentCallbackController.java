package com.dongclaw.backend.module.payment.controller;

import com.dongclaw.backend.module.payment.model.callback.AlipayCallbackRequest;
import com.dongclaw.backend.module.payment.model.callback.ProviderCallbackResult;
import com.dongclaw.backend.module.payment.service.PaymentCallbackService;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Validated
@RestController
@RequestMapping("/api/payment/v1/callbacks")
public class PaymentCallbackController {

    private static final String PUBLIC_ID_PATTERN = "[0-9A-HJKMNP-TV-Z]{26}";

    private final PaymentCallbackService callbackService;

    public PaymentCallbackController(PaymentCallbackService callbackService) {
        this.callbackService = callbackService;
    }

    @PostMapping(
            value = "/wechat/{configurationId}",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<WechatCallbackResponse> wechat(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String configurationId,
            @RequestHeader(value = "Wechatpay-Timestamp", required = false) String timestamp,
            @RequestHeader(value = "Wechatpay-Nonce", required = false) String nonce,
            @RequestHeader(value = "Wechatpay-Signature", required = false) String signature,
            @RequestBody String body) {
        final ProviderCallbackResult result = callbackService.handleWechat(
                configurationId, timestamp, nonce, signature, body);
        final WechatCallbackResponse response = result.success()
                ? new WechatCallbackResponse("SUCCESS", "成功")
                : new WechatCallbackResponse("FAIL", result.message());
        return ResponseEntity.status(result.success() ? HttpStatus.OK : HttpStatus.BAD_REQUEST)
                .body(response);
    }

    @PostMapping(
            value = "/alipay/{configurationId}",
            consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE,
            produces = MediaType.TEXT_PLAIN_VALUE)
    public ResponseEntity<String> alipay(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String configurationId,
            @RequestBody String body) {
        final AlipayCallbackRequest request;
        try {
            request = parseAlipay(body);
        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest().body("failure");
        }
        final ProviderCallbackResult result = callbackService.handleAlipay(
                configurationId, request, body);
        return ResponseEntity.status(result.success() ? HttpStatus.OK : HttpStatus.BAD_REQUEST)
                .body(result.success() ? "success" : "failure");
    }

    private AlipayCallbackRequest parseAlipay(String body) {
        final List<AlipayCallbackRequest.SignedParameter> parameters = new ArrayList<>();
        final Set<String> names = new HashSet<>();
        boolean duplicated = false;
        for (String part : body.split("&", -1)) {
            final int separator = part.indexOf('=');
            final String encodedName = separator < 0 ? part : part.substring(0, separator);
            final String encodedValue = separator < 0 ? "" : part.substring(separator + 1);
            final String name = URLDecoder.decode(encodedName, StandardCharsets.UTF_8);
            final String value = URLDecoder.decode(encodedValue, StandardCharsets.UTF_8);
            if (!names.add(name)) {
                duplicated = true;
            }
            parameters.add(new AlipayCallbackRequest.SignedParameter(name, value));
        }
        return new AlipayCallbackRequest(
                value(parameters, "notify_id"), value(parameters, "notify_type"),
                value(parameters, "app_id"), value(parameters, "sign_type"),
                value(parameters, "sign"), value(parameters, "trade_no"),
                value(parameters, "out_trade_no"), value(parameters, "trade_status"),
                value(parameters, "total_amount"), value(parameters, "gmt_payment"),
                parameters, duplicated);
    }

    private String value(List<AlipayCallbackRequest.SignedParameter> parameters, String name) {
        return parameters.stream()
                .filter(parameter -> name.equals(parameter.name()))
                .map(AlipayCallbackRequest.SignedParameter::value)
                .findFirst()
                .orElse(null);
    }

    public record WechatCallbackResponse(String code, String message) {
    }
}
