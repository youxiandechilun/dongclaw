package com.dongclaw.backend.module.ai.service.model;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.module.ai.mapper.AiModelMapper;
import com.dongclaw.backend.module.ai.model.connection.AiConfigurationStatus;
import com.dongclaw.backend.module.ai.model.model.AiModelRecord;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneId;

@Service
public class AiModelValidationStateService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    private final AiModelMapper modelMapper;

    public AiModelValidationStateService(AiModelMapper modelMapper) {
        this.modelMapper = modelMapper;
    }

    @Transactional
    public AiModelRecord begin(String modelId) {
        final AiModelRecord model = required(modelId);
        if (model.status() != AiConfigurationStatus.DRAFT
                && model.status() != AiConfigurationStatus.ERROR) {
            throw new BusinessException(BusinessCode.AI_MODEL_STATUS_CONFLICT,
                    "只有草稿或校验失败的模型可以重新校验");
        }
        if (modelMapper.updateStatus(
                model.id(), model.status(), AiConfigurationStatus.VALIDATING,
                model.version()) != 1) {
            throw new BusinessException(BusinessCode.COMMON_VERSION_CONFLICT,
                    "模型配置已经变化，请刷新后重试");
        }
        return modelMapper.findById(model.id());
    }

    @Transactional
    public void complete(
            long id,
            AiConfigurationStatus status,
            String code,
            String message) {
        if (modelMapper.completeValidation(
                id, status, safe(code, 128), safe(message, 255),
                OffsetDateTime.now(BUSINESS_ZONE)) != 1) {
            throw new IllegalStateException("模型能力校验状态写入异常");
        }
    }

    private AiModelRecord required(String modelId) {
        final AiModelRecord model = modelMapper.findByPublicId(modelId);
        if (model == null) {
            throw new BusinessException(BusinessCode.AI_MODEL_NOT_FOUND, "模型不存在");
        }
        return model;
    }

    private String safe(String value, int maximumLength) {
        if (value == null || value.isBlank()) {
            return "AI_MODEL_VALIDATION_RESULT_MISSING";
        }
        return value.length() <= maximumLength ? value : value.substring(0, maximumLength);
    }
}
