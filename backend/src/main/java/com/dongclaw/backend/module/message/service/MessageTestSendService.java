package com.dongclaw.backend.module.message.service;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.security.IdentityProtection;
import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.module.auth.model.enums.AdminOperationEventType;
import com.dongclaw.backend.module.auth.model.enums.AdminResourceType;
import com.dongclaw.backend.module.auth.service.AdminOperationLogService;
import com.dongclaw.backend.module.message.mapper.MessageTemplateMapper;
import com.dongclaw.backend.module.message.model.configuration.MessageConfigurationRecord;
import com.dongclaw.backend.module.message.model.delivery.MessageDeliveryRecord;
import com.dongclaw.backend.module.message.model.enums.MessageConfigurationStatus;
import com.dongclaw.backend.module.message.model.enums.MessageDeliveryType;
import com.dongclaw.backend.module.message.model.enums.MessageTemplateReviewStatus;
import com.dongclaw.backend.module.message.model.enums.VerificationPurpose;
import com.dongclaw.backend.module.message.model.request.MessageTestSendRequest;
import com.dongclaw.backend.module.message.model.response.MessageTestSendResponse;
import com.dongclaw.backend.module.message.model.template.MessageTemplateRecord;
import com.dongclaw.backend.module.message.support.GeneratedVerificationCode;
import com.dongclaw.backend.module.message.support.PendingMessageDelivery;
import com.dongclaw.backend.module.message.support.VerificationCodeHasher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;

@Service
public class MessageTestSendService {

    private final MessageQueryService messageQueryService;
    private final MessageTemplateMapper messageTemplateMapper;
    private final MessageDeliveryService messageDeliveryService;
    private final VerificationCodeHasher verificationCodeHasher;
    private final AdminOperationLogService adminOperationLogService;

    public MessageTestSendService(
            MessageQueryService messageQueryService,
            MessageTemplateMapper messageTemplateMapper,
            MessageDeliveryService messageDeliveryService,
            VerificationCodeHasher verificationCodeHasher,
            AdminOperationLogService adminOperationLogService) {
        this.messageQueryService = messageQueryService;
        this.messageTemplateMapper = messageTemplateMapper;
        this.messageDeliveryService = messageDeliveryService;
        this.verificationCodeHasher = verificationCodeHasher;
        this.adminOperationLogService = adminOperationLogService;
    }

    @Transactional(noRollbackFor = BusinessException.class)
    public MessageTestSendResponse send(
            String configurationId,
            MessageTestSendRequest request,
            AdminPrincipal principal,
            String ipAddress) {
        final MessageConfigurationRecord configuration =
                messageQueryService.requiredConfiguration(configurationId);
        if (configuration.status() != MessageConfigurationStatus.READY_TO_PUBLISH
                && configuration.status() != MessageConfigurationStatus.ACTIVE) {
            throw new BusinessException(
                    BusinessCode.MESSAGE_CONFIGURATION_STATUS_CONFLICT,
                    "只有真实校验通过或已生效的消息配置可以测试发送");
        }
        if (!configuration.testPhoneHash().equals(
                IdentityProtection.phoneHash(request.phoneNumber()))) {
            throw new BusinessException(
                    BusinessCode.MESSAGE_TEST_RECIPIENT_FORBIDDEN,
                    "测试发送只允许使用当前配置登记的管理员测试手机号");
        }
        final MessageTemplateRecord template = messageTemplateMapper.findByConfigurationAndPurpose(
                configuration.id(), request.templatePurpose());
        if (template == null || template.reviewStatus() != MessageTemplateReviewStatus.APPROVED) {
            throw new BusinessException(BusinessCode.SMS_TEMPLATE_INVALID, "测试短信模板不可用");
        }
        final GeneratedVerificationCode content = verificationCodeHasher.generate(
                configuration.verificationCodeLength(),
                configuration.testPhoneHash(),
                VerificationPurpose.LOGIN);
        final MessageDeliveryRecord delivered;
        try {
            final PendingMessageDelivery pending = messageDeliveryService.createPending(
                    configuration,
                    template,
                    MessageDeliveryType.ADMIN_TEST,
                    request.phoneNumber(),
                    IdentityProtection.ipHash(ipAddress));
            delivered = messageDeliveryService.sendPending(
                    configuration,
                    template,
                    pending,
                    request.phoneNumber(),
                    content.value());
        } finally {
            Arrays.fill(content.value(), '\0');
        }
        adminOperationLogService.recordSuccess(
                principal.administratorId(),
                AdminOperationEventType.MESSAGE_TEST_SENT,
                AdminResourceType.MESSAGE_DELIVERY,
                delivered.publicId(),
                ipAddress);
        return new MessageTestSendResponse(
                delivered.publicId(),
                delivered.recipientMasked(),
                delivered.status(),
                delivered.providerRequestId(),
                delivered.providerMessageId(),
                Long.toString(delivered.estimatedCostMicrosYuan()),
                delivered.sentAt());
    }
}
