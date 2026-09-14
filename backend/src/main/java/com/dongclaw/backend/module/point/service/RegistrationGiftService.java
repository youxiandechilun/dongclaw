package com.dongclaw.backend.module.point.service;

import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.module.point.mapper.GiftRuleMapper;
import com.dongclaw.backend.module.point.mapper.PointAccountMapper;
import com.dongclaw.backend.module.point.mapper.PointTransactionMapper;
import com.dongclaw.backend.module.point.model.GiftRuleModels;
import com.dongclaw.backend.module.point.model.enums.PointTransactionSource;
import com.dongclaw.backend.module.point.model.enums.PointTransactionType;
import com.dongclaw.backend.module.point.model.record.PointAccountCreation;
import com.dongclaw.backend.module.point.model.record.PointAccountRecord;
import com.dongclaw.backend.module.point.model.record.PointTransactionCreation;
import com.dongclaw.backend.module.point.model.record.PointTransactionRecord;
import org.springframework.stereotype.Service;

import java.time.OffsetDateTime;
import java.time.ZoneId;

@Service
public class RegistrationGiftService {
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");
    private final GiftRuleMapper giftRuleMapper;
    private final PointAccountMapper accountMapper;
    private final PointTransactionMapper transactionMapper;
    private final PublicIdGenerator idGenerator;

    public RegistrationGiftService(GiftRuleMapper giftRuleMapper, PointAccountMapper accountMapper,
            PointTransactionMapper transactionMapper, PublicIdGenerator idGenerator) {
        this.giftRuleMapper = giftRuleMapper;
        this.accountMapper = accountMapper;
        this.transactionMapper = transactionMapper;
        this.idGenerator = idGenerator;
    }

    public void initialize(long userId, String userPublicId) {
        final OffsetDateTime now = OffsetDateTime.now(BUSINESS_ZONE);
        final GiftRuleModels.Record rule = giftRuleMapper.activeRegistration(now);
        final long points = rule == null ? 0 : rule.giftPoints();
        if (accountMapper.insert(new PointAccountCreation(userId, points, 0)) != 1) {
            throw new IllegalStateException("新用户积分账户写入异常");
        }
        if (rule == null) return;
        final PointAccountRecord account = accountMapper.findByUserIdForUpdate(userId);
        final String reference = "REG_GIFT:" + userPublicId + ":" + rule.publicId();
        if (transactionMapper.insert(new PointTransactionCreation(
                idGenerator.generate(), account.id(), PointTransactionType.GIFT,
                points, points, reference, "注册赠送积分", PointTransactionSource.PROMOTION,
                null, null, null, RequestContext.requestId())) != 1) {
            throw new IllegalStateException("注册赠送积分流水写入异常");
        }
        final PointTransactionRecord transaction = transactionMapper.findByBusinessReference(reference);
        if (transaction == null || giftRuleMapper.insertGrant(
                idGenerator.generate(), rule.id(), userId, transaction.id(), points, now) != 1) {
            throw new IllegalStateException("注册赠送证据写入异常");
        }
    }
}
