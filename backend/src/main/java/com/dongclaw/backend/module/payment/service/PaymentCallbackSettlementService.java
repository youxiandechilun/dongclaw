package com.dongclaw.backend.module.payment.service;

import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.module.payment.mapper.PaymentCallbackMapper;
import com.dongclaw.backend.module.payment.mapper.PaymentConfigurationMapper;
import com.dongclaw.backend.module.payment.mapper.RechargeOrderMapper;
import com.dongclaw.backend.module.payment.model.callback.PaymentCallbackProcessingStatus;
import com.dongclaw.backend.module.payment.model.callback.PaymentCallbackRecord;
import com.dongclaw.backend.module.payment.model.callback.ProviderCallbackResult;
import com.dongclaw.backend.module.payment.model.callback.VerifiedPaymentNotification;
import com.dongclaw.backend.module.payment.model.order.RechargeOrderRecord;
import com.dongclaw.backend.module.payment.model.order.RechargeOrderStatus;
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
public class PaymentCallbackSettlementService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    private final PaymentCallbackMapper callbackMapper;
    private final RechargeOrderMapper orderMapper;
    private final PointAccountMapper accountMapper;
    private final PointTransactionMapper transactionMapper;
    private final PaymentConfigurationMapper configurationMapper;
    private final PublicIdGenerator publicIdGenerator;

    public PaymentCallbackSettlementService(
            PaymentCallbackMapper callbackMapper,
            RechargeOrderMapper orderMapper,
            PointAccountMapper accountMapper,
            PointTransactionMapper transactionMapper,
            PaymentConfigurationMapper configurationMapper,
            PublicIdGenerator publicIdGenerator) {
        this.callbackMapper = callbackMapper;
        this.orderMapper = orderMapper;
        this.accountMapper = accountMapper;
        this.transactionMapper = transactionMapper;
        this.configurationMapper = configurationMapper;
        this.publicIdGenerator = publicIdGenerator;
    }

    @Transactional
    public ProviderCallbackResult settle(VerifiedPaymentNotification notification) {
        final PaymentCallbackRecord callback = callbackMapper.findByProviderEventForUpdate(
                notification.channelId(), notification.providerEventId());
        if (callback == null) {
            throw new IllegalStateException("已验签支付回调记录不存在");
        }
        if (callback.processingStatus() == PaymentCallbackProcessingStatus.PROCESSED) {
            return ProviderCallbackResult.accepted("PAYMENT_CALLBACK_DUPLICATE", "支付回调已处理");
        }
        if (!callback.signatureValid()
                || callback.configurationId() != notification.configurationId()
                || !callback.payloadSha256().equals(notification.payloadSha256())) {
            return completeFailure(callback, null, "PAYMENT_CALLBACK_EVIDENCE_CONFLICT", "支付回调证据发生冲突");
        }
        final RechargeOrderRecord order = orderMapper.findByOrderNumberForUpdate(
                notification.merchantOrderNumber());
        if (order == null) {
            return completeFailure(callback, null, "PAYMENT_ORDER_NOT_FOUND", "支付回调关联订单不存在");
        }
        final String mismatchCode = validateOrder(order, notification);
        if (mismatchCode != null) {
            orderMapper.markCallbackError(order.id(), order.version(), mismatchCode);
            return completeFailure(callback, order.id(), mismatchCode, "支付回调与订单数据不一致");
        }
        if (order.status() == RechargeOrderStatus.CREDITED) {
            if (!notification.providerOrderId().equals(order.channelOrderId())) {
                return completeFailure(callback, order.id(),
                        "PAYMENT_PROVIDER_ORDER_CONFLICT", "供应商订单号与已到账订单不一致");
            }
            completeSuccess(callback, order.id(), notification.paidAt());
            return ProviderCallbackResult.accepted("PAYMENT_CALLBACK_DUPLICATE", "订单已到账，回调幂等处理完成");
        }
        if (order.status() != RechargeOrderStatus.PAYING) {
            return completeFailure(callback, order.id(),
                    "PAYMENT_STATUS_CONFLICT", "订单当前状态不能确认支付到账");
        }
        if (orderMapper.markPaid(order.id(), order.version(), notification.providerOrderId(),
                notification.paidAt()) != 1) {
            throw new IllegalStateException("支付订单确认状态更新失败");
        }
        creditPoints(order);
        final OffsetDateTime creditedAt = OffsetDateTime.now(BUSINESS_ZONE);
        if (orderMapper.markCredited(order.id(), order.version() + 1, creditedAt) != 1) {
            throw new IllegalStateException("支付订单积分到账状态更新失败");
        }
        completeSuccess(callback, order.id(), notification.paidAt());
        return ProviderCallbackResult.accepted("PAYMENT_CALLBACK_PROCESSED", "支付回调处理成功");
    }

    private void creditPoints(RechargeOrderRecord order) {
        final PointAccountRecord account = accountMapper.findByUserIdForUpdate(order.userId());
        if (account == null) {
            throw new IllegalStateException("充值订单关联的积分账户不存在");
        }
        final String businessReference = "RECHARGE:" + order.orderNumber();
        if (transactionMapper.findByBusinessReference(businessReference) != null) {
            throw new IllegalStateException("充值积分流水已存在但订单尚未标记到账");
        }
        final long balanceAfter = Math.addExact(account.availablePoints(), order.pointsAmount());
        if (accountMapper.updateAvailablePoints(
                account.id(), account.version(), order.pointsAmount()) != 1) {
            throw new IllegalStateException("充值积分余额更新失败");
        }
        final PointTransactionCreation creation = new PointTransactionCreation(
                publicIdGenerator.generate(), account.id(), PointTransactionType.RECHARGE,
                order.pointsAmount(), balanceAfter, businessReference,
                "充值订单积分到账", PointTransactionSource.PAYMENT, null,
                "PAYMENT:" + order.orderNumber(), order.publicId(), RequestContext.requestId());
        if (transactionMapper.insert(creation) != 1) {
            throw new IllegalStateException("充值积分流水写入失败");
        }
    }

    private String validateOrder(
            RechargeOrderRecord order,
            VerifiedPaymentNotification notification) {
        if (order.paymentConfigurationId() != notification.configurationId()) {
            return "PAYMENT_CONFIGURATION_MISMATCH";
        }
        if (order.paymentChannel() != notification.channelCode()) {
            return "PAYMENT_CHANNEL_MISMATCH";
        }
        if (order.amountFen() != notification.amountFen()) {
            return "PAYMENT_AMOUNT_MISMATCH";
        }
        return null;
    }

    private void completeSuccess(PaymentCallbackRecord callback, long orderId, OffsetDateTime paidAt) {
        final OffsetDateTime now = OffsetDateTime.now(BUSINESS_ZONE);
        if (callbackMapper.complete(
                callback.id(), callback.version(), orderId, PaymentCallbackProcessingStatus.PROCESSED,
                "PAYMENT_CALLBACK_PROCESSED", "支付回调已完成到账处理", now) != 1) {
            throw new IllegalStateException("支付回调完成状态更新失败");
        }
        configurationMapper.recordSuccessfulCallback(callback.configurationId(), now, paidAt);
    }

    private ProviderCallbackResult completeFailure(
            PaymentCallbackRecord callback,
            Long orderId,
            String code,
            String message) {
        if (callbackMapper.complete(
                callback.id(), callback.version(), orderId, PaymentCallbackProcessingStatus.ERROR,
                code, message, OffsetDateTime.now(BUSINESS_ZONE)) != 1) {
            throw new IllegalStateException("支付回调失败状态更新异常");
        }
        return ProviderCallbackResult.rejected(code, message);
    }
}
