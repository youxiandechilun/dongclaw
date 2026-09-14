package com.dongclaw.backend.module.message.service;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.security.IdentityProtection;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.module.message.mapper.MessageConfigurationMapper;
import com.dongclaw.backend.module.message.mapper.MessageTemplateMapper;
import com.dongclaw.backend.module.message.mapper.VerificationCodeMapper;
import com.dongclaw.backend.module.message.model.configuration.MessageConfigurationRecord;
import com.dongclaw.backend.module.message.model.delivery.MessageDeliveryRecord;
import com.dongclaw.backend.module.message.model.enums.MessageDeliveryType;
import com.dongclaw.backend.module.message.model.enums.MessageTemplateReviewStatus;
import com.dongclaw.backend.module.message.model.enums.VerificationPurpose;
import com.dongclaw.backend.module.message.model.exception.VerificationCodeException;
import com.dongclaw.backend.module.message.model.request.SendVerificationCodeRequest;
import com.dongclaw.backend.module.message.model.response.SendVerificationCodeResponse;
import com.dongclaw.backend.module.message.model.template.MessageTemplateRecord;
import com.dongclaw.backend.module.message.model.verification.VerificationCodeCreation;
import com.dongclaw.backend.module.message.model.verification.VerificationCodeRecord;
import com.dongclaw.backend.module.message.support.GeneratedVerificationCode;
import com.dongclaw.backend.module.message.support.PendingMessageDelivery;
import com.dongclaw.backend.module.message.support.VerificationCodeHasher;
import com.dongclaw.backend.module.security.model.enums.SecurityEventEnums.RiskEventType;
import com.dongclaw.backend.module.security.model.enums.SecurityRiskLevel;
import com.dongclaw.backend.module.security.service.SecurityEventService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Arrays;

@Service
public class VerificationCodeService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    private final MessageConfigurationMapper messageConfigurationMapper;
    private final MessageTemplateMapper messageTemplateMapper;
    private final VerificationCodeMapper verificationCodeMapper;
    private final MessageDeliveryService messageDeliveryService;
    private final VerificationCodeHasher verificationCodeHasher;
    private final PublicIdGenerator publicIdGenerator;
    private final SecurityEventService securityEventService;

    public VerificationCodeService(
            MessageConfigurationMapper messageConfigurationMapper,
            MessageTemplateMapper messageTemplateMapper,
            VerificationCodeMapper verificationCodeMapper,
            MessageDeliveryService messageDeliveryService,
            VerificationCodeHasher verificationCodeHasher,
            PublicIdGenerator publicIdGenerator,
            SecurityEventService securityEventService) {
        this.messageConfigurationMapper = messageConfigurationMapper;
        this.messageTemplateMapper = messageTemplateMapper;
        this.verificationCodeMapper = verificationCodeMapper;
        this.messageDeliveryService = messageDeliveryService;
        this.verificationCodeHasher = verificationCodeHasher;
        this.publicIdGenerator = publicIdGenerator;
        this.securityEventService = securityEventService;
    }

    @Transactional(noRollbackFor = BusinessException.class)
    public SendVerificationCodeResponse send(
            SendVerificationCodeRequest request,
            String ipAddress) {
        final MessageConfigurationRecord configuration =
                messageConfigurationMapper.findActiveForUpdate();
        if (configuration == null) {
            throw new BusinessException(
                    BusinessCode.MESSAGE_PROVIDER_UNAVAILABLE,
                    "当前没有已生效且真实校验通过的短信通道");
        }
        final String phoneNumber = request.phoneNumber().strip();
        final String recipientHash = IdentityProtection.phoneHash(phoneNumber);
        final String requestIpHash = IdentityProtection.ipHash(ipAddress);
        final OffsetDateTime now = OffsetDateTime.now(BUSINESS_ZONE);
        enforceRateLimits(
                configuration, recipientHash, requestIpHash,
                IdentityProtection.maskPhone(phoneNumber), IdentityProtection.maskIp(ipAddress), now);
        final MessageTemplateRecord template = requiredApprovedTemplate(
                configuration.id(), request.purpose());
        final GeneratedVerificationCode code = verificationCodeHasher.generate(
                configuration.verificationCodeLength(),
                recipientHash,
                request.purpose());
        final OffsetDateTime expiresAt = now.plusSeconds(configuration.verificationExpiresSeconds());
        try {
            final PendingMessageDelivery delivery = messageDeliveryService.createPending(
                    configuration,
                    template,
                    MessageDeliveryType.VERIFICATION_CODE,
                    phoneNumber,
                    requestIpHash);
            insertVerification(
                    configuration,
                    request,
                    delivery,
                    recipientHash,
                    requestIpHash,
                    code,
                    expiresAt);
            try {
                messageDeliveryService.sendPending(
                        configuration, template, delivery, phoneNumber, code.value());
                verificationCodeMapper.consumePrevious(
                        recipientHash,
                        request.purpose(),
                        delivery.id(),
                        now);
            } catch (BusinessException exception) {
                final Long verificationId = verificationCodeMapper.findIdByDeliveryId(delivery.id());
                if (verificationId == null || verificationCodeMapper.consume(verificationId, now) != 1) {
                    throw new IllegalStateException("验证码发送失败状态写入异常", exception);
                }
                throw exception;
            }
        } finally {
            Arrays.fill(code.value(), '\0');
        }
        return new SendVerificationCodeResponse(
                IdentityProtection.maskPhone(phoneNumber),
                configuration.resendAfterSeconds(),
                expiresAt);
    }

    @Transactional(noRollbackFor = BusinessException.class)
    public void verifyAndConsume(
            String phoneNumber,
            VerificationPurpose purpose,
            String candidateCode) {
        final String recipientHash = IdentityProtection.phoneHash(phoneNumber.strip());
        final VerificationCodeRecord verification =
                verificationCodeMapper.findLatestUsableForUpdate(recipientHash, purpose);
        if (verification == null) {
            throw invalid("验证码不存在或已经使用");
        }
        final OffsetDateTime now = OffsetDateTime.now(BUSINESS_ZONE);
        if (verification.lockedUntil() != null && verification.lockedUntil().isAfter(now)) {
            recordVerificationRisk(verification, BusinessCode.VERIFICATION_CODE_LOCKED);
            throw new VerificationCodeException(
                    BusinessCode.VERIFICATION_CODE_LOCKED,
                    "验证码校验已临时锁定，请稍后重试");
        }
        if (!verification.expiresAt().isAfter(now)) {
            verificationCodeMapper.consume(verification.id(), now);
            throw new VerificationCodeException(
                    BusinessCode.VERIFICATION_CODE_EXPIRED,
                    "验证码已经过期，请重新获取");
        }
        final char[] candidate = candidateCode.toCharArray();
        final boolean matches;
        try {
            matches = verificationCodeHasher.matches(
                    candidate,
                    verification.codeSalt(),
                    verification.recipientHash(),
                    verification.purpose(),
                    verification.codeDigest());
        } finally {
            Arrays.fill(candidate, '\0');
        }
        if (!matches) {
            recordFailure(verification, now);
        }
        if (verificationCodeMapper.consume(verification.id(), now) != 1) {
            throw invalid("验证码状态已经变化，请重新获取");
        }
    }

    private void enforceRateLimits(
            MessageConfigurationRecord configuration,
            String recipientHash,
            String requestIpHash,
            String recipientMasked,
            String ipAddressMasked,
            OffsetDateTime now) {
        final OffsetDateTime latestSentAt = verificationCodeMapper.findLatestSentAt(recipientHash);
        if (latestSentAt != null
                && Duration.between(latestSentAt, now).getSeconds() < configuration.resendAfterSeconds()) {
            throw rateLimited("PHONE", recipientMasked, "验证码发送过于频繁，请等待重发倒计时结束");
        }
        if (verificationCodeMapper.countSentByRecipientSince(recipientHash, now.minusHours(1))
                >= configuration.phoneHourlyLimit()
                || verificationCodeMapper.countSentByRecipientSince(recipientHash, now.minusDays(1))
                >= configuration.phoneDailyLimit()) {
            throw rateLimited("PHONE", recipientMasked, "该手机号的验证码发送次数已达到限制");
        }
        if (verificationCodeMapper.countSentByIpSince(requestIpHash, now.minusHours(1))
                >= configuration.ipHourlyLimit()
                || verificationCodeMapper.countSentByIpSince(requestIpHash, now.minusDays(1))
                >= configuration.ipDailyLimit()) {
            throw rateLimited("IP", ipAddressMasked, "当前网络来源的验证码发送次数已达到限制");
        }
    }

    private MessageTemplateRecord requiredApprovedTemplate(
            long configurationId,
            VerificationPurpose purpose) {
        final MessageTemplateRecord template = messageTemplateMapper.findByConfigurationAndPurpose(
                configurationId,
                purpose.templatePurpose());
        if (template == null || template.reviewStatus() != MessageTemplateReviewStatus.APPROVED) {
            throw new BusinessException(
                    BusinessCode.SMS_TEMPLATE_INVALID,
                    "当前验证码模板不可用");
        }
        return template;
    }

    private void insertVerification(
            MessageConfigurationRecord configuration,
            SendVerificationCodeRequest request,
            PendingMessageDelivery delivery,
            String recipientHash,
            String requestIpHash,
            GeneratedVerificationCode code,
            OffsetDateTime expiresAt) {
        final VerificationCodeCreation creation = new VerificationCodeCreation(
                publicIdGenerator.generate(),
                delivery.id(),
                configuration.id(),
                request.purpose(),
                recipientHash,
                IdentityProtection.maskPhone(request.phoneNumber()),
                requestIpHash,
                code.digest(),
                code.salt(),
                configuration.maxVerificationFailures(),
                configuration.verificationLockSeconds(),
                expiresAt);
        if (verificationCodeMapper.insert(creation) != 1) {
            throw new IllegalStateException("验证码摘要写入异常");
        }
    }

    private void recordFailure(VerificationCodeRecord verification, OffsetDateTime now) {
        final OffsetDateTime lockedUntil = now.plusSeconds(verification.lockSeconds());
        if (verificationCodeMapper.recordFailure(verification.id(), lockedUntil) != 1) {
            throw invalid("验证码状态已经变化，请重新获取");
        }
        if (verification.failedAttempts() + 1 >= verification.maxFailedAttempts()) {
            recordVerificationRisk(verification, BusinessCode.VERIFICATION_CODE_LOCKED);
            throw new VerificationCodeException(
                    BusinessCode.VERIFICATION_CODE_LOCKED,
                    "验证码校验失败次数已达到限制，请稍后重试");
        }
        throw invalid("验证码不正确");
    }

    private BusinessException rateLimited(
            String subjectType, String subjectReference, String message) {
        securityEventService.recordRisk(
                RiskEventType.VERIFICATION_RATE_LIMIT, SecurityRiskLevel.MEDIUM,
                subjectType, subjectReference, BusinessCode.VERIFICATION_RATE_LIMITED, null);
        return new BusinessException(BusinessCode.VERIFICATION_RATE_LIMITED, message);
    }

    private void recordVerificationRisk(
            VerificationCodeRecord verification, String businessCode) {
        securityEventService.recordRisk(
                RiskEventType.VERIFICATION_LOCKED, SecurityRiskLevel.HIGH,
                "PHONE", verification.recipientMasked(), businessCode,
                verification.publicId());
    }

    private VerificationCodeException invalid(String message) {
        return new VerificationCodeException(BusinessCode.VERIFICATION_CODE_INVALID, message);
    }
}
