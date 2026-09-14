package com.dongclaw.backend.module.ai.service.model;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.module.ai.mapper.AiModelMapper;
import com.dongclaw.backend.module.ai.model.connection.AiConfigurationStatus;
import com.dongclaw.backend.module.ai.model.connection.AiConnectionRecord;
import com.dongclaw.backend.module.ai.model.connection.AiValidationResult;
import com.dongclaw.backend.module.ai.model.model.AiModelCreation;
import com.dongclaw.backend.module.ai.model.model.AiModelRecord;
import com.dongclaw.backend.module.ai.model.model.AiModelUpdate;
import com.dongclaw.backend.module.ai.model.request.model.AiModelCreateRequest;
import com.dongclaw.backend.module.ai.model.request.model.AiModelUpdateRequest;
import com.dongclaw.backend.module.ai.model.response.model.AiModelResponse;
import com.dongclaw.backend.module.ai.provider.AiProviderCommunicationException;
import com.dongclaw.backend.module.ai.service.connection.AiConnectionService;
import com.dongclaw.backend.module.auth.model.enums.AdminOperationEventType;
import com.dongclaw.backend.module.auth.model.enums.AdminResourceType;
import com.dongclaw.backend.module.auth.service.AdminOperationLogService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneId;

@Service
public class AiModelService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    private final AiModelMapper modelMapper;
    private final AiConnectionService connectionService;
    private final AiModelValidationStateService validationStateService;
    private final AiModelProviderValidationService providerValidationService;
    private final AdminOperationLogService operationLogService;
    private final PublicIdGenerator publicIdGenerator;

    public AiModelService(
            AiModelMapper modelMapper,
            AiConnectionService connectionService,
            AiModelValidationStateService validationStateService,
            AiModelProviderValidationService providerValidationService,
            AdminOperationLogService operationLogService,
            PublicIdGenerator publicIdGenerator) {
        this.modelMapper = modelMapper;
        this.connectionService = connectionService;
        this.validationStateService = validationStateService;
        this.providerValidationService = providerValidationService;
        this.operationLogService = operationLogService;
        this.publicIdGenerator = publicIdGenerator;
    }

    public PageResult<AiModelResponse> page(PageQuery query) {
        final long total = modelMapper.count();
        if (total == 0) {
            return PageResult.empty(query.pageNo(), query.pageSize());
        }
        return PageResult.of(modelMapper.page(query).stream().map(this::response).toList(),
                query.pageNo(), query.pageSize(), total);
    }

    public AiModelResponse detail(String modelId) {
        return response(required(modelId));
    }

    @Transactional
    public AiModelResponse create(
            AiModelCreateRequest request,
            AdminPrincipal principal,
            String ipAddress) {
        validateCapabilities(request.textGeneration(), request.imageUnderstanding(),
                request.imageGeneration(), request.videoGeneration(), request.toolCalling());
        final AiConnectionRecord connection = activeConnection(request.connectionConfigurationId());
        final String publicId = publicIdGenerator.generate();
        final AiModelCreation creation = new AiModelCreation(
                publicId, request.modelKey(), modelMapper.maxVersionForUpdate(request.modelKey()) + 1,
                connection.id(), request.displayName().strip(),
                request.providerModelIdentifier().strip(), AiConfigurationStatus.DRAFT,
                request.textGeneration(), request.imageUnderstanding(), request.imageGeneration(),
                request.videoGeneration(), request.toolCalling(), request.maximumInputUnits(),
                request.maximumOutputUnits(), principal.administratorId());
        if (modelMapper.insert(creation) != 1) {
            throw new IllegalStateException("AI 模型配置写入异常");
        }
        record(principal, AdminOperationEventType.AI_MODEL_CREATED, publicId, ipAddress);
        return detail(publicId);
    }

    @Transactional
    public AiModelResponse update(
            String modelId,
            AiModelUpdateRequest request,
            AdminPrincipal principal,
            String ipAddress) {
        final AiModelRecord current = required(modelId);
        if (current.status() != AiConfigurationStatus.DRAFT) {
            throw statusConflict("只有草稿状态的模型可以修改");
        }
        validateCapabilities(request.textGeneration(), request.imageUnderstanding(),
                request.imageGeneration(), request.videoGeneration(), request.toolCalling());
        final AiConnectionRecord connection = activeConnection(request.connectionConfigurationId());
        final AiModelUpdate update = new AiModelUpdate(
                current.id(), connection.id(), request.displayName().strip(),
                request.providerModelIdentifier().strip(), request.textGeneration(),
                request.imageUnderstanding(), request.imageGeneration(), request.videoGeneration(),
                request.toolCalling(), request.maximumInputUnits(), request.maximumOutputUnits(),
                parseVersion(request.version()));
        if (modelMapper.updateDraft(update) != 1) {
            throw versionConflict();
        }
        record(principal, AdminOperationEventType.AI_MODEL_UPDATED, modelId, ipAddress);
        return detail(modelId);
    }

    public AiModelResponse validate(
            String modelId,
            AdminPrincipal principal,
            String ipAddress) {
        final AiModelRecord validating = validationStateService.begin(modelId);
        final AiValidationResult result;
        try {
            result = providerValidationService.validate(validating);
        } catch (BusinessException exception) {
            validationStateService.complete(validating.id(), AiConfigurationStatus.ERROR,
                    exception.code(), exception.getMessage());
            throw exception;
        } catch (AiProviderCommunicationException exception) {
            validationStateService.complete(validating.id(), AiConfigurationStatus.ERROR,
                    "AI_MODEL_PROVIDER_COMMUNICATION_FAILED", "模型能力测试连接或响应失败");
            throw new BusinessException(BusinessCode.AI_SERVICE_UNAVAILABLE,
                    "模型能力测试连接或响应失败");
        }
        if (!result.valid()) {
            validationStateService.complete(validating.id(), AiConfigurationStatus.ERROR,
                    result.code(), result.message());
            throw new BusinessException(BusinessCode.MODEL_CAPABILITY_TEST_FAILED, result.message());
        }
        validationStateService.complete(validating.id(), AiConfigurationStatus.READY_TO_PUBLISH,
                result.code(), result.message());
        record(principal, AdminOperationEventType.AI_MODEL_VALIDATED, modelId, ipAddress);
        return detail(modelId);
    }

    @Transactional
    public AiModelResponse enable(
            String modelId,
            AdminPrincipal principal,
            String ipAddress) {
        final AiModelRecord current = required(modelId);
        if (current.status() != AiConfigurationStatus.READY_TO_PUBLISH) {
            throw statusConflict("只有真实能力测试通过的模型可以启用");
        }
        activeConnection(current.connectionConfigurationPublicId());
        final OffsetDateTime now = OffsetDateTime.now(BUSINESS_ZONE);
        modelMapper.disableOtherActive(current.modelKey(), current.id(), now);
        if (modelMapper.enable(current.id(), current.version(), now) != 1) {
            throw versionConflict();
        }
        record(principal, AdminOperationEventType.AI_MODEL_ENABLED, modelId, ipAddress);
        return detail(modelId);
    }

    @Transactional
    public AiModelResponse disable(
            String modelId,
            AdminPrincipal principal,
            String ipAddress) {
        final AiModelRecord current = required(modelId);
        if (current.status() != AiConfigurationStatus.ACTIVE) {
            throw statusConflict("只有生效中的模型可以停用");
        }
        if (modelMapper.countActiveRouteDependencies(current.id()) > 0) {
            throw new BusinessException(BusinessCode.AI_SERVICE_CAPABILITY_REQUIRED,
                    "仍有生效场景路由依赖该模型");
        }
        if (modelMapper.disable(
                current.id(), current.version(), OffsetDateTime.now(BUSINESS_ZONE)) != 1) {
            throw versionConflict();
        }
        record(principal, AdminOperationEventType.AI_MODEL_DISABLED, modelId, ipAddress);
        return detail(modelId);
    }

    public AiModelRecord requiredByPublicId(String modelId) {
        return required(modelId);
    }

    private AiConnectionRecord activeConnection(String configurationId) {
        final AiConnectionRecord connection = connectionService.requiredByConfigurationId(configurationId);
        if (connection.status() != AiConfigurationStatus.ACTIVE) {
            throw new BusinessException(BusinessCode.AI_SERVICE_UNAVAILABLE,
                    "模型必须绑定已发布的 AI 服务连接");
        }
        return connection;
    }

    private void validateCapabilities(
            boolean textGeneration,
            boolean imageUnderstanding,
            boolean imageGeneration,
            boolean videoGeneration,
            boolean toolCalling) {
        if (!textGeneration && !imageUnderstanding && !imageGeneration && !videoGeneration) {
            throw new BusinessException(BusinessCode.MODEL_CAPABILITY_TEST_FAILED,
                    "模型至少需要声明一种生成或理解能力");
        }
        final int mediaCapabilities = (imageUnderstanding ? 1 : 0)
                + (imageGeneration ? 1 : 0) + (videoGeneration ? 1 : 0);
        if (toolCalling) {
            throw new BusinessException(BusinessCode.MODEL_CAPABILITY_TEST_FAILED,
                    "工具调用需要独立能力探测，当前不能直接启用");
        }
        if (mediaCapabilities > 1 || imageGeneration && textGeneration
                || videoGeneration && textGeneration) {
            throw new BusinessException(BusinessCode.MODEL_CAPABILITY_TEST_FAILED,
                    "图片生成和视频生成模型必须使用独立模型配置");
        }
    }

    private AiModelRecord required(String modelId) {
        final AiModelRecord model = modelMapper.findByPublicId(modelId);
        if (model == null) {
            throw new BusinessException(BusinessCode.AI_MODEL_NOT_FOUND, "模型不存在");
        }
        return model;
    }

    private AiModelResponse response(AiModelRecord model) {
        return new AiModelResponse(
                model.publicId(), model.modelKey(), Long.toString(model.modelVersion()),
                model.connectionConfigurationPublicId(), model.connectionPublicId(),
                model.connectionName(), model.displayName(), model.providerModelIdentifier(),
                model.status(), model.textGeneration(), model.imageUnderstanding(),
                model.imageGeneration(), model.videoGeneration(), model.toolCalling(),
                string(model.maximumInputUnits()), string(model.maximumOutputUnits()),
                model.lastValidationCode(), model.lastValidationMessage(), model.lastValidatedAt(),
                model.enabledAt(), model.disabledAt(), Long.toString(model.version()),
                model.createdAt(), model.updatedAt());
    }

    private String string(Long value) {
        return value == null ? null : Long.toString(value);
    }

    private long parseVersion(String value) {
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException exception) {
            throw versionConflict();
        }
    }

    private void record(
            AdminPrincipal principal,
            AdminOperationEventType event,
            String id,
            String ipAddress) {
        operationLogService.recordSuccess(
                principal.administratorId(), event, AdminResourceType.AI_MODEL, id, ipAddress);
    }

    private BusinessException statusConflict(String message) {
        return new BusinessException(BusinessCode.AI_MODEL_STATUS_CONFLICT, message);
    }

    private BusinessException versionConflict() {
        return new BusinessException(BusinessCode.COMMON_VERSION_CONFLICT,
                "模型配置已经变化，请刷新后重试");
    }
}
