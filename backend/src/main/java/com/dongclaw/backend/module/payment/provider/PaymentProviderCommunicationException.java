package com.dongclaw.backend.module.payment.provider;

public class PaymentProviderCommunicationException extends RuntimeException {

    public PaymentProviderCommunicationException(String message) {
        super(message);
    }

    public PaymentProviderCommunicationException(String message, Throwable cause) {
        super(message, cause);
    }
}
