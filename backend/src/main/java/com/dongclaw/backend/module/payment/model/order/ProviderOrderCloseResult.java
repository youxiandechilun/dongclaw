package com.dongclaw.backend.module.payment.model.order;

public record ProviderOrderCloseResult(boolean closed, String resultCode, String resultMessage) {
}
