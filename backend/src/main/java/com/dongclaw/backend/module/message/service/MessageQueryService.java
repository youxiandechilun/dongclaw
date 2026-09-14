package com.dongclaw.backend.module.message.service;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.module.message.mapper.MessageConfigurationMapper;
import com.dongclaw.backend.module.message.mapper.MessageDeliveryMapper;
import com.dongclaw.backend.module.message.mapper.MessageProviderMapper;
import com.dongclaw.backend.module.message.mapper.MessageTemplateMapper;
import com.dongclaw.backend.module.message.model.configuration.MessageConfigurationRecord;
import com.dongclaw.backend.module.message.model.delivery.MessageDeliveryRecord;
import com.dongclaw.backend.module.message.model.provider.MessageProviderRecord;
import com.dongclaw.backend.module.message.model.response.MessageConfigurationResponse;
import com.dongclaw.backend.module.message.model.response.MessageDeliveryResponse;
import com.dongclaw.backend.module.message.model.response.MessageProviderResponse;
import com.dongclaw.backend.module.message.model.response.MessageTemplateResponse;
import com.dongclaw.backend.module.message.model.template.MessageTemplateRecord;
import org.springframework.stereotype.Service;

@Service
public class MessageQueryService {

    private final MessageProviderMapper messageProviderMapper;
    private final MessageConfigurationMapper messageConfigurationMapper;
    private final MessageTemplateMapper messageTemplateMapper;
    private final MessageDeliveryMapper messageDeliveryMapper;

    public MessageQueryService(
            MessageProviderMapper messageProviderMapper,
            MessageConfigurationMapper messageConfigurationMapper,
            MessageTemplateMapper messageTemplateMapper,
            MessageDeliveryMapper messageDeliveryMapper) {
        this.messageProviderMapper = messageProviderMapper;
        this.messageConfigurationMapper = messageConfigurationMapper;
        this.messageTemplateMapper = messageTemplateMapper;
        this.messageDeliveryMapper = messageDeliveryMapper;
    }

    public PageResult<MessageProviderResponse> pageProviders(PageQuery query) {
        final long total = messageProviderMapper.count();
        if (total == 0) {
            return PageResult.empty(query.pageNo(), query.pageSize());
        }
        return PageResult.of(
                messageProviderMapper.page(query).stream().map(this::toResponse).toList(),
                query.pageNo(),
                query.pageSize(),
                total);
    }

    public PageResult<MessageConfigurationResponse> pageConfigurations(PageQuery query) {
        final long total = messageConfigurationMapper.count();
        if (total == 0) {
            return PageResult.empty(query.pageNo(), query.pageSize());
        }
        return PageResult.of(
                messageConfigurationMapper.page(query).stream().map(this::toResponse).toList(),
                query.pageNo(),
                query.pageSize(),
                total);
    }

    public MessageConfigurationResponse configuration(String configurationId) {
        return toResponse(requiredConfiguration(configurationId));
    }

    public PageResult<MessageTemplateResponse> pageTemplates(PageQuery query) {
        final long total = messageTemplateMapper.count();
        if (total == 0) {
            return PageResult.empty(query.pageNo(), query.pageSize());
        }
        return PageResult.of(
                messageTemplateMapper.page(query).stream().map(this::toResponse).toList(),
                query.pageNo(),
                query.pageSize(),
                total);
    }

    public PageResult<MessageDeliveryResponse> pageDeliveries(PageQuery query) {
        final long total = messageDeliveryMapper.count();
        if (total == 0) {
            return PageResult.empty(query.pageNo(), query.pageSize());
        }
        return PageResult.of(
                messageDeliveryMapper.page(query).stream().map(this::toResponse).toList(),
                query.pageNo(),
                query.pageSize(),
                total);
    }

    MessageConfigurationRecord requiredConfiguration(String configurationId) {
        final MessageConfigurationRecord configuration =
                messageConfigurationMapper.findByPublicId(configurationId);
        if (configuration == null) {
            throw new BusinessException(
                    BusinessCode.MESSAGE_CONFIGURATION_NOT_FOUND,
                    "消息通道配置不存在");
        }
        return configuration;
    }

    MessageConfigurationResponse toResponse(MessageConfigurationRecord configuration) {
        return new MessageConfigurationResponse(
                configuration.publicId(),
                configuration.providerPublicId(),
                configuration.providerCode(),
                configuration.providerName(),
                configuration.channelType(),
                Long.toString(configuration.configurationVersion()),
                configuration.status(),
                configuration.accessKeyId(),
                configuration.credentialPublicId(),
                configuration.smsSignature(),
                configuration.loginTemplateCode(),
                configuration.bindPhoneTemplateCode(),
                configuration.securityAlertTemplateCode(),
                configuration.testPhoneMasked(),
                configuration.verificationPolicy(),
                Long.toString(configuration.unitCostMicrosYuan()),
                configuration.lastValidationCode(),
                configuration.lastValidationMessage(),
                configuration.lastValidatedAt(),
                configuration.publishedAt(),
                configuration.disabledAt(),
                Long.toString(configuration.version()),
                configuration.createdAt(),
                configuration.updatedAt());
    }

    private MessageProviderResponse toResponse(MessageProviderRecord provider) {
        final long successRateBasisPoints = provider.todayDeliveries() == 0
                ? 0
                : provider.todaySuccessfulDeliveries() * 10_000 / provider.todayDeliveries();
        return new MessageProviderResponse(
                provider.publicId(),
                provider.providerCode(),
                provider.providerName(),
                provider.channelType(),
                provider.activeConfigurationId(),
                provider.status(),
                provider.smsSignature(),
                provider.loginTemplateCode(),
                provider.lastValidatedAt(),
                Long.toString(provider.todayDeliveries()),
                Long.toString(provider.todaySuccessfulDeliveries()),
                Long.toString(successRateBasisPoints),
                Long.toString(provider.estimatedCostMicrosYuan()),
                provider.configurationVersion() == null
                        ? null
                        : Long.toString(provider.configurationVersion()),
                provider.updatedAt());
    }

    private MessageTemplateResponse toResponse(MessageTemplateRecord template) {
        return new MessageTemplateResponse(
                template.publicId(),
                template.configurationPublicId(),
                template.templatePurpose(),
                template.providerTemplateCode(),
                template.smsSignature(),
                template.reviewStatus(),
                template.providerStatusCode(),
                template.validationMessage(),
                template.lastValidatedAt(),
                template.createdAt(),
                template.updatedAt());
    }

    private MessageDeliveryResponse toResponse(MessageDeliveryRecord delivery) {
        return new MessageDeliveryResponse(
                delivery.publicId(),
                delivery.configurationPublicId(),
                delivery.providerCode(),
                delivery.templatePublicId(),
                delivery.deliveryType(),
                delivery.messagePurpose(),
                delivery.recipientMasked(),
                delivery.status(),
                delivery.providerRequestId(),
                delivery.providerMessageId(),
                delivery.providerResultCode(),
                delivery.providerResultMessage(),
                Long.toString(delivery.estimatedCostMicrosYuan()),
                delivery.requestId(),
                delivery.sentAt(),
                delivery.failedAt(),
                delivery.createdAt(),
                delivery.updatedAt());
    }
}
