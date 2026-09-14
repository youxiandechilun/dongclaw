package com.dongclaw.backend.module.local.service;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import org.springframework.stereotype.Service;

@Service
public class ClientLocalCapabilityService {

    public BusinessException localFileUnavailable() {
        return unavailable("此云端占位接口已停用，请使用新版 Windows 客户端的 U 盘本地能力");
    }

    public BusinessException avatarGenerationUnavailable() {
        return unavailable("AI 头像生成服务尚未配置，不能生成候选头像");
    }

    public BusinessException skillExecutionUnavailable() {
        return unavailable("Skill 本地执行与权限恢复服务尚未接入");
    }

    private BusinessException unavailable(String message) {
        return new BusinessException(BusinessCode.SYSTEM_DEPENDENCY_UNAVAILABLE, message);
    }
}
