package com.dongclaw.backend.module.payment.service;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.module.payment.mapper.PaymentCallbackMapper;
import com.dongclaw.backend.module.payment.mapper.PaymentConfigurationMapper;
import com.dongclaw.backend.module.payment.model.callback.AlipayCallbackRequest;
import com.dongclaw.backend.module.payment.model.callback.PaymentCallbackCreation;
import com.dongclaw.backend.module.payment.model.callback.PaymentCallbackProcessingStatus;
import com.dongclaw.backend.module.payment.model.callback.PaymentCallbackRecord;
import com.dongclaw.backend.module.payment.model.callback.ProviderCallbackResult;
import com.dongclaw.backend.module.payment.model.callback.VerifiedPaymentNotification;
import com.dongclaw.backend.module.payment.model.configuration.PaymentChannelCode;
import com.dongclaw.backend.module.payment.model.configuration.PaymentConfigurationRecord;
import com.dongclaw.backend.module.payment.provider.PaymentCallbackVerifier;
import com.dongclaw.backend.module.security.model.enums.SecurityCredentialPurpose;
import com.dongclaw.backend.module.security.service.SecurityCredentialService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Arrays;

@Service
public class PaymentCallbackService {

    private static final Logger log = LoggerFactory.getLogger(PaymentCallbackService.class);
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    private final PaymentConfigurationMapper configurationMapper;
    private final PaymentCallbackMapper callbackMapper;
    private final PaymentCallbackVerifier verifier;
    private final PaymentCallbackSettlementService settlementService;
    private final SecurityCredentialService credentialService;
    private final PublicIdGenerator publicIdGenerator;

    public PaymentCallbackService(
            PaymentConfigurationMapper configurationMapper,
            PaymentCallbackMapper callbackMapper,
            PaymentCallbackVerifier verifier,
            PaymentCallbackSettlementService settlementService,
            SecurityCredentialService credentialService,
            PublicIdGenerator publicIdGenerator) {
        this.configurationMapper = configurationMapper;
        this.callbackMapper = callbackMapper;
        this.verifier = verifier;
        this.settlementService = settlementService;
        this.credentialService = credentialService;
        this.publicIdGenerator = publicIdGenerator;
    }

    public ProviderCallbackResult handleWechat(
            String configurationId,
            String timestamp,
            String nonce,
            String signature,
            String body) {
        final PaymentConfigurationRecord configuration = configuration(
                configurationId, PaymentChannelCode.WECHAT_PAY);
        if (configuration == null || configuration.apiSecretCredentialPublicId() == null) {
            return ProviderCallbackResult.rejected(
                    "PAYMENT_CHANNEL_CONFIG_INVALID", "微信支付回调配置不存在或不完整");
        }
        final char[] apiV3Key;
        try {
            apiV3Key = credentialService.resolveActive(
                    configuration.apiSecretCredentialPublicId(),
                    SecurityCredentialPurpose.PAYMENT_API_SECRET);
        } catch (RuntimeException exception) {
            return ProviderCallbackResult.rejected(
                    "PAYMENT_CREDENTIAL_UNAVAILABLE", "微信支付回调解密凭据当前不可用");
        }
        try {
            return process(configuration, verifier.verifyWechat(
                    configuration, timestamp, nonce, signature, body, apiV3Key));
        } finally {
            Arrays.fill(apiV3Key, '\0');
        }
    }

    public ProviderCallbackResult handleAlipay(
            String configurationId,
            AlipayCallbackRequest request,
            String rawBody) {
        final PaymentConfigurationRecord configuration = configuration(
                configurationId, PaymentChannelCode.ALIPAY);
        if (configuration == null) {
            return ProviderCallbackResult.rejected(
                    "PAYMENT_CHANNEL_CONFIG_INVALID", "支付宝回调配置不存在");
        }
        return process(configuration, verifier.verifyAlipay(configuration, request, rawBody));
    }

    public ProviderCallbackResult reprocess(String callbackId) {
        final PaymentCallbackRecord callback = callbackMapper.findByPublicId(callbackId);
        if (callback == null) {
            throw new BusinessException(BusinessCode.PAYMENT_CALLBACK_INVALID, "支付回调记录不存在");
        }
        if (callback.processingStatus() == PaymentCallbackProcessingStatus.PROCESSED) {
            throw new BusinessException(
                    BusinessCode.PAYMENT_CALLBACK_ALREADY_PROCESSED, "支付回调已经处理完成");
        }
        if (!callback.signatureValid()
                || callback.processingStatus() != PaymentCallbackProcessingStatus.ERROR
                || callback.providerOrderId() == null || callback.merchantOrderNumber() == null
                || callback.amountFen() == null || callback.paidAt() == null) {
            throw new BusinessException(
                    BusinessCode.PAYMENT_CALLBACK_INVALID, "只有已验签且事务处理失败的完整回调可以重处理");
        }
        final PaymentConfigurationRecord configuration = configurationMapper.findById(
                callback.configurationId());
        if (configuration == null) {
            throw new BusinessException(BusinessCode.PAYMENT_CHANNEL_CONFIG_INVALID, "支付回调关联配置不存在");
        }
        final VerifiedPaymentNotification notification = new VerifiedPaymentNotification(
                callback.channelId(), callback.configurationId(), configuration.channelCode(),
                callback.providerEventId(), callback.providerOrderId(), callback.merchantOrderNumber(),
                callback.eventType(), callback.amountFen(), callback.paidAt(), callback.payloadSha256());
        final ProviderCallbackResult result = settlementService.settle(notification);
        if (!result.success()) {
            throw new BusinessException(BusinessCode.PAYMENT_CALLBACK_INVALID, result.message());
        }
        return result;
    }

    private ProviderCallbackResult process(
            PaymentConfigurationRecord configuration,
            PaymentCallbackVerifier.Verification verification) {
        final VerifiedPaymentNotification notification = verification.notification();
        final OffsetDateTime now = OffsetDateTime.now(BUSINESS_ZONE);
        final PaymentCallbackCreation creation = new PaymentCallbackCreation(
                publicIdGenerator.generate(), configuration.channelId(), configuration.id(),
                verification.providerEventId(), notification == null ? null : notification.providerOrderId(),
                notification == null ? null : notification.merchantOrderNumber(),
                notification == null ? "UNVERIFIED" : notification.eventType(),
                notification == null ? null : notification.amountFen(),
                notification == null ? null : notification.paidAt(), verification.payloadSha256(),
                verification.signatureValid(), verification.accepted()
                        ? PaymentCallbackProcessingStatus.RECEIVED
                        : PaymentCallbackProcessingStatus.REJECTED,
                verification.accepted() ? null : verification.code(),
                verification.accepted() ? null : verification.message(),
                verification.accepted() ? null : now);
        callbackMapper.insert(creation);
        if (!verification.accepted()) {
            return ProviderCallbackResult.rejected(verification.code(), verification.message());
        }
        try {
            return settlementService.settle(notification);
        } catch (RuntimeException exception) {
            recordProcessingFailure(notification, exception);
            return ProviderCallbackResult.rejected(
                    "PAYMENT_CALLBACK_PROCESSING_FAILED", "支付回调处理暂时失败，请供应商稍后重试");
        }
    }

    private void recordProcessingFailure(
            VerifiedPaymentNotification notification,
            RuntimeException exception) {
        final PaymentCallbackRecord callback = callbackMapper.findByProviderEvent(
                notification.channelId(), notification.providerEventId());
        if (callback != null && callback.processingStatus() != PaymentCallbackProcessingStatus.PROCESSED) {
            callbackMapper.complete(
                    callback.id(), callback.version(), callback.orderId(),
                    PaymentCallbackProcessingStatus.ERROR,
                    "PAYMENT_CALLBACK_PROCESSING_FAILED", "支付回调事务处理失败",
                    OffsetDateTime.now(BUSINESS_ZONE));
            log.error("支付回调事务处理失败 callbackId={} code=PAYMENT_CALLBACK_PROCESSING_FAILED",
                    callback.publicId(), exception);
        }
    }

    private PaymentConfigurationRecord configuration(
            String configurationId,
            PaymentChannelCode expectedChannel) {
        final PaymentConfigurationRecord configuration = configurationMapper.findByPublicId(configurationId);
        return configuration != null && configuration.channelCode() == expectedChannel
                ? configuration
                : null;
    }
}
