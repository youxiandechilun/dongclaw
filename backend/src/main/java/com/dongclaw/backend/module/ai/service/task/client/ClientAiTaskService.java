package com.dongclaw.backend.module.ai.service.task.client;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.security.TokenGenerator;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.common.web.UserPrincipal;
import com.dongclaw.backend.module.ai.mapper.client.ClientAiTaskMapper;
import com.dongclaw.backend.module.ai.model.request.client.CancelClientTaskRequest;
import com.dongclaw.backend.module.ai.model.request.client.ConfirmClientTaskRequest;
import com.dongclaw.backend.module.ai.model.request.client.CreateClientTaskRequest;
import com.dongclaw.backend.module.ai.model.response.client.ClientTaskResponses;
import com.dongclaw.backend.module.ai.model.task.AiTaskStatus;
import com.dongclaw.backend.module.ai.model.task.AiTaskStageRecord;
import com.dongclaw.backend.module.ai.model.task.client.ClientAiTaskRecord;
import com.dongclaw.backend.module.ai.model.task.client.ClientAiTaskRetryCreation;
import com.dongclaw.backend.module.conversation.service.ClientSessionService;
import com.dongclaw.backend.module.point.mapper.PointAccountMapper;
import com.dongclaw.backend.module.point.mapper.PointTransactionMapper;
import com.dongclaw.backend.module.point.model.enums.PointTransactionSource;
import com.dongclaw.backend.module.point.model.enums.PointTransactionType;
import com.dongclaw.backend.module.point.model.record.PointAccountRecord;
import com.dongclaw.backend.module.point.model.record.PointTransactionCreation;
import com.dongclaw.backend.module.skill.service.runtime.SkillExecutionContextService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;

@Service
public class ClientAiTaskService {
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");
    private final ClientAiTaskMapper taskMapper;
    private final ClientSessionService sessionService;
    private final PointAccountMapper accountMapper;
    private final PointTransactionMapper transactionMapper;
    private final PublicIdGenerator publicIdGenerator;
    private final TokenGenerator tokenGenerator;
    private final ClientTaskMediaInputService mediaInputService;
    private final ClientAiTaskCreationService creationService;
    private final SkillExecutionContextService skillContextService;
    private final ClientTaskStreamService streamService;
    public ClientAiTaskService(
            ClientAiTaskMapper taskMapper, ClientSessionService sessionService,
            PointAccountMapper accountMapper, PointTransactionMapper transactionMapper,
            PublicIdGenerator publicIdGenerator, TokenGenerator tokenGenerator,
            ClientTaskMediaInputService mediaInputService,
            ClientAiTaskCreationService creationService,
            SkillExecutionContextService skillContextService,
            ClientTaskStreamService streamService) {
        this.taskMapper = taskMapper;
        this.sessionService = sessionService;
        this.accountMapper = accountMapper;
        this.transactionMapper = transactionMapper;
        this.publicIdGenerator = publicIdGenerator;
        this.tokenGenerator = tokenGenerator;
        this.mediaInputService = mediaInputService;
        this.creationService = creationService;
        this.skillContextService = skillContextService;
        this.streamService = streamService;
    }

    @Transactional
    public ClientTaskResponses.Detail create(
            UserPrincipal principal, CreateClientTaskRequest request, String idempotencyKey) {
        return detail(creationService.create(principal, request, idempotencyKey));
    }

    @Transactional(readOnly = true)
    public ClientTaskResponses.Estimate estimate(UserPrincipal principal, String taskId) {
        final ClientAiTaskRecord task = required(principal.userId(), taskId);
        final PointAccountRecord account = accountMapper.findByUserId(principal.userId());
        if (account == null) {
            throw new BusinessException(BusinessCode.POINTS_INSUFFICIENT, "用户积分账户不存在");
        }
        final long estimatedPoints = effectiveEstimate(task);
        return new ClientTaskResponses.Estimate(
                task.publicId(), taskName(task),
                List.of(new ClientTaskResponses.EstimateItem(
                        "任务执行预留", Long.toString(estimatedPoints))),
                Long.toString(estimatedPoints), Long.toString(account.availablePoints()),
                canReserve(task, account.availablePoints(), estimatedPoints), true);
    }

    @Transactional
    public ClientTaskResponses.Detail confirm(
            UserPrincipal principal, String taskId,
            ConfirmClientTaskRequest request, String idempotencyKey) {
        validateKey(idempotencyKey);
        final long acknowledged = parsePoints(request.acknowledgedPoints());
        final ClientAiTaskRecord task = requiredForUpdate(principal.userId(), taskId);
        final String keyHash = tokenGenerator.hash("client-task-confirm:" + idempotencyKey);
        final String fingerprint = tokenGenerator.hash(taskId + ":" + acknowledged);
        if (task.confirmationIdempotencyKeyHash() != null) {
            if (task.confirmationIdempotencyKeyHash().equals(keyHash)
                    && task.confirmationRequestFingerprint().equals(fingerprint)) {
                return detail(task);
            }
            throw new BusinessException(BusinessCode.COMMON_IDEMPOTENCY_CONFLICT,
                    "任务已经使用其他确认请求处理");
        }
        if (task.status() != AiTaskStatus.CREATED) {
            throw statusConflict("当前任务状态不能确认积分");
        }
        if (acknowledged != effectiveEstimate(task)) {
            throw statusConflict("确认积分与当前预估不一致，请重新获取预估");
        }
        final PointAccountRecord account = accountMapper.findByUserIdForUpdate(principal.userId());
        final long reservation = account == null ? 0 : initialReservation(
                task, account.availablePoints(), acknowledged);
        if (account == null || reservation <= 0
                || accountMapper.reserveTaskPoints(
                        account.id(), account.version(), reservation) != 1) {
            throw new BusinessException(BusinessCode.POINTS_INSUFFICIENT, "可用积分不足");
        }
        recordPoints(account, task, -reservation, account.availablePoints() - reservation,
                PointTransactionType.TASK_RESERVATION, "AI 任务积分预留",
                "TASK_RESERVATION:", keyHash, fingerprint);
        if (taskMapper.confirm(task.id(), task.version(), reservation, keyHash, fingerprint) != 1) {
            throw statusConflict("任务状态已变化，请重新获取任务详情");
        }
        return detail(required(principal.userId(), taskId));
    }

    public ClientTaskResponses.Detail detail(UserPrincipal principal, String taskId) {
        return detail(required(principal.userId(), taskId));
    }

    public ClientTaskResponses.StatusPoll status(UserPrincipal principal, String taskId) {
        final ClientTaskResponses.Detail detail = detail(principal, taskId);
        final boolean terminal = detail.status() == AiTaskStatus.CANCELLED
                || detail.status() == AiTaskStatus.SETTLED;
        final int nextPollAfterMs = 500;
        return new ClientTaskResponses.StatusPoll(
                detail.status(), detail, terminal ? null : nextPollAfterMs);
    }

    public List<ClientTaskResponses.Running> running(UserPrincipal principal) {
        return taskMapper.runningByUser(principal.userId()).stream()
                .map(task -> new ClientTaskResponses.Running(
                        task.publicId(), task.sessionPublicId(), task.assistantPublicId(),
                        task.assistantName(), task.assistantAvatarUrl(), taskName(task),
                        task.status(), task.originChannelLabel(), task.updatedAt()))
                .toList();
    }

    @Transactional
    public ClientTaskResponses.Detail cancel(
            UserPrincipal principal, String taskId, CancelClientTaskRequest request) {
        final ClientAiTaskRecord task = requiredForUpdate(principal.userId(), taskId);
        cancelLocked(principal, task, request.reason());
        return detail(required(principal.userId(), taskId));
    }

    @Transactional
    public void interruptSession(UserPrincipal principal, String sessionPublicId) {
        sessionService.requiredOwned(principal, sessionPublicId);
        final List<String> taskIds = taskMapper.findActivePublicIdsBySession(
                principal.userId(), sessionPublicId);
        for (String taskId : taskIds) {
            cancelLocked(principal, requiredForUpdate(principal.userId(), taskId),
                    "用户中断会话任务");
        }
    }

    @Transactional
    public ClientTaskResponses.Detail retry(
            UserPrincipal principal, String sourceTaskId, String idempotencyKey) {
        validateKey(idempotencyKey);
        final ClientAiTaskRecord source = required(principal.userId(), sourceTaskId);
        if (source.status() != AiTaskStatus.CANCELLED
                && (source.status() != AiTaskStatus.SETTLED || source.errorCode() == null)) {
            throw statusConflict("只有失败结算或已取消的任务可以重试");
        }
        final String keyHash = tokenGenerator.hash("client-task-retry:" + idempotencyKey);
        final String fingerprint = tokenGenerator.hash("retry:" + sourceTaskId);
        final ClientAiTaskRecord replay = taskMapper.findByUserAndIdempotencyHash(
                principal.userId(), keyHash);
        if (replay != null) {
            return replay(replay, fingerprint);
        }
        final String publicId = publicIdGenerator.generate();
        final ClientAiTaskRetryCreation creation = new ClientAiTaskRetryCreation(
                publicId, source.id(), source.userId(), source.sessionId(),
                source.sourceMessageId(), source.assistantVersionId(),
                source.customAssistantRoleVersionId(), source.assistantCode(),
                source.assistantType(), source.assistantPublicId(),
                source.taskType(), source.inputType(),
                source.localWorkspaceEnabled(),
                source.connectionVersionId(), source.modelId(),
                source.sceneRouteId(), source.billingRuleId(),
                Math.addExact(source.attemptNumber(), 1), keyHash, fingerprint,
                RequestContext.requestId());
        if (taskMapper.insertRetry(creation) != 1) {
            final ClientAiTaskRecord concurrent = taskMapper.findByUserAndIdempotencyHash(
                    principal.userId(), keyHash);
            if (concurrent == null) {
                throw new IllegalStateException("客户端任务重试记录写入异常");
            }
            return replay(concurrent, fingerprint);
        }
        final ClientAiTaskRecord created = required(principal.userId(), publicId);
        mediaInputService.copy(source.id(), created.id());
        skillContextService.copy(source.id(), created.id());
        return detail(created);
    }

    private void releaseReservation(UserPrincipal principal, ClientAiTaskRecord task) {
        final PointAccountRecord account = accountMapper.findByUserIdForUpdate(principal.userId());
        if (account == null || accountMapper.releaseTaskPoints(
                account.id(), account.version(), task.reservedPoints()) != 1) {
            throw new IllegalStateException("任务预留积分释放异常");
        }
        recordPoints(account, task, task.reservedPoints(),
                account.availablePoints() + task.reservedPoints(),
                PointTransactionType.TASK_REFUND, "取消任务释放预留积分",
                "TASK_CANCEL_RELEASE:", null, null);
    }

    private void cancelLocked(
            UserPrincipal principal, ClientAiTaskRecord task, String reason) {
        if (task.status() == AiTaskStatus.POINTS_RESERVED
                || task.status() == AiTaskStatus.RUNNING
                || task.status() == AiTaskStatus.WAITING_LOCAL
                || task.status() == AiTaskStatus.WAITING_DOWNLOAD) {
            releaseReservation(principal, task);
        } else if (task.status() != AiTaskStatus.CREATED) {
            throw statusConflict("当前任务状态不能取消");
        }
        final OffsetDateTime completedAt = OffsetDateTime.now(BUSINESS_ZONE);
        taskMapper.cancelRunningStages(task.id(), completedAt);
        if (taskMapper.cancel(task.id(), task.version(), task.status(), reason, completedAt) != 1) {
            throw statusConflict("任务状态已变化，请重新获取任务详情");
        }
    }

    private void recordPoints(
            PointAccountRecord account, ClientAiTaskRecord task, long delta, long balanceAfter,
            PointTransactionType type, String description, String referencePrefix,
            String keyHash, String fingerprint) {
        if (transactionMapper.insert(new PointTransactionCreation(
                publicIdGenerator.generate(), account.id(), type, delta, balanceAfter,
                referencePrefix + task.publicId(), description, PointTransactionSource.TASK,
                null, keyHash, fingerprint, RequestContext.requestId())) != 1) {
            throw new IllegalStateException("任务积分流水写入异常");
        }
    }

    private ClientTaskResponses.Detail replay(ClientAiTaskRecord task, String fingerprint) {
        if (!fingerprint.equals(task.requestFingerprint())) {
            throw new BusinessException(BusinessCode.COMMON_IDEMPOTENCY_CONFLICT,
                    "相同 Idempotency-Key 已用于不同任务创建请求");
        }
        return detail(task);
    }

    private ClientTaskResponses.Detail detail(ClientAiTaskRecord task) {
        final ClientTaskStreamService.Snapshot stream = streamService.snapshot(task.publicId());
        final String reserved = task.reservedPoints() == 0 ? null
                : Long.toString(task.reservedPoints());
        final String settled = task.status() == AiTaskStatus.SETTLED
                ? Long.toString(task.settledPoints()) : null;
        final String released = task.status() == AiTaskStatus.SETTLED
                || task.status() == AiTaskStatus.CANCELLED
                ? Long.toString(task.reservedPoints() - task.settledPoints()) : null;
        return new ClientTaskResponses.Detail(
                task.publicId(), task.sessionPublicId(), task.assistantPublicId(),
                task.assistantName(), taskName(task), task.status(), taskMapper.findStages(task.id())
                        .stream().map(this::step).toList(), List.of(),
                reserved, settled, released, task.errorMessage(),
                task.status() == AiTaskStatus.FAILED
                        || task.status() == AiTaskStatus.SETTLED && task.errorCode() != null,
                task.originChannelLabel(), stream.text(), stream.revision(),
                task.createdAt(), task.completedAt());
    }

    private ClientTaskResponses.Step step(AiTaskStageRecord stage) {
        return new ClientTaskResponses.Step(
                stage.publicId(), stageLabel(stage.stageCode()),
                ClientTaskResponses.StepState.valueOf(stage.status()), null);
    }

    private String stageLabel(String stageCode) {
        return switch (stageCode) {
            case "TEXT_GENERATION" -> "生成内容";
            case "ARTIFACT_CONTENT" -> "编写成果文件内容";
            case "LOCAL_ACTION_PLAN" -> "准备 U 盘本地操作";
            case "IMAGE_UNDERSTANDING" -> "识别参考图片";
            case "PROMPT_REASONING" -> "理解需求并生成提示词";
            case "IMAGE_GENERATION" -> "生成图片";
            case "VIDEO_GENERATION" -> "生成视频";
            case "LOCAL_WORKSPACE" -> "创建 U 盘成果文件或执行本地动作";
            default -> "处理任务";
        };
    }

    private ClientAiTaskRecord required(long userId, String taskId) {
        final ClientAiTaskRecord task = taskMapper.findByUserAndPublicId(userId, taskId);
        if (task == null) {
            throw new BusinessException(BusinessCode.AI_TASK_NOT_FOUND, "AI 任务不存在");
        }
        return task;
    }

    private ClientAiTaskRecord requiredForUpdate(long userId, String taskId) {
        final ClientAiTaskRecord task = taskMapper.findByUserAndPublicIdForUpdate(userId, taskId);
        if (task == null) {
            throw new BusinessException(BusinessCode.AI_TASK_NOT_FOUND, "AI 任务不存在");
        }
        return task;
    }

    private String taskName(ClientAiTaskRecord task) {
        return task.assistantName() + "任务";
    }

    private long parsePoints(String value) {
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException exception) {
            throw statusConflict("确认积分超出允许范围");
        }
    }

    private void validateKey(String value) {
        if (value == null || value.isBlank() || value.length() > 128) {
            throw new BusinessException(BusinessCode.COMMON_VALIDATION_FAILED,
                    "Idempotency-Key 长度必须在 1 到 128 之间");
        }
    }

    private boolean canReserve(ClientAiTaskRecord task, long availablePoints, long points) {
        if ("TEXT".equals(task.taskType()) || "VISION_TEXT".equals(task.taskType())) {
            return availablePoints > PointAccountMapper.TASK_CREDIT_FLOOR;
        }
        return availablePoints - points >= PointAccountMapper.TASK_CREDIT_FLOOR;
    }

    private long initialReservation(
            ClientAiTaskRecord task, long availablePoints, long acknowledgedPoints) {
        if (!"TEXT".equals(task.taskType()) && !"VISION_TEXT".equals(task.taskType())) {
            return canReserve(task, availablePoints, acknowledgedPoints)
                    ? acknowledgedPoints : 0;
        }
        return Math.min(acknowledgedPoints,
                Math.max(0, availablePoints - PointAccountMapper.TASK_CREDIT_FLOOR));
    }

    private long effectiveEstimate(ClientAiTaskRecord task) {
        if ("IMAGE_GENERATION".equals(task.taskType()) && task.imagePoints() != null) {
            return task.imagePoints();
        }
        if ("VIDEO_GENERATION".equals(task.taskType())
                && task.videoSecondPoints() != null) {
            return Math.multiplyExact(task.videoSecondPoints(),
                    ClientVideoDurationParser.requestedSeconds(task.sourceMessageContent()));
        }
        return task.estimatedPoints();
    }


    private BusinessException statusConflict(String message) {
        return new BusinessException(BusinessCode.AI_TASK_STATUS_CONFLICT, message);
    }
}
