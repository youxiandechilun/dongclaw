package com.dongclaw.backend.module.payment.service.refund;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.module.payment.mapper.PaymentConfigurationMapper;
import com.dongclaw.backend.module.payment.mapper.PaymentRefundMapper;
import com.dongclaw.backend.module.payment.mapper.RechargeOrderMapper;
import com.dongclaw.backend.module.payment.model.configuration.PaymentConfigurationRecord;
import com.dongclaw.backend.module.payment.model.order.RechargeOrderRecord;
import com.dongclaw.backend.module.payment.model.order.RechargeOrderStatus;
import com.dongclaw.backend.module.payment.model.refund.PaymentRefundCreation;
import com.dongclaw.backend.module.payment.model.refund.PaymentRefundRecord;
import com.dongclaw.backend.module.payment.model.refund.PaymentRefundStatus;
import com.dongclaw.backend.module.payment.model.refund.ProviderRefundResult;
import com.dongclaw.backend.module.point.mapper.PointAccountMapper;
import com.dongclaw.backend.module.point.mapper.PointTransactionMapper;
import com.dongclaw.backend.module.point.model.enums.PointTransactionSource;
import com.dongclaw.backend.module.point.model.enums.PointTransactionType;
import com.dongclaw.backend.module.point.model.record.PointAccountRecord;
import com.dongclaw.backend.module.point.model.record.PointTransactionCreation;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneId;

@Service
public class PaymentRefundTransactionService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    private final PaymentRefundMapper refundMapper;
    private final RechargeOrderMapper orderMapper;
    private final PaymentConfigurationMapper configurationMapper;
    private final PointAccountMapper accountMapper;
    private final PointTransactionMapper transactionMapper;
    private final PublicIdGenerator publicIdGenerator;

    public PaymentRefundTransactionService(
            PaymentRefundMapper refundMapper,
            RechargeOrderMapper orderMapper,
            PaymentConfigurationMapper configurationMapper,
            PointAccountMapper accountMapper,
            PointTransactionMapper transactionMapper,
            PublicIdGenerator publicIdGenerator) {
        this.refundMapper = refundMapper;
        this.orderMapper = orderMapper;
        this.configurationMapper = configurationMapper;
        this.accountMapper = accountMapper;
        this.transactionMapper = transactionMapper;
        this.publicIdGenerator = publicIdGenerator;
    }

    @Transactional
    public Preparation prepare(
            String orderId,
            String reason,
            String idempotencyHash,
            long administratorId) {
        final PaymentRefundRecord existing = refundMapper.findByIdempotencyHash(idempotencyHash);
        if (existing != null) {
            return new Preparation(existing, null, null, false);
        }
        final RechargeOrderRecord order = orderMapper.findByPublicIdForUpdate(orderId);
        if (order == null) {
            throw new BusinessException(BusinessCode.PAYMENT_ORDER_NOT_FOUND, "充值订单不存在");
        }
        if (order.status() != RechargeOrderStatus.CREDITED) {
            throw new BusinessException(BusinessCode.PAYMENT_REFUND_NOT_ALLOWED, "只有已到账订单可以退款");
        }
        if (order.invoiceIssued()) {
            throw new BusinessException(BusinessCode.INVOICE_REVERSAL_REQUIRED, "已开票订单必须先完成红冲登记");
        }
        final PaymentConfigurationRecord configuration = configurationMapper.findById(
                order.paymentConfigurationId());
        if (configuration == null || !configuration.refundEnabled()) {
            throw new BusinessException(BusinessCode.PAYMENT_REFUND_NOT_ALLOWED, "订单支付配置未启用退款");
        }
        final PointAccountRecord account = accountMapper.findByUserIdForUpdate(order.userId());
        if (account == null || account.availablePoints() < order.pointsAmount()) {
            throw new BusinessException(BusinessCode.PAYMENT_REFUND_NOT_ALLOWED, "用户可用积分不足以完成退款回收");
        }
        if (accountMapper.reserveRefundPoints(
                account.id(), account.version(), order.pointsAmount()) != 1) {
            throw new BusinessException(BusinessCode.COMMON_VERSION_CONFLICT, "积分余额已经变化，请稍后重试");
        }
        final String publicId = publicIdGenerator.generate();
        final PaymentRefundCreation creation = new PaymentRefundCreation(
                publicId, "RF" + publicId, order.id(), order.amountFen(), order.pointsAmount(),
                PaymentRefundStatus.PREPARING, reason, idempotencyHash, administratorId,
                OffsetDateTime.now(BUSINESS_ZONE));
        if (refundMapper.insert(creation) != 1
                || orderMapper.markRefunding(order.id(), order.version()) != 1) {
            throw new IllegalStateException("退款准备状态写入失败");
        }
        return new Preparation(refundMapper.findByPublicId(publicId), order, configuration, true);
    }

    @Transactional
    public Synchronization prepareSynchronization(String refundId) {
        final PaymentRefundRecord refund = refundMapper.findByPublicIdForUpdate(refundId);
        if (refund == null) {
            throw new BusinessException(BusinessCode.PAYMENT_REFUND_NOT_FOUND, "退款记录不存在");
        }
        final RechargeOrderRecord order = orderMapper.findByIdForUpdate(refund.orderId());
        if (order == null) {
            throw new IllegalStateException("退款关联订单不存在");
        }
        if (refund.status() == PaymentRefundStatus.SUCCEEDED
                || refund.status() == PaymentRefundStatus.FAILED) {
            return new Synchronization(refund, order, null, false);
        }
        if (refund.status() != PaymentRefundStatus.PROVIDER_PENDING) {
            throw new BusinessException(
                    BusinessCode.PAYMENT_REFUND_STATUS_CONFLICT, "当前退款状态不能同步供应商结果");
        }
        final PaymentConfigurationRecord configuration = configurationMapper.findById(
                order.paymentConfigurationId());
        if (configuration == null) {
            throw new IllegalStateException("退款关联支付配置不存在");
        }
        return new Synchronization(refund, order, configuration, true);
    }

    @Transactional
    public PaymentRefundRecord succeed(String refundId, ProviderRefundResult provider) {
        final Locked locked = lock(refundId);
        if (locked.refund().status() == PaymentRefundStatus.SUCCEEDED
                || locked.refund().status() == PaymentRefundStatus.FAILED) {
            return locked.refund();
        }
        final PointAccountRecord account = accountMapper.findByUserIdForUpdate(locked.order().userId());
        if (account == null || accountMapper.completeRefundPoints(
                account.id(), account.version(), locked.refund().pointsRecalled()) != 1) {
            throw new IllegalStateException("退款积分冻结余额扣减失败");
        }
        final String reference = "REFUND:" + locked.refund().refundNumber();
        final PointTransactionCreation transaction = new PointTransactionCreation(
                publicIdGenerator.generate(), account.id(), PointTransactionType.RECHARGE_REFUND,
                -locked.refund().pointsRecalled(), account.availablePoints(), reference,
                "充值订单退款积分回收", PointTransactionSource.PAYMENT, null,
                reference, locked.refund().publicId(), RequestContext.requestId());
        if (transactionMapper.insert(transaction) != 1
                || orderMapper.markRefunded(locked.order().id(), locked.order().version()) != 1
                || refundMapper.complete(
                        locked.refund().id(), locked.refund().version(), PaymentRefundStatus.SUCCEEDED,
                        provider.providerRefundId(), provider.resultCode(),
                        OffsetDateTime.now(BUSINESS_ZONE), null) != 1) {
            throw new IllegalStateException("退款完成状态写入失败");
        }
        return refundMapper.findByPublicId(refundId);
    }

    @Transactional
    public PaymentRefundRecord reject(String refundId, ProviderRefundResult provider) {
        final Locked locked = lock(refundId);
        if (locked.refund().status() == PaymentRefundStatus.SUCCEEDED
                || locked.refund().status() == PaymentRefundStatus.FAILED) {
            return locked.refund();
        }
        final PointAccountRecord account = accountMapper.findByUserIdForUpdate(locked.order().userId());
        if (account == null || accountMapper.releaseRefundPoints(
                account.id(), account.version(), locked.refund().pointsRecalled()) != 1
                || orderMapper.restoreCredited(locked.order().id(), locked.order().version()) != 1
                || refundMapper.complete(
                        locked.refund().id(), locked.refund().version(), PaymentRefundStatus.FAILED,
                        provider.providerRefundId(), provider.resultCode(), null,
                        OffsetDateTime.now(BUSINESS_ZONE)) != 1) {
            throw new IllegalStateException("退款拒绝恢复状态写入失败");
        }
        return refundMapper.findByPublicId(refundId);
    }

    @Transactional
    public PaymentRefundRecord pending(String refundId, String providerRefundId, String resultCode) {
        final PaymentRefundRecord refund = refundMapper.findByPublicIdForUpdate(refundId);
        if (refund == null) {
            throw new IllegalStateException("退款记录不存在");
        }
        if (refund.status() == PaymentRefundStatus.SUCCEEDED
                || refund.status() == PaymentRefundStatus.FAILED) {
            return refund;
        }
        if (refundMapper.complete(
                refund.id(), refund.version(), PaymentRefundStatus.PROVIDER_PENDING,
                providerRefundId, resultCode, null, null) != 1) {
            throw new IllegalStateException("退款待确认状态写入失败");
        }
        return refundMapper.findByPublicId(refundId);
    }

    private Locked lock(String refundId) {
        final PaymentRefundRecord refund = refundMapper.findByPublicIdForUpdate(refundId);
        if (refund == null) {
            throw new IllegalStateException("退款记录不存在");
        }
        final RechargeOrderRecord order = orderMapper.findByIdForUpdate(refund.orderId());
        if (order == null) {
            throw new IllegalStateException("退款关联订单不存在");
        }
        return new Locked(refund, order);
    }

    public record Preparation(
            PaymentRefundRecord refund,
            RechargeOrderRecord order,
            PaymentConfigurationRecord configuration,
            boolean created) {
    }

    public record Synchronization(
            PaymentRefundRecord refund,
            RechargeOrderRecord order,
            PaymentConfigurationRecord configuration,
            boolean queryRequired) {
    }

    private record Locked(PaymentRefundRecord refund, RechargeOrderRecord order) {
    }
}
