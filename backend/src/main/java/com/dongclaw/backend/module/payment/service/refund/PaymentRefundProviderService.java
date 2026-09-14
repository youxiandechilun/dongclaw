package com.dongclaw.backend.module.payment.service.refund;

import com.dongclaw.backend.module.payment.model.configuration.PaymentChannelCode;
import com.dongclaw.backend.module.payment.model.configuration.PaymentConfigurationRecord;
import com.dongclaw.backend.module.payment.model.refund.ProviderRefundQueryResult;
import com.dongclaw.backend.module.payment.model.refund.ProviderRefundResult;
import com.dongclaw.backend.module.payment.provider.AlipayClient;
import com.dongclaw.backend.module.payment.provider.PaymentTradeQueryClient;
import com.dongclaw.backend.module.payment.provider.WechatPayClient;
import com.dongclaw.backend.module.security.model.enums.SecurityCredentialPurpose;
import com.dongclaw.backend.module.security.service.SecurityCredentialService;
import org.springframework.stereotype.Service;

import java.util.Arrays;

@Service
public class PaymentRefundProviderService {

    private final SecurityCredentialService credentialService;
    private final WechatPayClient wechatPayClient;
    private final AlipayClient alipayClient;
    private final PaymentTradeQueryClient tradeQueryClient;

    public PaymentRefundProviderService(
            SecurityCredentialService credentialService,
            WechatPayClient wechatPayClient,
            AlipayClient alipayClient,
            PaymentTradeQueryClient tradeQueryClient) {
        this.credentialService = credentialService;
        this.wechatPayClient = wechatPayClient;
        this.alipayClient = alipayClient;
        this.tradeQueryClient = tradeQueryClient;
    }

    public ProviderRefundResult refund(
            PaymentConfigurationRecord configuration,
            String orderNumber,
            String refundNumber,
            String reason,
            long amountFen) {
        final char[] privateKey = credentialService.resolveActive(
                configuration.privateKeyCredentialPublicId(),
                SecurityCredentialPurpose.PAYMENT_PRIVATE_KEY);
        try {
            if (configuration.channelCode() == PaymentChannelCode.WECHAT_PAY) {
                return wechatPayClient.refund(
                        configuration, privateKey, orderNumber, refundNumber, reason, amountFen);
            }
            return alipayClient.refund(
                    configuration, privateKey, orderNumber, refundNumber, reason, amountFen);
        } finally {
            Arrays.fill(privateKey, '\0');
        }
    }

    public ProviderRefundQueryResult query(
            PaymentConfigurationRecord configuration,
            String orderNumber,
            String refundNumber) {
        final char[] privateKey = credentialService.resolveActive(
                configuration.privateKeyCredentialPublicId(),
                SecurityCredentialPurpose.PAYMENT_PRIVATE_KEY);
        try {
            return tradeQueryClient.queryRefund(
                    configuration, privateKey, orderNumber, refundNumber);
        } finally {
            Arrays.fill(privateKey, '\0');
        }
    }
}
