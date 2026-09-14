package com.dongclaw.backend.module.payment.model.callback;

import java.util.List;

public record AlipayCallbackRequest(
        String notifyId,
        String notifyType,
        String appId,
        String signType,
        String sign,
        String tradeNumber,
        String merchantOrderNumber,
        String tradeStatus,
        String totalAmount,
        String paidAt,
        List<SignedParameter> signedParameters,
        boolean duplicatedParameter) {

    public AlipayCallbackRequest {
        signedParameters = List.copyOf(signedParameters);
    }

    public record SignedParameter(String name, String value) {
    }
}
