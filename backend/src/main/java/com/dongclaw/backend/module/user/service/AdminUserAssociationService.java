package com.dongclaw.backend.module.user.service;

import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.module.ai.model.request.task.AiTaskPageQuery;
import com.dongclaw.backend.module.ai.model.response.task.AiTaskResponse;
import com.dongclaw.backend.module.ai.service.task.AiTaskService;
import com.dongclaw.backend.module.user.mapper.AdminUserAssociationMapper;
import com.dongclaw.backend.module.user.model.record.UserCustomAssistantSummaryRecord;
import com.dongclaw.backend.module.user.model.response.UserCustomAssistantSummaryResponse;
import org.springframework.stereotype.Service;

@Service
public class AdminUserAssociationService {

    private final AdminUserAssociationMapper associationMapper;
    private final AiTaskService taskService;

    public AdminUserAssociationService(
            AdminUserAssociationMapper associationMapper,
            AiTaskService taskService) {
        this.associationMapper = associationMapper;
        this.taskService = taskService;
    }

    public PageResult<AiTaskResponse> tasks(String userId, AiTaskPageQuery query) {
        requiredSummary(userId);
        return taskService.pageByUser(userId, query);
    }

    public UserCustomAssistantSummaryResponse customAssistantSummary(String userId) {
        final UserCustomAssistantSummaryRecord value = requiredSummary(userId);
        return new UserCustomAssistantSummaryResponse(
                value.userPublicId(), Long.toString(value.totalAssistants()),
                Long.toString(value.activeAssistants()),
                Long.toString(value.deletedAssistants()),
                Long.toString(value.totalInstalledSkills()),
                Long.toString(value.activeInstalledSkills()),
                Long.toString(value.totalTasks()), Long.toString(value.successfulTasks()),
                rate(value.successfulTasks(), value.totalTasks()),
                value.lastAssistantCreatedAt());
    }

    private UserCustomAssistantSummaryRecord requiredSummary(String userId) {
        final UserCustomAssistantSummaryRecord value =
                associationMapper.customAssistantSummary(userId);
        if (value == null) {
            throw new BusinessException(BusinessCode.USER_NOT_FOUND, "用户不存在");
        }
        return value;
    }

    private String rate(long numerator, long denominator) {
        return denominator == 0 ? "0" : Long.toString(numerator * 10_000 / denominator);
    }
}
