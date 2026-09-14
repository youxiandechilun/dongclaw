package com.dongclaw.backend.module.ai.service.task.client.budget;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.module.ai.mapper.client.ClientAiTaskMapper;
import com.dongclaw.backend.module.ai.model.task.AiTaskStatus;
import com.dongclaw.backend.module.ai.model.task.client.ClientAiTaskRecord;
import com.dongclaw.backend.module.point.mapper.PointAccountMapper;
import com.dongclaw.backend.module.point.model.record.PointAccountRecord;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ClientTaskPointBudgetGuard {

    private final ClientAiTaskMapper taskMapper;
    private final PointAccountMapper accountMapper;

    public ClientTaskPointBudgetGuard(
            ClientAiTaskMapper taskMapper, PointAccountMapper accountMapper) {
        this.taskMapper = taskMapper;
        this.accountMapper = accountMapper;
    }

    public ClientTaskPointBudget open(
            ClientAiTaskRecord task, String systemInstruction, String userContent) {
        return open(task, systemInstruction, userContent, null, null);
    }

    public ClientTaskPointBudget open(
            ClientAiTaskRecord task, String systemInstruction, String userContent,
            Long priorInputUnits, Long priorOutputUnits) {
        return ClientTaskPointBudget.open(
                this, task, systemInstruction, userContent,
                priorInputUnits, priorOutputUnits);
    }

    @Transactional
    public ReservationResult reserveTo(
            long userId, String taskPublicId, long targetPoints) {
        final ClientAiTaskRecord task = taskMapper.findByUserAndPublicIdForUpdate(
                userId, taskPublicId);
        if (task == null) {
            throw new BusinessException(BusinessCode.AI_TASK_NOT_FOUND, "AI 任务不存在");
        }
        if (task.status() != AiTaskStatus.RUNNING) {
            throw new BusinessException(BusinessCode.AI_TASK_STATUS_CONFLICT,
                    "AI 任务已经停止");
        }
        if (targetPoints <= task.reservedPoints()) {
            return new ReservationResult(true, task.reservedPoints());
        }
        final long additional = Math.subtractExact(targetPoints, task.reservedPoints());
        final PointAccountRecord account = accountMapper.findByUserIdForUpdate(userId);
        if (account == null || accountMapper.reserveTaskPoints(
                account.id(), account.version(), additional) != 1) {
            return new ReservationResult(false, task.reservedPoints());
        }
        if (taskMapper.increaseReservation(
                task.id(), task.reservedPoints(), additional) != 1) {
            throw new IllegalStateException("任务流式积分预留更新异常");
        }
        return new ReservationResult(true, targetPoints);
    }

    public record ReservationResult(boolean allowed, long reservedPoints) {
    }
}
