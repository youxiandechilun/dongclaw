package com.dongclaw.backend.module.payment.service;

import com.dongclaw.backend.module.payment.model.configuration.PaymentChannelCode;
import com.dongclaw.backend.module.payment.model.configuration.PaymentConfigurationRecord;
import com.dongclaw.backend.module.payment.provider.AlipayClient;
import com.dongclaw.backend.module.payment.provider.PaymentValidationResult;
import com.dongclaw.backend.module.payment.provider.WechatPayClient;
import com.dongclaw.backend.module.security.model.enums.SecurityCredentialPurpose;
import com.dongclaw.backend.module.security.service.SecurityCredentialService;
import org.springframework.stereotype.Service;

import java.util.Arrays;

@Service
public class PaymentProviderValidationService {

    private final SecurityCredentialService securityCredentialService;
    private final WechatPayClient wechatPayClient;
    private final AlipayClient alipayClient;

    public PaymentProviderValidationService(
            SecurityCredentialService securityCredentialService,
            WechatPayClient wechatPayClient,
            AlipayClient alipayClient) {
        this.securityCredentialService = securityCredentialService;
        this.wechatPayClient = wechatPayClient;
        this.alipayClient = alipayClient;
    }

    public PaymentValidationResult validate(PaymentConfigurationRecord configuration) {
        final char[] privateKey = securityCredentialService.resolveActive(
                configuration.privateKeyCredentialPublicId(),
                SecurityCredentialPurpose.PAYMENT_PRIVATE_KEY);
        try {
            if (configuration.channelCode() == PaymentChannelCode.ALIPAY) {
                return alipayClient.validate(configuration, privateKey);
            }
            final char[] apiSecret = securityCredentialService.resolveActive(
                    configuration.apiSecretCredentialPublicId(),
                    SecurityCredentialPurpose.PAYMENT_API_SECRET);
            try {
                return wechatPayClient.validate(configuration, privateKey, apiSecret);
            } finally {
                Arrays.fill(apiSecret, '\0');
            }
        } finally {
            Arrays.fill(privateKey, '\0');
        }
    }
}
