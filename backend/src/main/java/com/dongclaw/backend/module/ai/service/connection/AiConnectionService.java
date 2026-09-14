package com.dongclaw.backend.module.ai.service.connection;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.module.ai.mapper.AiConnectionMapper;
import com.dongclaw.backend.module.ai.model.connection.AiConfigurationStatus;
import com.dongclaw.backend.module.ai.model.connection.AiConnectionCreation;
import com.dongclaw.backend.module.ai.model.connection.AiConnectionRecord;
import com.dongclaw.backend.module.ai.model.connection.AiConnectionUpdate;
import com.dongclaw.backend.module.ai.model.connection.AiConnectionVersionCreation;
import com.dongclaw.backend.module.ai.model.connection.AiValidationResult;
import com.dongclaw.backend.module.ai.model.request.connection.AiConnectionCreateRequest;
import com.dongclaw.backend.module.ai.model.request.connection.AiConnectionUpdateRequest;
import com.dongclaw.backend.module.ai.model.response.connection.AiConnectionResponse;
import com.dongclaw.backend.module.ai.provider.AiProviderCommunicationException;
import com.dongclaw.backend.module.ai.support.AiEndpointPolicy;
import com.dongclaw.backend.module.auth.model.enums.AdminOperationEventType;
import com.dongclaw.backend.module.auth.model.enums.AdminResourceType;
import com.dongclaw.backend.module.auth.service.AdminOperationLogService;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneId;

@Service
public class AiConnectionService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    private final AiConnectionMapper connectionMapper;
    private final AiConnectionValidationStateService validationStateService;
    private final AiConnectionProviderValidationService providerValidationService;
    private final AiEndpointPolicy endpointPolicy;
    private final AdminOperationLogService operationLogService;
    private final PublicIdGenerator publicIdGenerator;

    public AiConnectionService(
            AiConnectionMapper connectionMapper,
            AiConnectionValidationStateService validationStateService,
            AiConnectionProviderValidationService providerValidationService,
            AiEndpointPolicy endpointPolicy,
            AdminOperationLogService operationLogService,
            PublicIdGenerator publicIdGenerator) {
        this.connectionMapper = connectionMapper;
        this.validationStateService = validationStateService;
        this.providerValidationService = providerValidationService;
        this.endpointPolicy = endpointPolicy;
        this.operationLogService = operationLogService;
        this.publicIdGenerator = publicIdGenerator;
    }

    public PageResult<AiConnectionResponse> page(PageQuery query) {
        final long total = connectionMapper.count();
        if (total == 0) {
            return PageResult.empty(query.pageNo(), query.pageSize());
        }
        return PageResult.of(
                connectionMapper.page(query).stream().map(this::response).toList(),
                query.pageNo(), query.pageSize(), total);
    }

    public AiConnectionResponse detail(String configurationId) {
        return response(required(configurationId));
    }

    @Transactional
    public AiConnectionResponse create(
            AiConnectionCreateRequest request,
            AdminPrincipal principal,
            String ipAddress) {
        validateBalance(request.warningBalanceMinor(), request.currency());
        if (connectionMapper.findConnectionIdByKey(request.connectionKey()) != null) {
            throw invalid("AI 服务连接业务键已经存在");
        }
        final String connectionPublicId = publicIdGenerator.generate();
        try {
            if (connectionMapper.insertConnection(new AiConnectionCreation(
                    connectionPublicId, request.connectionKey(), request.displayName().strip(),
                    principal.administratorId())) != 1) {
                throw new IllegalStateException("AI 服务逻辑连接写入异常");
            }
        } catch (DataIntegrityViolationException exception) {
            throw invalid("AI 服务连接业务键已经存在");
        }
        final Long connectionId = connectionMapper.findConnectionIdByPublicId(connectionPublicId);
        if (connectionId == null) {
            throw new IllegalStateException("AI 服务逻辑连接读取异常");
        }
        final String configurationId = publicIdGenerator.generate();
        final AiConnectionVersionCreation creation = versionCreation(
                configurationId, connectionId, 1, request.protocol(), request.baseUri(),
                request.apiKeyCredentialId(), request.validationModelIdentifier(),
                request.requestTimeoutMs(), request.maximumConcurrency(),
                request.warningBalanceMinor(), request.currency(), principal.administratorId());
        if (connectionMapper.insertVersion(creation) != 1) {
            throw new IllegalStateException("AI 服务连接配置写入异常");
        }
        record(principal, AdminOperationEventType.AI_CONNECTION_CREATED,
                configurationId, ipAddress);
        return detail(configurationId);
    }

    @Transactional
    public AiConnectionResponse update(
            String configurationId,
            AiConnectionUpdateRequest request,
            AdminPrincipal principal,
            String ipAddress) {
        final AiConnectionRecord current = required(configurationId);
        if (current.status() != AiConfigurationStatus.DRAFT) {
            throw invalid("只有草稿状态的 AI 服务连接可以修改");
        }
        validateBalance(request.warningBalanceMinor(), request.currency());
        final AiConnectionUpdate update = new AiConnectionUpdate(
                current.id(), current.connectionId(), request.displayName().strip(), request.protocol(),
                endpointPolicy.normalize(request.baseUri()), request.apiKeyCredentialId(),
                request.validationModelIdentifier().strip(), request.requestTimeoutMs(),
                request.maximumConcurrency(), request.warningBalanceMinor(),
                normalizeCurrency(request.currency()), parseVersion(request.version()));
        if (connectionMapper.updateDraft(update) != 1) {
            throw versionConflict();
        }
        connectionMapper.updateDisplayName(current.connectionId(), update.displayName());
        record(principal, AdminOperationEventType.AI_CONNECTION_UPDATED,
                configurationId, ipAddress);
        return detail(configurationId);
    }

    public AiConnectionResponse validate(
            String configurationId,
            AdminPrincipal principal,
            String ipAddress) {
        final AiConnectionRecord validating = validationStateService.begin(configurationId);
        final AiValidationResult result;
        try {
            result = providerValidationService.validate(validating);
        } catch (BusinessException exception) {
            validationStateService.complete(validating.id(), AiConfigurationStatus.ERROR,
                    exception.code(), exception.getMessage());
            throw exception;
        } catch (AiProviderCommunicationException exception) {
            validationStateService.complete(validating.id(), AiConfigurationStatus.ERROR,
                    "AI_PROVIDER_COMMUNICATION_FAILED", "AI 服务连接或响应校验失败");
            throw new BusinessException(BusinessCode.AI_SERVICE_UNAVAILABLE,
                    "AI 服务连接或响应校验失败");
        }
        if (!result.valid()) {
            validationStateService.complete(validating.id(), AiConfigurationStatus.ERROR,
                    result.code(), result.message());
            throw invalid(result.message());
        }
        validationStateService.complete(validating.id(), AiConfigurationStatus.READY_TO_PUBLISH,
                result.code(), result.message());
        record(principal, AdminOperationEventType.AI_CONNECTION_VALIDATED,
                configurationId, ipAddress);
        return detail(configurationId);
    }

    @Transactional
    public AiConnectionResponse publish(
            String configurationId,
            AdminPrincipal principal,
            String ipAddress) {
        final AiConnectionRecord current = required(configurationId);
        if (current.status() != AiConfigurationStatus.READY_TO_PUBLISH) {
            throw invalid("只有真实校验通过的 AI 服务连接可以发布");
        }
        final OffsetDateTime now = OffsetDateTime.now(BUSINESS_ZONE);
        connectionMapper.disableOtherActive(current.connectionId(), current.id(), now);
        if (connectionMapper.publish(current.id(), current.version(), now) != 1) {
            throw versionConflict();
        }
        record(principal, AdminOperationEventType.AI_CONNECTION_PUBLISHED,
                configurationId, ipAddress);
        return detail(configurationId);
    }

    @Transactional
    public AiConnectionResponse disable(
            String configurationId,
            AdminPrincipal principal,
            String ipAddress) {
        final AiConnectionRecord current = required(configurationId);
        if (current.status() != AiConfigurationStatus.ACTIVE) {
            throw invalid("只有生效中的 AI 服务连接可以停用");
        }
        if (connectionMapper.countActiveRouteDependencies(current.connectionId()) > 0) {
            throw new BusinessException(BusinessCode.AI_SERVICE_CAPABILITY_REQUIRED,
                    "仍有生效场景路由依赖该 AI 服务连接");
        }
        if (connectionMapper.disable(
                current.id(), current.version(), OffsetDateTime.now(BUSINESS_ZONE)) != 1) {
            throw versionConflict();
        }
        record(principal, AdminOperationEventType.AI_CONNECTION_DISABLED,
                configurationId, ipAddress);
        return detail(configurationId);
    }

    @Transactional
    public AiConnectionResponse restoreAsDraft(
            String configurationId,
            AdminPrincipal principal,
            String ipAddress) {
        final AiConnectionRecord source = required(configurationId);
        if (source.status() == AiConfigurationStatus.DRAFT
                || source.status() == AiConfigurationStatus.VALIDATING) {
            throw invalid("当前 AI 服务连接状态不能恢复为新草稿");
        }
        final String publicId = publicIdGenerator.generate();
        final AiConnectionVersionCreation creation = versionCreation(
                publicId, source.connectionId(),
                connectionMapper.maxVersionForUpdate(source.connectionId()) + 1,
                source.protocol(), source.baseUri(), source.apiKeyCredentialPublicId(),
                source.validationModelIdentifier(), source.requestTimeoutMs(),
                source.maximumConcurrency(), source.warningBalanceMinor(), source.currency(),
                principal.administratorId());
        if (connectionMapper.insertVersion(creation) != 1) {
            throw new IllegalStateException("恢复的 AI 服务连接草稿写入异常");
        }
        record(principal, AdminOperationEventType.AI_CONNECTION_RESTORED, publicId, ipAddress);
        return detail(publicId);
    }

    public AiConnectionRecord requiredById(long id) {
        final AiConnectionRecord connection = connectionMapper.findById(id);
        if (connection == null) {
            throw new BusinessException(BusinessCode.AI_SERVICE_CONNECTION_NOT_FOUND,
                    "AI 服务连接配置不存在");
        }
        return connection;
    }

    public AiConnectionRecord requiredByConfigurationId(String configurationId) {
        return required(configurationId);
    }

    private AiConnectionVersionCreation versionCreation(
            String publicId,
            long connectionId,
            long configurationVersion,
            com.dongclaw.backend.module.ai.model.connection.AiConnectionProtocol protocol,
            String baseUri,
            String credentialId,
            String validationModel,
            int timeout,
            int concurrency,
            Long warningBalance,
            String currency,
            long administratorId) {
        return new AiConnectionVersionCreation(
                publicId, connectionId, configurationVersion, AiConfigurationStatus.DRAFT,
                protocol, endpointPolicy.normalize(baseUri), credentialId, validationModel.strip(),
                timeout, concurrency, warningBalance, normalizeCurrency(currency), administratorId);
    }

    private AiConnectionRecord required(String configurationId) {
        final AiConnectionRecord connection = connectionMapper.findByPublicId(configurationId);
        if (connection == null) {
            throw new BusinessException(BusinessCode.AI_SERVICE_CONNECTION_NOT_FOUND,
                    "AI 服务连接配置不存在");
        }
        return connection;
    }

    private AiConnectionResponse response(AiConnectionRecord record) {
        return new AiConnectionResponse(
                record.publicId(), record.connectionPublicId(), record.connectionKey(),
                record.displayName(), Long.toString(record.configurationVersion()), record.status(),
                record.protocol(), record.baseUri(), record.apiKeyCredentialPublicId(),
                record.validationModelIdentifier(), record.requestTimeoutMs(),
                record.maximumConcurrency(), record.warningBalanceMinor() == null
                ? null : Long.toString(record.warningBalanceMinor()), record.currency(),
                record.lastValidationCode(), record.lastValidationMessage(),
                record.lastValidatedAt(), record.publishedAt(), record.disabledAt(),
                Long.toString(record.version()), record.createdAt(), record.updatedAt());
    }

    private void validateBalance(Long warningBalance, String currency) {
        if ((warningBalance == null) != (currency == null || currency.isBlank())) {
            throw invalid("余额告警阈值和币种必须同时填写或同时留空");
        }
    }

    private String normalizeCurrency(String currency) {
        return currency == null || currency.isBlank() ? null : currency.strip();
    }

    private long parseVersion(String value) {
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException exception) {
            throw invalid("版本号超出允许范围");
        }
    }

    private void record(
            AdminPrincipal principal,
            AdminOperationEventType event,
            String id,
            String ipAddress) {
        operationLogService.recordSuccess(
                principal.administratorId(), event, AdminResourceType.AI_SERVICE_CONNECTION,
                id, ipAddress);
    }

    private BusinessException invalid(String message) {
        return new BusinessException(BusinessCode.AI_SERVICE_CONFIG_INVALID, message);
    }

    private BusinessException versionConflict() {
        return new BusinessException(BusinessCode.COMMON_VERSION_CONFLICT,
                "AI 服务连接已经变化，请刷新后重试");
    }
}
