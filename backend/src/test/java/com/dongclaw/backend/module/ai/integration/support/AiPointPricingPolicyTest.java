package com.dongclaw.backend.module.ai.integration.support;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AiPointPricingPolicyTest {

    private final AiPointPricingPolicy policy = new AiPointPricingPolicy();

    @Test
    void shouldApplyOneYuanOneHundredPointsAndSixtyPercentMargin() {
        assertThat(policy.unitsPerPoint(300)).isEqualTo(1_333);
        assertThat(policy.unitsPerPoint(1_500)).isEqualTo(266);
        assertThat(policy.points(60, 1)).isEqualTo(150);
        assertThat(policy.points(374, 10)).isEqualTo(9_350);
    }
}
