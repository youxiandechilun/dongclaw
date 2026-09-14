package com.dongclaw.backend.module.payment.model.callback;

public record ProviderCallbackResult(boolean success, String code, String message) {

    public static ProviderCallbackResult accepted(String code, String message) {
        return new ProviderCallbackResult(true, code, message);
    }

    public static ProviderCallbackResult rejected(String code, String message) {
        return new ProviderCallbackResult(false, code, message);
    }
}
