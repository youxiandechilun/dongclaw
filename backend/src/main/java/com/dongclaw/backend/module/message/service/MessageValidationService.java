package com.dongclaw.backend.module.message.service;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.module.auth.model.enums.AdminOperationEventType;
import com.dongclaw.backend.module.auth.model.enums.AdminResourceType;
import com.dongclaw.backend.module.auth.service.AdminOperationLogService;
import com.dongclaw.backend.module.message.mapper.MessageConfigurationMapper;
import com.dongclaw.backend.module.message.mapper.MessageTemplateMapper;
import com.dongclaw.backend.module.message.model.configuration.MessageConfigurationRecord;
import com.dongclaw.backend.module.message.model.enums.MessageConfigurationStatus;
import com.dongclaw.backend.module.message.model.enums.MessageTemplatePurpose;
import com.dongclaw.backend.module.message.model.enums.MessageTemplateReviewStatus;
import com.dongclaw.backend.module.message.model.response.MessageConfigurationResponse;
import com.dongclaw.backend.module.message.provider.AliyunSmsClient;
import com.dongclaw.backend.module.message.provider.MessageProviderCommunicationException;
import com.dongclaw.backend.module.message.provider.model.ProviderReviewResult;
import com.dongclaw.backend.module.security.model.enums.SecurityCredentialPurpose;
import com.dongclaw.backend.module.security.service.SecurityCredentialService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Arrays;

@Service
public class MessageValidationService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    private final MessageConfigurationMapper messageConfigurationMapper;
    private final MessageTemplateMapper messageTemplateMapper;
    private final MessageQueryService messageQueryService;
    private final SecurityCredentialService securityCredentialService;
    private final AliyunSmsClient aliyunSmsClient;
    private final AdminOperationLogService adminOperationLogService;

    public MessageValidationService(
            MessageConfigurationMapper messageConfigurationMapper,
            MessageTemplateMapper messageTemplateMapper,
            MessageQueryService messageQueryService,
            SecurityCredentialService securityCredentialService,
            AliyunSmsClient aliyunSmsClient,
            AdminOperationLogService adminOperationLogService) {
        this.messageConfigurationMapper = messageConfigurationMapper;
        this.messageTemplateMapper = messageTemplateMapper;
        this.messageQueryService = messageQueryService;
        this.securityCredentialService = securityCredentialService;
        this.aliyunSmsClient = aliyunSmsClient;
        this.adminOperationLogService = adminOperationLogService;
    }

    @Transactional(noRollbackFor = BusinessException.class)
    public MessageConfigurationResponse validate(
            String configurationId,
            AdminPrincipal principal,
            String ipAddress) {
        final MessageConfigurationRecord configuration =
                messageQueryService.requiredConfiguration(configurationId);
        if (configuration.status() != MessageConfigurationStatus.DRAFT
                && configuration.status() != MessageConfigurationStatus.ERROR) {
            throw new BusinessException(
                    BusinessCode.MESSAGE_CONFIGURATION_STATUS_CONFLICT,
                    "只有草稿或校验失败的消息通道配置可以重新校验");
        }
        final char[] secret = securityCredentialService.resolveActive(
                configuration.credentialPublicId(),
                SecurityCredentialPurpose.MESSAGE_PROVIDER_SECRET);
        try {
            startValidation(configuration);
            validateWithProvider(configuration, secret);
        } catch (MessageProviderCommunicationException exception) {
            completeError(configuration.id(), "PROVIDER_COMMUNICATION_FAILURE", "短信供应商连接失败");
            throw new BusinessException(
                    BusinessCode.MESSAGE_PROVIDER_UNAVAILABLE,
                    "无法完成短信供应商真实校验，请稍后重试");
        } finally {
            Arrays.fill(secret, '\0');
        }
        completeSuccess(configuration.id());
        adminOperationLogService.recordSuccess(
                principal.administratorId(),
                AdminOperationEventType.MESSAGE_CONFIGURATION_VALIDATED,
                AdminResourceType.MESSAGE_CONFIGURATION,
                configurationId,
                ipAddress);
        return messageQueryService.configuration(configurationId);
    }

    private void startValidation(MessageConfigurationRecord configuration) {
        if (messageConfigurationMapper.updateStatus(
                configuration.id(),
                configuration.status(),
                MessageConfigurationStatus.VALIDATING,
                configuration.version()) != 1) {
            throw new BusinessException(
                    BusinessCode.COMMON_VERSION_CONFLICT,
                    "消息通道配置已被其他操作修改，请刷新后重试");
        }
    }

    private void validateWithProvider(MessageConfigurationRecord configuration, char[] secret) {
        final ProviderReviewResult sign = aliyunSmsClient.querySign(
                configuration.accessKeyId(), secret, configuration.smsSignature());
        if (!sign.approved()) {
            completeError(configuration.id(), sign.providerCode(), sign.safeMessage());
            throw new BusinessException(
                    sign.status() == MessageTemplateReviewStatus.ERROR
                            ? BusinessCode.MESSAGE_PROVIDER_UNAVAILABLE
                            : BusinessCode.SMS_SIGNATURE_INVALID,
                    "短信签名未通过真实供应商校验");
        }
        validateTemplate(configuration, MessageTemplatePurpose.LOGIN_VERIFICATION,
                configuration.loginTemplateCode(), secret);
        validateTemplate(configuration, MessageTemplatePurpose.BIND_PHONE,
                configuration.bindPhoneTemplateCode(), secret);
        validateTemplate(configuration, MessageTemplatePurpose.SECURITY_ALERT,
                configuration.securityAlertTemplateCode(), secret);
    }

    private void validateTemplate(
            MessageConfigurationRecord configuration,
            MessageTemplatePurpose purpose,
            String templateCode,
            char[] secret) {
        final ProviderReviewResult result = aliyunSmsClient.queryTemplate(
                configuration.accessKeyId(), secret, templateCode);
        if (messageTemplateMapper.updateReview(
                configuration.id(),
                purpose,
                result.status(),
                result.providerCode(),
                result.safeMessage(),
                OffsetDateTime.now(BUSINESS_ZONE)) != 1) {
            throw new IllegalStateException("消息模板真实校验结果写入异常");
        }
        if (!result.approved()) {
            completeError(configuration.id(), result.providerCode(), result.safeMessage());
            throw new BusinessException(
                    result.status() == MessageTemplateReviewStatus.ERROR
                            ? BusinessCode.MESSAGE_PROVIDER_UNAVAILABLE
                            : BusinessCode.SMS_TEMPLATE_INVALID,
                    "短信模板未通过真实供应商校验");
        }
    }

    private void completeSuccess(long configurationId) {
        if (messageConfigurationMapper.completeValidation(
                configurationId,
                MessageConfigurationStatus.READY_TO_PUBLISH,
                "OK",
                "短信供应商、签名和三个模板均已通过真实校验",
                OffsetDateTime.now(BUSINESS_ZONE)) != 1) {
            throw new IllegalStateException("消息通道配置校验状态写入异常");
        }
    }

    private void completeError(long configurationId, String code, String message) {
        if (messageConfigurationMapper.completeValidation(
                configurationId,
                MessageConfigurationStatus.ERROR,
                code,
                message,
                OffsetDateTime.now(BUSINESS_ZONE)) != 1) {
            throw new IllegalStateException("消息通道配置失败状态写入异常");
        }
    }
}
