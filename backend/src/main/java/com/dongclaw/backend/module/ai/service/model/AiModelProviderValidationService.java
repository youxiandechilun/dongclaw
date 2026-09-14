package com.dongclaw.backend.module.ai.service.model;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.module.ai.model.connection.AiConfigurationStatus;
import com.dongclaw.backend.module.ai.model.connection.AiConnectionRecord;
import com.dongclaw.backend.module.ai.model.connection.AiValidationResult;
import com.dongclaw.backend.module.ai.model.model.AiModelRecord;
import com.dongclaw.backend.module.ai.service.connection.AiConnectionProviderValidationService;
import com.dongclaw.backend.module.ai.service.connection.AiConnectionService;
import org.springframework.stereotype.Service;

@Service
public class AiModelProviderValidationService {

    private final AiConnectionService connectionService;
    private final AiConnectionProviderValidationService providerValidationService;

    public AiModelProviderValidationService(
            AiConnectionService connectionService,
            AiConnectionProviderValidationService providerValidationService) {
        this.connectionService = connectionService;
        this.providerValidationService = providerValidationService;
    }

    public AiValidationResult validate(AiModelRecord model) {
        final AiConnectionRecord connection = connectionService.requiredById(
                model.connectionVersionId());
        if (connection.status() != AiConfigurationStatus.ACTIVE) {
            throw new BusinessException(BusinessCode.AI_SERVICE_UNAVAILABLE,
                    "模型关联的 AI 服务连接未生效");
        }
        return providerValidationService.validateModel(connection, model);
    }
}
