package com.dongclaw.backend.module.payment.service;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.module.auth.model.enums.AdminOperationEventType;
import com.dongclaw.backend.module.auth.model.enums.AdminResourceType;
import com.dongclaw.backend.module.auth.service.AdminOperationLogService;
import com.dongclaw.backend.module.payment.mapper.PaymentConfigurationMapper;
import com.dongclaw.backend.module.payment.model.configuration.PaymentChannelCode;
import com.dongclaw.backend.module.payment.model.configuration.PaymentChannelRecord;
import com.dongclaw.backend.module.payment.model.configuration.PaymentConfigurationCreation;
import com.dongclaw.backend.module.payment.model.configuration.PaymentConfigurationRecord;
import com.dongclaw.backend.module.payment.model.configuration.PaymentConfigurationStatus;
import com.dongclaw.backend.module.payment.model.configuration.PaymentEnvironment;
import com.dongclaw.backend.module.payment.model.configuration.PaymentConfigurationUpdate;
import com.dongclaw.backend.module.payment.model.request.PaymentConfigurationCreateRequest;
import com.dongclaw.backend.module.payment.model.request.PaymentConfigurationUpdateRequest;
import com.dongclaw.backend.module.payment.model.response.PaymentConfigurationResponse;
import com.dongclaw.backend.module.payment.provider.PaymentProviderCommunicationException;
import com.dongclaw.backend.module.payment.provider.PaymentValidationResult;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.HexFormat;
import java.util.List;

@Service
public class PaymentConfigurationService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    private final PaymentConfigurationMapper configurationMapper;
    private final PaymentProviderValidationService providerValidationService;
    private final AdminOperationLogService operationLogService;
    private final PublicIdGenerator publicIdGenerator;

    public PaymentConfigurationService(
            PaymentConfigurationMapper configurationMapper,
            PaymentProviderValidationService providerValidationService,
            AdminOperationLogService operationLogService,
            PublicIdGenerator publicIdGenerator) {
        this.configurationMapper = configurationMapper;
        this.providerValidationService = providerValidationService;
        this.operationLogService = operationLogService;
        this.publicIdGenerator = publicIdGenerator;
    }

    public PageResult<PaymentConfigurationResponse> page(PageQuery query) {
        final long total = configurationMapper.count();
        if (total == 0) {
            return PageResult.empty(query.pageNo(), query.pageSize());
        }
        return PageResult.of(
                configurationMapper.page(query).stream().map(this::response).toList(),
                query.pageNo(),
                query.pageSize(),
                total);
    }

    public PaymentConfigurationResponse detail(String configurationId) {
        return response(required(configurationId));
    }

    @Transactional
    public PaymentConfigurationResponse create(
            PaymentConfigurationCreateRequest request,
            AdminPrincipal principal,
            String ipAddress) {
        validateStructure(request.channelCode(), request.environment(), request.merchantId(),
                request.merchantSerialNumber(), request.apiSecretCredentialId(), request.notifyUri(),
                request.certificateExpiresAt());
        final PaymentChannelRecord channel = ensureChannel(request.channelCode());
        final String publicId = publicIdGenerator.generate();
        final PaymentConfigurationCreation creation = new PaymentConfigurationCreation(
                publicId,
                channel.id(),
                configurationMapper.maxVersionForUpdate(channel.id()) + 1,
                PaymentConfigurationStatus.DRAFT,
                request.environment(),
                request.appId().strip(),
                normalize(request.merchantId()),
                normalize(request.merchantSerialNumber()),
                request.privateKeyCredentialId(),
                request.apiSecretCredentialId(),
                request.providerPublicKey().strip(),
                request.notifyUri().strip(),
                request.createOrderEnabled(),
                request.refundEnabled(),
                request.certificateExpiresAt(),
                principal.administratorId());
        if (configurationMapper.insert(creation) != 1) {
            throw new IllegalStateException("支付配置写入异常");
        }
        record(principal, AdminOperationEventType.PAYMENT_CONFIGURATION_CREATED, publicId, ipAddress);
        return detail(publicId);
    }

    @Transactional
    public PaymentConfigurationResponse update(
            String configurationId,
            PaymentConfigurationUpdateRequest request,
            AdminPrincipal principal,
            String ipAddress) {
        final PaymentConfigurationRecord current = required(configurationId);
        if (current.status() != PaymentConfigurationStatus.DRAFT) {
            throw invalid("只有草稿状态的支付配置可以修改");
        }
        validateStructure(current.channelCode(), request.environment(), request.merchantId(),
                request.merchantSerialNumber(), request.apiSecretCredentialId(), request.notifyUri(),
                request.certificateExpiresAt());
        final PaymentConfigurationUpdate update = new PaymentConfigurationUpdate(
                current.id(),
                request.environment(),
                request.appId().strip(),
                normalize(request.merchantId()),
                normalize(request.merchantSerialNumber()),
                request.privateKeyCredentialId(),
                request.apiSecretCredentialId(),
                request.providerPublicKey().strip(),
                request.notifyUri().strip(),
                request.createOrderEnabled(),
                request.refundEnabled(),
                request.certificateExpiresAt(),
                parseVersion(request.version()));
        if (configurationMapper.updateDraft(update) != 1) {
            throw versionConflict();
        }
        record(principal, AdminOperationEventType.PAYMENT_CONFIGURATION_UPDATED,
                configurationId, ipAddress);
        return detail(configurationId);
    }

    @Transactional(noRollbackFor = BusinessException.class)
    public PaymentConfigurationResponse validate(
            String configurationId,
            AdminPrincipal principal,
            String ipAddress) {
        final PaymentConfigurationRecord current = required(configurationId);
        if (current.status() != PaymentConfigurationStatus.DRAFT
                && current.status() != PaymentConfigurationStatus.ERROR) {
            throw invalid("只有草稿或校验失败的支付配置可以重新校验");
        }
        if (configurationMapper.updateStatus(
                current.id(), current.status(), PaymentConfigurationStatus.VALIDATING,
                current.version()) != 1) {
            throw versionConflict();
        }
        final PaymentValidationResult result;
        try {
            result = providerValidationService.validate(current);
        } catch (BusinessException exception) {
            completeValidation(current.id(), PaymentConfigurationStatus.ERROR,
                    exception.code(), exception.getMessage());
            throw exception;
        } catch (PaymentProviderCommunicationException exception) {
            completeValidation(current.id(), PaymentConfigurationStatus.ERROR,
                    "PAYMENT_PROVIDER_COMMUNICATION_FAILED", "支付供应商连接或响应校验失败");
            throw new BusinessException(
                    BusinessCode.PAYMENT_CHANNEL_UNAVAILABLE,
                    "支付供应商连接或响应校验失败");
        }
        if (!result.valid()) {
            completeValidation(current.id(), PaymentConfigurationStatus.ERROR,
                    result.providerCode(), result.message());
            throw invalid(result.message());
        }
        completeValidation(current.id(), PaymentConfigurationStatus.READY_TO_PUBLISH,
                result.providerCode(), result.message());
        record(principal, AdminOperationEventType.PAYMENT_CONFIGURATION_VALIDATED,
                configurationId, ipAddress);
        return detail(configurationId);
    }

    @Transactional
    public PaymentConfigurationResponse publish(
            String configurationId,
            AdminPrincipal principal,
            String ipAddress) {
        final PaymentConfigurationRecord current = required(configurationId);
        if (current.status() != PaymentConfigurationStatus.READY_TO_PUBLISH) {
            throw invalid("只有真实校验通过的支付配置可以发布");
        }
        ensureCertificateUsable(current);
        final OffsetDateTime now = OffsetDateTime.now(BUSINESS_ZONE);
        configurationMapper.disableOtherActive(current.channelId(), current.id(), now);
        if (configurationMapper.publish(current.id(), current.version(), now) != 1) {
            throw versionConflict();
        }
        record(principal, AdminOperationEventType.PAYMENT_CONFIGURATION_PUBLISHED,
                configurationId, ipAddress);
        return detail(configurationId);
    }

    @Transactional
    public PaymentConfigurationResponse disable(
            String configurationId,
            AdminPrincipal principal,
            String ipAddress) {
        final PaymentConfigurationRecord current = required(configurationId);
        if (current.status() != PaymentConfigurationStatus.ACTIVE) {
            throw invalid("只有生效中的支付配置可以停用");
        }
        if (configurationMapper.disable(
                current.id(), current.version(), OffsetDateTime.now(BUSINESS_ZONE)) != 1) {
            throw versionConflict();
        }
        record(principal, AdminOperationEventType.PAYMENT_CONFIGURATION_DISABLED,
                configurationId, ipAddress);
        return detail(configurationId);
    }

    @Transactional
    public PaymentConfigurationResponse restoreAsDraft(
            String configurationId,
            AdminPrincipal principal,
            String ipAddress) {
        final PaymentConfigurationRecord source = required(configurationId);
        if (source.status() == PaymentConfigurationStatus.DRAFT
                || source.status() == PaymentConfigurationStatus.VALIDATING) {
            throw invalid("当前支付配置状态不能恢复为新草稿");
        }
        final String publicId = publicIdGenerator.generate();
        final PaymentConfigurationCreation creation = new PaymentConfigurationCreation(
                publicId, source.channelId(),
                configurationMapper.maxVersionForUpdate(source.channelId()) + 1,
                PaymentConfigurationStatus.DRAFT, source.environment(), source.appId(),
                source.merchantId(), source.merchantSerialNumber(),
                source.privateKeyCredentialPublicId(), source.apiSecretCredentialPublicId(),
                source.providerPublicKey(), source.notifyUri(), source.createOrderEnabled(),
                source.refundEnabled(), source.certificateExpiresAt(), principal.administratorId());
        if (configurationMapper.insert(creation) != 1) {
            throw new IllegalStateException("恢复的支付配置草稿写入异常");
        }
        record(principal, AdminOperationEventType.PAYMENT_CONFIGURATION_RESTORED,
                publicId, ipAddress);
        return detail(publicId);
    }

    PaymentConfigurationRecord activeRequired(PaymentChannelCode channelCode) {
        final PaymentConfigurationRecord active = configurationMapper.findActiveByChannelCode(channelCode);
        if (active == null || !active.createOrderEnabled()) {
            throw new BusinessException(BusinessCode.PAYMENT_CHANNEL_UNAVAILABLE, "支付渠道当前不可用");
        }
        ensureCertificateUsable(active);
        return active;
    }

    PaymentConfigurationRecord activeRequiredByChannelId(String channelId) {
        final PaymentConfigurationRecord active = configurationMapper
                .findActiveByChannelPublicId(channelId);
        if (active == null || !active.createOrderEnabled()) {
            throw new BusinessException(BusinessCode.PAYMENT_CHANNEL_UNAVAILABLE, "支付渠道当前不可用");
        }
        ensureCertificateUsable(active);
        return active;
    }

    List<PaymentConfigurationRecord> activeConfigurations() {
        return configurationMapper.findAllActive();
    }

    PaymentConfigurationRecord requiredById(long configurationId) {
        final PaymentConfigurationRecord configuration = configurationMapper.findById(configurationId);
        if (configuration == null) {
            throw new BusinessException(BusinessCode.PAYMENT_CHANNEL_CONFIG_INVALID, "订单关联支付配置不存在");
        }
        return configuration;
    }

    private PaymentChannelRecord ensureChannel(PaymentChannelCode code) {
        PaymentChannelRecord channel = configurationMapper.findChannelByCode(code);
        if (channel != null) {
            return channel;
        }
        configurationMapper.insertChannel(publicIdGenerator.generate(), code, code.label());
        channel = configurationMapper.findChannelByCode(code);
        if (channel == null) {
            throw new IllegalStateException("支付渠道目录写入异常");
        }
        return channel;
    }

    private PaymentConfigurationRecord required(String configurationId) {
        final PaymentConfigurationRecord configuration = configurationMapper.findByPublicId(configurationId);
        if (configuration == null) {
            throw new BusinessException(BusinessCode.PAYMENT_CHANNEL_NOT_FOUND, "支付配置不存在");
        }
        return configuration;
    }

    private void validateStructure(
            PaymentChannelCode channelCode,
            PaymentEnvironment environment,
            String merchantId,
            String serialNumber,
            String apiSecretId,
            String notifyUri,
            OffsetDateTime certificateExpiresAt) {
        if (!notifyUri.startsWith("https://")) {
            throw invalid("支付回调地址必须使用 HTTPS");
        }
        if (channelCode == PaymentChannelCode.WECHAT_PAY
                && (environment != PaymentEnvironment.PRODUCTION
                || !hasText(merchantId) || !hasText(serialNumber) || !hasText(apiSecretId))) {
            throw invalid("微信支付需要生产环境商户号、证书序列号和 API v3 密钥凭据");
        }
        if (certificateExpiresAt != null
                && !certificateExpiresAt.isAfter(OffsetDateTime.now(BUSINESS_ZONE))) {
            throw new BusinessException(BusinessCode.PAYMENT_CREDENTIAL_EXPIRED, "支付平台证书已经过期");
        }
    }

    private void ensureCertificateUsable(PaymentConfigurationRecord configuration) {
        if (configuration.certificateExpiresAt() != null
                && !configuration.certificateExpiresAt().isAfter(OffsetDateTime.now(BUSINESS_ZONE))) {
            throw new BusinessException(BusinessCode.PAYMENT_CREDENTIAL_EXPIRED, "支付平台证书已经过期");
        }
    }

    private PaymentConfigurationResponse response(PaymentConfigurationRecord configuration) {
        return new PaymentConfigurationResponse(
                configuration.publicId(), configuration.channelPublicId(), configuration.channelCode(),
                configuration.channelName(), Long.toString(configuration.configurationVersion()),
                configuration.status(), configuration.environment(), configuration.appId(),
                configuration.merchantId(), configuration.merchantSerialNumber(),
                configuration.privateKeyCredentialPublicId(), configuration.apiSecretCredentialPublicId(),
                fingerprint(configuration.providerPublicKey()), configuration.notifyUri(),
                configuration.createOrderEnabled(), configuration.refundEnabled(),
                configuration.certificateExpiresAt(), configuration.lastValidationCode(),
                configuration.lastValidationMessage(), configuration.lastValidatedAt(),
                configuration.lastPaymentAt(), configuration.lastCallbackAt(),
                configuration.publishedAt(), configuration.disabledAt(),
                Long.toString(configuration.version()), configuration.createdAt(),
                configuration.updatedAt());
    }

    private void completeValidation(
            long id,
            PaymentConfigurationStatus status,
            String code,
            String message) {
        if (configurationMapper.completeValidation(
                id, status, code, message, OffsetDateTime.now(BUSINESS_ZONE)) != 1) {
            throw new IllegalStateException("支付配置校验状态写入异常");
        }
    }

    private void record(AdminPrincipal principal, AdminOperationEventType event, String id, String ipAddress) {
        operationLogService.recordSuccess(
                principal.administratorId(), event, AdminResourceType.PAYMENT_CONFIGURATION, id, ipAddress);
    }

    private String fingerprint(String value) {
        try {
            final byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("支付公钥摘要算法不可用", exception);
        }
    }

    private long parseVersion(String version) {
        try {
            return Long.parseLong(version);
        } catch (NumberFormatException exception) {
            throw invalid("版本号超出允许范围");
        }
    }

    private String normalize(String value) {
        return hasText(value) ? value.strip() : null;
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private BusinessException invalid(String message) {
        return new BusinessException(BusinessCode.PAYMENT_CHANNEL_CONFIG_INVALID, message);
    }

    private BusinessException versionConflict() {
        return new BusinessException(BusinessCode.COMMON_VERSION_CONFLICT, "支付配置已经变化，请刷新后重试");
    }
}
