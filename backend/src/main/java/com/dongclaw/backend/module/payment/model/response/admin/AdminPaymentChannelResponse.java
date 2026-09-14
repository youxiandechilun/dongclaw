package com.dongclaw.backend.module.payment.model.response.admin;

import com.dongclaw.backend.module.payment.model.configuration.PaymentChannelCode;
import com.dongclaw.backend.module.payment.model.configuration.PaymentConfigurationStatus;
import com.dongclaw.backend.module.payment.model.configuration.PaymentEnvironment;

import java.time.OffsetDateTime;

public record AdminPaymentChannelResponse(
        PaymentChannelCode channelCode,
        PaymentEnvironment environment,
        PaymentConfigurationStatus configurationStatus,
        boolean createOrderEnabled,
        boolean refundEnabled,
        OffsetDateTime lastValidatedAt,
        OffsetDateTime lastPaymentAt,
        OffsetDateTime lastCallbackAt,
        String todayOrders,
        String successRate,
        OffsetDateTime certificateExpiresAt,
        String activeVersion) {
}
