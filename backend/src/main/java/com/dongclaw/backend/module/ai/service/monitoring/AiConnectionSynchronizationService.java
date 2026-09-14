package com.dongclaw.backend.module.ai.service.monitoring;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.module.ai.mapper.AiConnectionMapper;
import org.springframework.stereotype.Service;

@Service
public class AiConnectionSynchronizationService {

    private final AiConnectionMapper connectionMapper;

    public AiConnectionSynchronizationService(AiConnectionMapper connectionMapper) {
        this.connectionMapper = connectionMapper;
    }

    public void synchronize(String connectionId) {
        if (connectionMapper.findConnectionIdByPublicId(connectionId) == null) {
            throw new BusinessException(BusinessCode.AI_SERVICE_CONNECTION_NOT_FOUND,
                    "AI 服务连接不存在");
        }
        throw new BusinessException(BusinessCode.AI_SERVICE_SYNCHRONIZATION_UNSUPPORTED,
                "当前兼容协议没有可核验的账户余额或监控同步接口");
    }
}
