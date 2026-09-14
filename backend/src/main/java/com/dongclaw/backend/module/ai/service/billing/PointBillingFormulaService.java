package com.dongclaw.backend.module.ai.service.billing;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.module.ai.model.billing.PointBillingCalculation;
import com.dongclaw.backend.module.ai.model.billing.PointBillingRuleRecord;
import com.dongclaw.backend.module.ai.model.billing.PointBillingUsage;
import org.springframework.stereotype.Service;

import java.math.BigInteger;

@Service
public class PointBillingFormulaService {

    public PointBillingCalculation calculateSuccessful(
            PointBillingRuleRecord rule,
            PointBillingUsage usage) {
        BigInteger total = BigInteger.valueOf(rule.basePoints());
        total = total.add(unitPoints(
                usage.inputUnits(), rule.inputUnitsPerPoint(), "输入计量"));
        total = total.add(unitPoints(
                usage.outputUnits(), rule.outputUnitsPerPoint(), "输出计量"));
        total = total.add(quantityPoints(
                usage.imageCount(), rule.imagePoints(), "图片计量"));
        total = total.add(quantityPoints(
                usage.videoSeconds(), rule.videoSecondPoints(), "视频计量"));
        final BigInteger maximum = BigInteger.valueOf(rule.maximumSettledPoints());
        final boolean capped = total.compareTo(maximum) > 0;
        return new PointBillingCalculation(
                capped ? rule.maximumSettledPoints() : total.longValueExact(), capped);
    }

    public PointBillingCalculation calculateFailed(PointBillingRuleRecord rule) {
        return new PointBillingCalculation(rule.failureChargePoints(), false);
    }

    private BigInteger unitPoints(long units, Long unitsPerPoint, String dimension) {
        if (units == 0) {
            return BigInteger.ZERO;
        }
        if (unitsPerPoint == null) {
            throw unsupported(dimension);
        }
        final BigInteger unitsValue = BigInteger.valueOf(units);
        final BigInteger divisor = BigInteger.valueOf(unitsPerPoint);
        return unitsValue.add(divisor).subtract(BigInteger.ONE).divide(divisor);
    }

    private BigInteger quantityPoints(long quantity, Long pointsPerItem, String dimension) {
        if (quantity == 0) {
            return BigInteger.ZERO;
        }
        if (pointsPerItem == null) {
            throw unsupported(dimension);
        }
        return BigInteger.valueOf(quantity).multiply(BigInteger.valueOf(pointsPerItem));
    }

    private BusinessException unsupported(String dimension) {
        return new BusinessException(BusinessCode.POINT_BILLING_RULE_INVALID,
                dimension + "存在用量，但当前积分规则未配置换算参数");
    }
}
