package com.dongclaw.backend.module.ai.service.billing;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.module.ai.model.billing.PointBillingCalculation;
import com.dongclaw.backend.module.ai.model.billing.PointBillingRuleRecord;
import com.dongclaw.backend.module.ai.model.billing.PointBillingUsage;
import com.dongclaw.backend.module.ai.model.connection.AiConfigurationStatus;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PointBillingFormulaServiceTest {

    private final PointBillingFormulaService service = new PointBillingFormulaService();

    @Test
    void shouldRoundUnitUsageUpAndAddMediaCharges() {
        final PointBillingCalculation result = service.calculateSuccessful(
                rule(100, 5, 1_000L, 500L, 20L, 3L, 200, 4),
                new PointBillingUsage(1_001, 501, 2, 10));

        assertThat(result.settledPoints()).isEqualTo(79);
        assertThat(result.capped()).isFalse();
    }

    @Test
    void shouldCapSuccessfulSettlementAtConfiguredMaximum() {
        final PointBillingCalculation result = service.calculateSuccessful(
                rule(40, 5, 1L, null, null, null, 50, 2),
                new PointBillingUsage(100, 0, 0, 0));

        assertThat(result.settledPoints()).isEqualTo(50);
        assertThat(result.capped()).isTrue();
    }

    @Test
    void shouldUseFailureChargeWithoutUsageEstimation() {
        final PointBillingCalculation result = service.calculateFailed(
                rule(40, 5, null, null, null, null, 100, 7));

        assertThat(result.settledPoints()).isEqualTo(7);
        assertThat(result.capped()).isFalse();
    }

    @Test
    void shouldRejectUsageWithoutConfiguredConversion() {
        assertThatThrownBy(() -> service.calculateSuccessful(
                rule(40, 5, null, null, null, null, 100, 7),
                new PointBillingUsage(1, 0, 0, 0)))
                .isInstanceOfSatisfying(BusinessException.class,
                        exception -> assertThat(exception.code())
                                .isEqualTo(BusinessCode.POINT_BILLING_RULE_INVALID));
    }

    @Test
    void shouldRejectNegativeUsageAtStrongTypeBoundary() {
        assertThatThrownBy(() -> new PointBillingUsage(-1, 0, 0, 0))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private PointBillingRuleRecord rule(
            long reserved,
            long base,
            Long inputUnitsPerPoint,
            Long outputUnitsPerPoint,
            Long imagePoints,
            Long videoSecondPoints,
            long maximum,
            long failure) {
        return new PointBillingRuleRecord(
                1L, "rule_test", "TEXT_STANDARD", "文本标准积分规则", "GENERAL_TEXT", 1L,
                AiConfigurationStatus.ACTIVE, reserved, base, inputUnitsPerPoint,
                outputUnitsPerPoint, imagePoints, videoSecondPoints, maximum, failure,
                null, 1L, 0L, null, null);
    }
}
