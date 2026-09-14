package com.dongclaw.backend.module.message.service;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.security.IdentityProtection;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.module.message.mapper.MessageDeliveryMapper;
import com.dongclaw.backend.module.message.model.configuration.MessageConfigurationRecord;
import com.dongclaw.backend.module.message.model.delivery.MessageDeliveryCreation;
import com.dongclaw.backend.module.message.model.delivery.MessageDeliveryRecord;
import com.dongclaw.backend.module.message.model.delivery.MessageDeliveryResult;
import com.dongclaw.backend.module.message.model.enums.MessageDeliveryStatus;
import com.dongclaw.backend.module.message.model.enums.MessageDeliveryType;
import com.dongclaw.backend.module.message.model.template.MessageTemplateRecord;
import com.dongclaw.backend.module.message.provider.AliyunSmsClient;
import com.dongclaw.backend.module.message.provider.MessageProviderCommunicationException;
import com.dongclaw.backend.module.message.provider.model.ProviderSendResult;
import com.dongclaw.backend.module.message.support.PendingMessageDelivery;
import com.dongclaw.backend.module.security.model.enums.SecurityCredentialPurpose;
import com.dongclaw.backend.module.security.service.SecurityCredentialService;
import org.springframework.stereotype.Service;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Arrays;

@Service
public class MessageDeliveryService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    private final MessageDeliveryMapper messageDeliveryMapper;
    private final SecurityCredentialService securityCredentialService;
    private final AliyunSmsClient aliyunSmsClient;
    private final PublicIdGenerator publicIdGenerator;

    public MessageDeliveryService(
            MessageDeliveryMapper messageDeliveryMapper,
            SecurityCredentialService securityCredentialService,
            AliyunSmsClient aliyunSmsClient,
            PublicIdGenerator publicIdGenerator) {
        this.messageDeliveryMapper = messageDeliveryMapper;
        this.securityCredentialService = securityCredentialService;
        this.aliyunSmsClient = aliyunSmsClient;
        this.publicIdGenerator = publicIdGenerator;
    }

    public PendingMessageDelivery createPending(
            MessageConfigurationRecord configuration,
            MessageTemplateRecord template,
            MessageDeliveryType deliveryType,
            String phoneNumber,
            String requestIpHash) {
        final String publicId = publicIdGenerator.generate();
        final MessageDeliveryCreation creation = new MessageDeliveryCreation(
                publicId,
                configuration.id(),
                template.id(),
                deliveryType,
                template.templatePurpose(),
                IdentityProtection.phoneHash(phoneNumber),
                IdentityProtection.maskPhone(phoneNumber),
                requestIpHash,
                MessageDeliveryStatus.PENDING,
                configuration.unitCostMicrosYuan(),
                RequestContext.requestId());
        if (messageDeliveryMapper.insert(creation) != 1) {
            throw new IllegalStateException("消息发送记录写入异常");
        }
        final Long id = messageDeliveryMapper.findIdByPublicId(publicId);
        if (id == null) {
            throw new IllegalStateException("消息发送记录写入后无法读取");
        }
        return new PendingMessageDelivery(id, publicId);
    }

    public MessageDeliveryRecord sendPending(
            MessageConfigurationRecord configuration,
            MessageTemplateRecord template,
            PendingMessageDelivery delivery,
            String phoneNumber,
            char[] contentCode) {
        char[] secret = null;
        final ProviderSendResult providerResult;
        try {
            secret = securityCredentialService.resolveActive(
                    configuration.credentialPublicId(),
                    SecurityCredentialPurpose.MESSAGE_PROVIDER_SECRET);
            providerResult = aliyunSmsClient.sendVerificationCode(
                    configuration.accessKeyId(),
                    secret,
                    phoneNumber,
                    configuration.smsSignature(),
                    template.providerTemplateCode(),
                    new String(contentCode));
        } catch (MessageProviderCommunicationException exception) {
            markFailed(delivery.id(), new MessageDeliveryResult(
                    null, null, "PROVIDER_COMMUNICATION_FAILURE", "短信供应商连接失败"));
            throw unavailable();
        } catch (BusinessException exception) {
            markFailed(delivery.id(), new MessageDeliveryResult(
                    null, null, "SECURITY_CREDENTIAL_UNAVAILABLE", "短信供应商凭据不可用"));
            throw exception;
        } finally {
            if (secret != null) {
                Arrays.fill(secret, '\0');
            }
        }
        final MessageDeliveryResult result = new MessageDeliveryResult(
                providerResult.requestId(),
                providerResult.messageId(),
                providerResult.providerCode(),
                providerResult.safeMessage());
        if (!providerResult.accepted()) {
            markFailed(delivery.id(), result);
            throw unavailable();
        }
        if (messageDeliveryMapper.markSent(
                delivery.id(), result, OffsetDateTime.now(BUSINESS_ZONE)) != 1) {
            throw new IllegalStateException("消息发送成功状态写入异常");
        }
        return required(delivery.publicId());
    }

    private void markFailed(long deliveryId, MessageDeliveryResult result) {
        if (messageDeliveryMapper.markFailed(
                deliveryId, result, OffsetDateTime.now(BUSINESS_ZONE)) != 1) {
            throw new IllegalStateException("消息发送失败状态写入异常");
        }
    }

    private MessageDeliveryRecord required(String publicId) {
        final MessageDeliveryRecord delivery = messageDeliveryMapper.findByPublicId(publicId);
        if (delivery == null) {
            throw new IllegalStateException("消息发送记录无法读取");
        }
        return delivery;
    }

    private BusinessException unavailable() {
        return new BusinessException(
                BusinessCode.MESSAGE_PROVIDER_UNAVAILABLE,
                "短信供应商未受理本次发送，请稍后重试");
    }
}
