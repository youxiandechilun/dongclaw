package com.dongclaw.backend.module.ai.service.connection;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.module.ai.mapper.AiConnectionMapper;
import com.dongclaw.backend.module.ai.model.connection.AiConfigurationStatus;
import com.dongclaw.backend.module.ai.model.connection.AiConnectionRecord;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneId;

@Service
public class AiConnectionValidationStateService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    private final AiConnectionMapper connectionMapper;

    public AiConnectionValidationStateService(AiConnectionMapper connectionMapper) {
        this.connectionMapper = connectionMapper;
    }

    @Transactional
    public AiConnectionRecord begin(String configurationId) {
        final AiConnectionRecord current = required(configurationId);
        if (current.status() != AiConfigurationStatus.DRAFT
                && current.status() != AiConfigurationStatus.ERROR) {
            throw invalid("只有草稿或校验失败的 AI 服务连接可以重新校验");
        }
        if (connectionMapper.updateStatus(
                current.id(), current.status(), AiConfigurationStatus.VALIDATING,
                current.version()) != 1) {
            throw new BusinessException(BusinessCode.COMMON_VERSION_CONFLICT,
                    "AI 服务连接已经变化，请刷新后重试");
        }
        return connectionMapper.findById(current.id());
    }

    @Transactional
    public void complete(
            long id,
            AiConfigurationStatus status,
            String code,
            String message) {
        if (connectionMapper.completeValidation(
                id, status, safe(code, 128), safe(message, 255),
                OffsetDateTime.now(BUSINESS_ZONE)) != 1) {
            throw new IllegalStateException("AI 服务连接校验状态写入异常");
        }
    }

    private AiConnectionRecord required(String configurationId) {
        final AiConnectionRecord connection = connectionMapper.findByPublicId(configurationId);
        if (connection == null) {
            throw new BusinessException(BusinessCode.AI_SERVICE_CONNECTION_NOT_FOUND,
                    "AI 服务连接配置不存在");
        }
        return connection;
    }

    private String safe(String value, int maximumLength) {
        if (value == null || value.isBlank()) {
            return "AI_PROVIDER_RESULT_MISSING";
        }
        return value.length() <= maximumLength ? value : value.substring(0, maximumLength);
    }

    private BusinessException invalid(String message) {
        return new BusinessException(BusinessCode.AI_SERVICE_CONFIG_INVALID, message);
    }
}
