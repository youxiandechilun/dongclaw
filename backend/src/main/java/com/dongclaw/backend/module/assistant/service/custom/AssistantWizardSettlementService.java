package com.dongclaw.backend.module.assistant.service.custom;

import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.module.ai.mapper.PointBillingRuleMapper;
import com.dongclaw.backend.module.ai.model.billing.PointBillingRuleRecord;
import com.dongclaw.backend.module.assistant.mapper.AssistantWizardMapper;
import com.dongclaw.backend.module.assistant.model.custom.AssistantWizardSessionRecord;
import com.dongclaw.backend.module.assistant.model.custom.wizard.AssistantWizardRecords;
import com.dongclaw.backend.module.point.mapper.PointAccountMapper;
import com.dongclaw.backend.module.point.mapper.PointTransactionMapper;
import com.dongclaw.backend.module.point.model.enums.PointTransactionSource;
import com.dongclaw.backend.module.point.model.enums.PointTransactionType;
import com.dongclaw.backend.module.point.model.record.PointAccountRecord;
import com.dongclaw.backend.module.point.model.record.PointTransactionCreation;
import org.springframework.stereotype.Service;

@Service
public class AssistantWizardSettlementService {

    private final AssistantWizardMapper wizardMapper;
    private final PointBillingRuleMapper billingMapper;
    private final PointAccountMapper accountMapper;
    private final PointTransactionMapper transactionMapper;
    private final PublicIdGenerator publicIdGenerator;

    public AssistantWizardSettlementService(
            AssistantWizardMapper wizardMapper,
            PointBillingRuleMapper billingMapper,
            PointAccountMapper accountMapper,
            PointTransactionMapper transactionMapper,
            PublicIdGenerator publicIdGenerator) {
        this.wizardMapper = wizardMapper;
        this.billingMapper = billingMapper;
        this.accountMapper = accountMapper;
        this.transactionMapper = transactionMapper;
        this.publicIdGenerator = publicIdGenerator;
    }

    public void settle(AssistantWizardSessionRecord wizard) {
        if (wizard.billingRuleId() == null) {
            return;
        }
        final PointBillingRuleRecord billing = billingMapper.findById(wizard.billingRuleId());
        if (billing == null) {
            throw new IllegalStateException("创建向导积分规则快照不存在");
        }
        final AssistantWizardRecords.UsageTotals totals = wizardMapper.usageTotals(wizard.id());
        long points = billing.basePoints();
        if (totals != null && totals.unknownInputCount() == 0) {
            points = Math.addExact(points,
                    unitPoints(totals.inputUnits(), billing.inputUnitsPerPoint()));
        }
        if (totals != null && totals.unknownOutputCount() == 0) {
            points = Math.addExact(points,
                    unitPoints(totals.outputUnits(), billing.outputUnitsPerPoint()));
        }
        final long settled = Math.min(wizard.estimatedPoints(),
                Math.min(billing.maximumSettledPoints(), points));
        final long released = wizard.estimatedPoints() - settled;
        final PointAccountRecord account = accountMapper.findByUserIdForUpdate(wizard.userId());
        if (account == null || accountMapper.settleTaskPoints(
                account.id(), account.version(), wizard.estimatedPoints(),
                settled, released) != 1) {
            throw new IllegalStateException("创建向导积分结算异常");
        }
        if (transactionMapper.insert(new PointTransactionCreation(
                publicIdGenerator.generate(), account.id(),
                PointTransactionType.TASK_SETTLEMENT, -settled,
                account.availablePoints() + released,
                "ASSISTANT_WIZARD_SETTLEMENT:" + wizard.publicId(),
                "自定义 dong虾创建向导积分结算", PointTransactionSource.TASK,
                null, null, null, RequestContext.requestId())) != 1) {
            throw new IllegalStateException("创建向导积分结算流水写入异常");
        }
    }

    private long unitPoints(Long units, Long unitsPerPoint) {
        if (units == null || unitsPerPoint == null || unitsPerPoint <= 0 || units == 0) {
            return 0;
        }
        return 1 + (units - 1) / unitsPerPoint;
    }
}
