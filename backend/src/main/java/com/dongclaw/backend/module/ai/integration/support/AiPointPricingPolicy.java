package com.dongclaw.backend.module.ai.integration.support;

import org.springframework.stereotype.Component;

@Component
public class AiPointPricingPolicy {

    public long unitsPerPoint(long costMinorPerMillion) {
        if (costMinorPerMillion <= 0) {
            throw new IllegalArgumentException("模型成本必须大于零");
        }
        return Math.max(1, 2_000_000L / Math.multiplyExact(costMinorPerMillion, 5));
    }

    public long points(long costMinorPerUnit, int units) {
        if (costMinorPerUnit <= 0 || units <= 0) {
            throw new IllegalArgumentException("模型成本和计费数量必须大于零");
        }
        final long numerator = Math.multiplyExact(
                Math.multiplyExact(costMinorPerUnit, units), 5);
        return Math.max(1, Math.addExact(numerator, 1) / 2);
    }
}
