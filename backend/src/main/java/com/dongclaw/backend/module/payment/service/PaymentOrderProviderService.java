package com.dongclaw.backend.module.payment.service;

import com.dongclaw.backend.module.payment.model.configuration.PaymentChannelCode;
import com.dongclaw.backend.module.payment.model.configuration.PaymentConfigurationRecord;
import com.dongclaw.backend.module.payment.model.order.ProviderPaymentIntent;
import com.dongclaw.backend.module.payment.model.order.ProviderOrderCloseResult;
import com.dongclaw.backend.module.payment.provider.AlipayClient;
import com.dongclaw.backend.module.payment.provider.PaymentOrderCloseClient;
import com.dongclaw.backend.module.payment.provider.WechatPayClient;
import com.dongclaw.backend.module.security.model.enums.SecurityCredentialPurpose;
import com.dongclaw.backend.module.security.service.SecurityCredentialService;
import org.springframework.stereotype.Service;

import java.time.OffsetDateTime;
import java.util.Arrays;

@Service
public class PaymentOrderProviderService {

    private final SecurityCredentialService credentialService;
    private final WechatPayClient wechatPayClient;
    private final AlipayClient alipayClient;
    private final PaymentOrderCloseClient orderCloseClient;

    public PaymentOrderProviderService(
            SecurityCredentialService credentialService,
            WechatPayClient wechatPayClient,
            AlipayClient alipayClient,
            PaymentOrderCloseClient orderCloseClient) {
        this.credentialService = credentialService;
        this.wechatPayClient = wechatPayClient;
        this.alipayClient = alipayClient;
        this.orderCloseClient = orderCloseClient;
    }

    public ProviderPaymentIntent createNativeOrder(
            PaymentConfigurationRecord configuration,
            String orderNumber,
            String description,
            long amountFen,
            OffsetDateTime expiresAt) {
        final char[] privateKey = credentialService.resolveActive(
                configuration.privateKeyCredentialPublicId(),
                SecurityCredentialPurpose.PAYMENT_PRIVATE_KEY);
        try {
            if (configuration.channelCode() == PaymentChannelCode.WECHAT_PAY) {
                return wechatPayClient.createNativeOrder(
                        configuration, privateKey, orderNumber, description, amountFen, expiresAt);
            }
            return alipayClient.createNativeOrder(
                    configuration, privateKey, orderNumber, description, amountFen, expiresAt);
        } finally {
            Arrays.fill(privateKey, '\0');
        }
    }

    public ProviderOrderCloseResult close(
            PaymentConfigurationRecord configuration,
            String orderNumber) {
        final char[] privateKey = credentialService.resolveActive(
                configuration.privateKeyCredentialPublicId(),
                SecurityCredentialPurpose.PAYMENT_PRIVATE_KEY);
        try {
            return orderCloseClient.close(configuration, privateKey, orderNumber);
        } finally {
            Arrays.fill(privateKey, '\0');
        }
    }
}
