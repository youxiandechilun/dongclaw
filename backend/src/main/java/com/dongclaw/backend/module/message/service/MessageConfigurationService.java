package com.dongclaw.backend.module.message.service;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.security.IdentityProtection;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.module.auth.model.enums.AdminOperationEventType;
import com.dongclaw.backend.module.auth.model.enums.AdminResourceType;
import com.dongclaw.backend.module.auth.service.AdminOperationLogService;
import com.dongclaw.backend.module.message.mapper.MessageConfigurationMapper;
import com.dongclaw.backend.module.message.mapper.MessageProviderMapper;
import com.dongclaw.backend.module.message.mapper.MessageTemplateMapper;
import com.dongclaw.backend.module.message.model.configuration.MessageConfigurationCreation;
import com.dongclaw.backend.module.message.model.configuration.MessageConfigurationRecord;
import com.dongclaw.backend.module.message.model.configuration.MessageConfigurationUpdate;
import com.dongclaw.backend.module.message.model.enums.MessageConfigurationStatus;
import com.dongclaw.backend.module.message.model.enums.MessageProviderCode;
import com.dongclaw.backend.module.message.model.enums.MessageTemplatePurpose;
import com.dongclaw.backend.module.message.model.enums.MessageTemplateReviewStatus;
import com.dongclaw.backend.module.message.model.provider.MessageProviderCatalogRecord;
import com.dongclaw.backend.module.message.model.request.MessageConfigurationCreateRequest;
import com.dongclaw.backend.module.message.model.request.MessageConfigurationUpdateRequest;
import com.dongclaw.backend.module.message.model.response.MessageConfigurationResponse;
import com.dongclaw.backend.module.message.model.template.MessageTemplateCreation;
import com.dongclaw.backend.module.message.model.template.MessageTemplateRecord;
import com.dongclaw.backend.module.security.model.enums.SecurityCredentialPurpose;
import com.dongclaw.backend.module.security.service.SecurityCredentialService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Arrays;

@Service
public class MessageConfigurationService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    private final MessageProviderMapper messageProviderMapper;
    private final MessageConfigurationMapper messageConfigurationMapper;
    private final MessageTemplateMapper messageTemplateMapper;
    private final MessageQueryService messageQueryService;
    private final SecurityCredentialService securityCredentialService;
    private final AdminOperationLogService adminOperationLogService;
    private final PublicIdGenerator publicIdGenerator;

    public MessageConfigurationService(
            MessageProviderMapper messageProviderMapper,
            MessageConfigurationMapper messageConfigurationMapper,
            MessageTemplateMapper messageTemplateMapper,
            MessageQueryService messageQueryService,
            SecurityCredentialService securityCredentialService,
            AdminOperationLogService adminOperationLogService,
            PublicIdGenerator publicIdGenerator) {
        this.messageProviderMapper = messageProviderMapper;
        this.messageConfigurationMapper = messageConfigurationMapper;
        this.messageTemplateMapper = messageTemplateMapper;
        this.messageQueryService = messageQueryService;
        this.securityCredentialService = securityCredentialService;
        this.adminOperationLogService = adminOperationLogService;
        this.publicIdGenerator = publicIdGenerator;
    }

    @Transactional
    public MessageConfigurationResponse create(
            MessageConfigurationCreateRequest request,
            AdminPrincipal principal,
            String ipAddress) {
        validateCredential(request.credentialId());
        final MessageProviderCatalogRecord provider = ensureProvider(request.providerCode());
        final String publicId = publicIdGenerator.generate();
        final String phoneNumber = request.testPhoneNumber().strip();
        final MessageConfigurationCreation creation = new MessageConfigurationCreation(
                publicId,
                provider.id(),
                messageConfigurationMapper.maxConfigurationVersion(provider.id()) + 1,
                MessageConfigurationStatus.DRAFT,
                request.accessKeyId().strip(),
                request.credentialId(),
                request.smsSignature().strip(),
                request.loginTemplateCode(),
                request.bindPhoneTemplateCode(),
                request.securityAlertTemplateCode(),
                phoneNumber,
                IdentityProtection.maskPhone(phoneNumber),
                IdentityProtection.phoneHash(phoneNumber),
                request.verificationPolicy().toPolicy(),
                request.unitCostMicrosYuan(),
                principal.administratorId());
        if (messageConfigurationMapper.insert(creation) != 1) {
            throw new IllegalStateException("消息通道配置写入异常");
        }
        final MessageConfigurationRecord configuration = messageQueryService.requiredConfiguration(publicId);
        createTemplates(configuration);
        adminOperationLogService.recordSuccess(
                principal.administratorId(),
                AdminOperationEventType.MESSAGE_CONFIGURATION_CREATED,
                AdminResourceType.MESSAGE_CONFIGURATION,
                publicId,
                ipAddress);
        return messageQueryService.toResponse(configuration);
    }

    @Transactional
    public MessageConfigurationResponse update(
            String configurationId,
            MessageConfigurationUpdateRequest request,
            AdminPrincipal principal,
            String ipAddress) {
        validateCredential(request.credentialId());
        final MessageConfigurationRecord current = messageQueryService.requiredConfiguration(configurationId);
        if (current.status() != MessageConfigurationStatus.DRAFT) {
            throw statusConflict("只有草稿状态的消息通道配置可以修改");
        }
        final String phoneNumber = request.testPhoneNumber().strip();
        final MessageConfigurationUpdate update = new MessageConfigurationUpdate(
                current.id(),
                request.accessKeyId().strip(),
                request.credentialId(),
                request.smsSignature().strip(),
                request.loginTemplateCode(),
                request.bindPhoneTemplateCode(),
                request.securityAlertTemplateCode(),
                phoneNumber,
                IdentityProtection.maskPhone(phoneNumber),
                IdentityProtection.phoneHash(phoneNumber),
                request.verificationPolicy().toPolicy(),
                request.unitCostMicrosYuan(),
                parseVersion(request.version()));
        if (messageConfigurationMapper.updateDraft(update) != 1) {
            throw versionConflict();
        }
        resetTemplates(current.id(), request);
        adminOperationLogService.recordSuccess(
                principal.administratorId(),
                AdminOperationEventType.MESSAGE_CONFIGURATION_UPDATED,
                AdminResourceType.MESSAGE_CONFIGURATION,
                configurationId,
                ipAddress);
        return messageQueryService.configuration(configurationId);
    }

    @Transactional
    public MessageConfigurationResponse publish(
            String configurationId,
            AdminPrincipal principal,
            String ipAddress) {
        final MessageConfigurationRecord current = messageQueryService.requiredConfiguration(configurationId);
        if (current.status() != MessageConfigurationStatus.READY_TO_PUBLISH) {
            throw statusConflict("只有真实校验通过的消息通道配置可以发布");
        }
        validateCredential(current.credentialPublicId());
        requireApprovedTemplates(current.id());
        final OffsetDateTime now = OffsetDateTime.now(BUSINESS_ZONE);
        messageConfigurationMapper.disableOtherActive(current.providerId(), current.id(), now);
        if (messageConfigurationMapper.publish(current.id(), current.version(), now) != 1) {
            throw versionConflict();
        }
        adminOperationLogService.recordSuccess(
                principal.administratorId(),
                AdminOperationEventType.MESSAGE_CONFIGURATION_PUBLISHED,
                AdminResourceType.MESSAGE_CONFIGURATION,
                configurationId,
                ipAddress);
        return messageQueryService.configuration(configurationId);
    }

    @Transactional
    public MessageConfigurationResponse disable(
            String configurationId,
            AdminPrincipal principal,
            String ipAddress) {
        final MessageConfigurationRecord current = messageQueryService.requiredConfiguration(configurationId);
        if (current.status() != MessageConfigurationStatus.ACTIVE) {
            throw statusConflict("只有生效中的消息通道配置可以停用");
        }
        if (messageConfigurationMapper.disable(
                current.id(), current.version(), OffsetDateTime.now(BUSINESS_ZONE)) != 1) {
            throw versionConflict();
        }
        adminOperationLogService.recordSuccess(
                principal.administratorId(),
                AdminOperationEventType.MESSAGE_CONFIGURATION_DISABLED,
                AdminResourceType.MESSAGE_CONFIGURATION,
                configurationId,
                ipAddress);
        return messageQueryService.configuration(configurationId);
    }

    private MessageProviderCatalogRecord ensureProvider(MessageProviderCode providerCode) {
        messageProviderMapper.ensure(
                publicIdGenerator.generate(),
                providerCode,
                providerCode.displayName(),
                providerCode.channelType());
        final MessageProviderCatalogRecord provider =
                messageProviderMapper.findByCodeForUpdate(providerCode);
        if (provider == null) {
            throw new IllegalStateException("消息供应商目录无法读取");
        }
        return provider;
    }

    private void createTemplates(MessageConfigurationRecord configuration) {
        insertTemplate(configuration, MessageTemplatePurpose.LOGIN_VERIFICATION,
                configuration.loginTemplateCode());
        insertTemplate(configuration, MessageTemplatePurpose.BIND_PHONE,
                configuration.bindPhoneTemplateCode());
        insertTemplate(configuration, MessageTemplatePurpose.SECURITY_ALERT,
                configuration.securityAlertTemplateCode());
    }

    private void insertTemplate(
            MessageConfigurationRecord configuration,
            MessageTemplatePurpose purpose,
            String templateCode) {
        final MessageTemplateCreation creation = new MessageTemplateCreation(
                publicIdGenerator.generate(),
                configuration.id(),
                purpose,
                templateCode,
                configuration.smsSignature(),
                MessageTemplateReviewStatus.UNKNOWN);
        if (messageTemplateMapper.insert(creation) != 1) {
            throw new IllegalStateException("消息模板快照写入异常");
        }
    }

    private void resetTemplates(long configurationId, MessageConfigurationUpdateRequest request) {
        resetTemplate(configurationId, MessageTemplatePurpose.LOGIN_VERIFICATION,
                request.loginTemplateCode(), request.smsSignature());
        resetTemplate(configurationId, MessageTemplatePurpose.BIND_PHONE,
                request.bindPhoneTemplateCode(), request.smsSignature());
        resetTemplate(configurationId, MessageTemplatePurpose.SECURITY_ALERT,
                request.securityAlertTemplateCode(), request.smsSignature());
    }

    private void resetTemplate(
            long configurationId,
            MessageTemplatePurpose purpose,
            String templateCode,
            String signature) {
        if (messageTemplateMapper.resetDefinition(
                configurationId, purpose, templateCode, signature.strip()) != 1) {
            throw new IllegalStateException("消息模板快照更新异常");
        }
    }

    private void requireApprovedTemplates(long configurationId) {
        for (MessageTemplatePurpose purpose : MessageTemplatePurpose.values()) {
            final MessageTemplateRecord template =
                    messageTemplateMapper.findByConfigurationAndPurpose(configurationId, purpose);
            if (template == null || template.reviewStatus() != MessageTemplateReviewStatus.APPROVED) {
                throw new BusinessException(
                        BusinessCode.SMS_TEMPLATE_INVALID,
                        "短信模板尚未全部通过真实供应商校验");
            }
        }
    }

    private void validateCredential(String credentialId) {
        final char[] secret = securityCredentialService.resolveActive(
                credentialId,
                SecurityCredentialPurpose.MESSAGE_PROVIDER_SECRET);
        Arrays.fill(secret, '\0');
    }

    private long parseVersion(String version) {
        try {
            return Long.parseLong(version);
        } catch (NumberFormatException exception) {
            throw new BusinessException(
                    BusinessCode.COMMON_VALIDATION_FAILED,
                    "版本号超出允许范围");
        }
    }

    private BusinessException statusConflict(String message) {
        return new BusinessException(BusinessCode.MESSAGE_CONFIGURATION_STATUS_CONFLICT, message);
    }

    private BusinessException versionConflict() {
        return new BusinessException(
                BusinessCode.COMMON_VERSION_CONFLICT,
                "消息通道配置已被其他操作修改，请刷新后重试");
    }
}
