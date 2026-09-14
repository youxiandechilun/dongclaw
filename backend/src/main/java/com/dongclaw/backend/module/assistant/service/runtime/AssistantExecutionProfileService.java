package com.dongclaw.backend.module.assistant.service.runtime;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.module.assistant.mapper.CustomAssistantRoleMapper;
import com.dongclaw.backend.module.assistant.model.official.OfficialAssistantRecord;
import com.dongclaw.backend.module.assistant.model.runtime.AssistantExecutionProfile;
import com.dongclaw.backend.module.assistant.service.official.OfficialAssistantService;
import org.springframework.stereotype.Service;

@Service
public class AssistantExecutionProfileService {

    private final OfficialAssistantService officialAssistantService;
    private final CustomAssistantRoleMapper customRoleMapper;

    public AssistantExecutionProfileService(
            OfficialAssistantService officialAssistantService,
            CustomAssistantRoleMapper customRoleMapper) {
        this.officialAssistantService = officialAssistantService;
        this.customRoleMapper = customRoleMapper;
    }

    public AssistantExecutionProfile required(long userId, String assistantPublicId) {
        final OfficialAssistantRecord official =
                officialAssistantService.findActive(assistantPublicId);
        if (official != null) {
            return new AssistantExecutionProfile(
                    AssistantExecutionProfile.AssistantKind.OFFICIAL,
                    official.assistantId(), null, official.id(),
                    official.assistantCode(), official.assistantPublicId(),
                    official.name(), official.avatarUrl(), official.greeting(),
                    official.roleInstruction(), official.sceneCode(),
                    official.billingRuleKey());
        }
        final AssistantExecutionProfile custom =
                customRoleMapper.findActiveExecutionOwned(userId, assistantPublicId);
        if (custom == null) {
            throw new BusinessException(BusinessCode.CUSTOM_ASSISTANT_NOT_FOUND,
                    "已启用的助手不存在或不属于当前用户");
        }
        if (blank(custom.greeting()) || blank(custom.roleInstruction())
                || blank(custom.sceneCode()) || blank(custom.billingRuleKey())) {
            throw new BusinessException(BusinessCode.ASSISTANT_STATUS_CONFLICT,
                    "自定义 dong虾缺少可执行配置");
        }
        return custom;
    }

    private boolean blank(String value) {
        return value == null || value.isBlank();
    }
}
