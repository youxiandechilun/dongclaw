package com.dongclaw.backend.module.payment.model.order;

public enum RechargeOrderStatus {
    PENDING,
    PAYING,
    PAID,
    CREDITED,
    PAYMENT_FAILED,
    CLOSED,
    REFUNDING,
    REFUNDED,
    CALLBACK_ERROR
}
