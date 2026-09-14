package com.dongclaw.backend.module.payment.model.request.reconciliation;

import com.dongclaw.backend.module.payment.model.configuration.PaymentChannelCode;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;

import java.time.LocalDate;

public record CreateReconciliationRequest(
        @NotNull PaymentChannelCode channelCode,
        @NotNull @PastOrPresent LocalDate date) {
}
