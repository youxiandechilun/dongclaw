package com.dongclaw.backend.module.ai.service.task.client;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.security.TokenGenerator;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.module.ai.mapper.AiTaskMapper;
import com.dongclaw.backend.module.ai.mapper.AiUsageMapper;
import com.dongclaw.backend.module.ai.mapper.client.ClientAiTaskMapper;
import com.dongclaw.backend.module.ai.model.connection.AiConnectionRecord;
import com.dongclaw.backend.module.ai.model.model.AiModelRecord;
import com.dongclaw.backend.module.ai.model.price.AiUsageCostEstimate;
import com.dongclaw.backend.module.ai.model.task.AiTaskStatus;
import com.dongclaw.backend.module.ai.model.task.client.ClientAiTaskRecord;
import com.dongclaw.backend.module.ai.model.task.client.ClientTaskStageCreation;
import com.dongclaw.backend.module.ai.model.usage.AiCostBasis;
import com.dongclaw.backend.module.ai.model.usage.AiUsageCreation;
import com.dongclaw.backend.module.ai.provider.model.AiTextGenerationResult;
import com.dongclaw.backend.module.ai.service.price.AiModelPriceService;
import com.dongclaw.backend.module.conversation.mapper.ChatMessageMapper;
import com.dongclaw.backend.module.conversation.mapper.ChatSessionMapper;
import com.dongclaw.backend.module.conversation.model.message.ChatMessageCreation;
import com.dongclaw.backend.module.conversation.model.message.ChatMessageRole;
import com.dongclaw.backend.module.point.mapper.PointAccountMapper;
import com.dongclaw.backend.module.point.mapper.PointTransactionMapper;
import com.dongclaw.backend.module.point.model.enums.PointTransactionSource;
import com.dongclaw.backend.module.point.model.enums.PointTransactionType;
import com.dongclaw.backend.module.point.model.record.PointAccountRecord;
import com.dongclaw.backend.module.point.model.record.PointTransactionCreation;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Optional;

@Service
public class ClientAiTaskLifecycleService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    private final ClientAiTaskMapper lifecycleMapper;
    private final AiTaskMapper taskMapper;
    private final AiUsageMapper usageMapper;
    private final ChatMessageMapper messageMapper;
    private final ChatSessionMapper sessionMapper;
    private final PointAccountMapper accountMapper;
    private final PointTransactionMapper transactionMapper;
    private final AiModelPriceService priceService;
    private final PublicIdGenerator publicIdGenerator;
    private final TokenGenerator tokenGenerator;

    public ClientAiTaskLifecycleService(
            ClientAiTaskMapper lifecycleMapper, AiTaskMapper taskMapper,
            AiUsageMapper usageMapper, ChatMessageMapper messageMapper,
            ChatSessionMapper sessionMapper, PointAccountMapper accountMapper,
            PointTransactionMapper transactionMapper, AiModelPriceService priceService,
            PublicIdGenerator publicIdGenerator, TokenGenerator tokenGenerator) {
        this.lifecycleMapper = lifecycleMapper;
        this.taskMapper = taskMapper;
        this.usageMapper = usageMapper;
        this.messageMapper = messageMapper;
        this.sessionMapper = sessionMapper;
        this.accountMapper = accountMapper;
        this.transactionMapper = transactionMapper;
        this.priceService = priceService;
        this.publicIdGenerator = publicIdGenerator;
        this.tokenGenerator = tokenGenerator;
    }

    @Transactional
    public Optional<ClientAiTaskRecord> start(long userId, String taskId) {
        final ClientAiTaskRecord task = required(userId, taskId);
        if (task.status() == AiTaskStatus.SETTLED || task.status() == AiTaskStatus.CANCELLED) {
            return Optional.empty();
        }
        if (task.status() != AiTaskStatus.POINTS_RESERVED) {
            throw statusConflict("当前任务状态不能开始执行");
        }
        final OffsetDateTime startedAt = OffsetDateTime.now(BUSINESS_ZONE);
        if (lifecycleMapper.markRunning(task.id(), task.version(), startedAt) != 1) {
            throw statusConflict("任务状态已变化，请重新获取任务详情");
        }
        return Optional.of(required(userId, taskId));
    }

    public boolean isCancelled(long userId, String taskId) {
        return lifecycleMapper.findStatus(userId, taskId) == AiTaskStatus.CANCELLED;
    }

    @Transactional
    public long startAttempt(ClientAiTaskRecord task, int attemptNumber) {
        return startStage(task, attemptNumber, "TEXT_GENERATION");
    }

    @Transactional
    public long startStage(
            ClientAiTaskRecord task, int stageNumber, String stageCode) {
        final String stagePublicId = publicIdGenerator.generate();
        if (lifecycleMapper.insertStage(new ClientTaskStageCreation(
                stagePublicId, task.id(), stageNumber, stageCode, "RUNNING",
                OffsetDateTime.now(BUSINESS_ZONE))) != 1) {
            throw new IllegalStateException("任务阶段写入异常");
        }
        final Long stageId = lifecycleMapper.findStageId(stagePublicId);
        if (stageId == null) {
            throw new IllegalStateException("任务阶段写入后不可见");
        }
        return stageId;
    }

    @Transactional
    public void recordFailedAttempt(
            ClientAiTaskRecord task, long stageId, AiModelRecord model,
            AiConnectionRecord connection, String code, Long latencyMs) {
        final OffsetDateTime completedAt = OffsetDateTime.now(BUSINESS_ZONE);
        insertUsage(task, stageId, model, connection, null, null, null,
                latencyMs, false, code, completedAt);
        if (lifecycleMapper.completeStage(
                stageId, "FAILED", null, code, completedAt) != 1) {
            throw statusConflict("任务重试阶段状态写入异常");
        }
    }

    @Transactional
    public void recordSuccessfulAttempt(
            ClientAiTaskRecord task, long stageId, AiModelRecord model,
            AiConnectionRecord connection, AiTextGenerationResult result) {
        final OffsetDateTime completedAt = OffsetDateTime.now(BUSINESS_ZONE);
        insertUsage(task, stageId, model, connection, result.providerRequestId(),
                result.usage().inputUnits(), result.usage().outputUnits(),
                result.latencyMs(), true, "PROVIDER_SUCCESS", completedAt);
        if (lifecycleMapper.completeStage(
                stageId, "SUCCEEDED", result.providerRequestId(), null, completedAt) != 1) {
            throw statusConflict("任务生成阶段状态写入异常");
        }
    }

    @Transactional
    public void succeed(
            ClientAiTaskRecord task, long stageId, AiModelRecord model,
            AiConnectionRecord connection, AiTextGenerationResult result) {
        completeWithMessage(task, stageId, model, connection, result,
                null, null, true);
    }

    @Transactional
    public void succeedWithPriorUsage(
            ClientAiTaskRecord task, long stageId, AiModelRecord model,
            AiConnectionRecord connection, AiTextGenerationResult result,
            Long priorInputUnits, Long priorOutputUnits) {
        completeWithMessage(task, stageId, model, connection, result,
                priorInputUnits, priorOutputUnits, true);
    }

    @Transactional
    public void completeLocal(
            ClientAiTaskRecord task, long stageId, AiModelRecord model,
            AiConnectionRecord connection, AiTextGenerationResult result,
            Long firstInputUnits, Long firstOutputUnits, boolean localSucceeded) {
        completeWithMessage(task, stageId, model, connection, result,
                firstInputUnits, firstOutputUnits, localSucceeded);
    }

    @Transactional
    public void completeLocalDirect(ClientAiTaskRecord task, String message,
            Long firstInputUnits, Long firstOutputUnits,
            boolean localSucceeded) {
        final OffsetDateTime completedAt = OffsetDateTime.now(BUSINESS_ZONE);
        insertAssistantMessage(task, message, completedAt);
        if (lifecycleMapper.completeExecution(task.id(), task.version(), localSucceeded
                        ? AiTaskStatus.SUCCEEDED : AiTaskStatus.FAILED,
                null, localSucceeded ? null : "LOCAL_ACTION_FAILED",
                localSucceeded ? null : "本地成果文件创建失败", completedAt) != 1) {
            throw statusConflict("本地成果任务完成状态写入失败");
        }
        final long settledPoints = localSucceeded ? calculateSettledPoints(
                task, firstInputUnits, firstOutputUnits)
                : Math.min(task.failureChargePoints(), task.reservedPoints());
        settle(required(task.userId(), task.publicId()), settledPoints,
                localSucceeded ? null : "LOCAL_ACTION_FAILED",
                localSucceeded ? null : "本地成果文件创建失败", completedAt);
    }

    @Transactional
    public void stopForPointBudget(
            ClientAiTaskRecord task, long stageId, AiModelRecord model,
            AiConnectionRecord connection, String partialText,
            long estimatedInputUnits, long estimatedOutputUnits,
            long settledPoints, Long latencyMs) {
        final OffsetDateTime completedAt = OffsetDateTime.now(BUSINESS_ZONE);
        insertUsage(task, stageId, model, connection, null,
                estimatedInputUnits, estimatedOutputUnits, latencyMs,
                false, "AI_TASK_POINT_BUDGET_EXCEEDED", completedAt);
        if (partialText != null && !partialText.isBlank()) {
            final String content = partialText
                    + "\n\n（可用积分已达到最低额度，生成已停止；以上内容已保留。）";
            insertAssistantMessage(task, content, completedAt);
        }
        if (lifecycleMapper.completeStage(stageId, "FAILED", null,
                "AI_TASK_POINT_BUDGET_EXCEEDED", completedAt) != 1
                || lifecycleMapper.completeExecution(
                task.id(), task.version(), AiTaskStatus.FAILED, null,
                "AI_TASK_POINT_BUDGET_EXCEEDED",
                "可用积分已达到最低额度，生成已停止", completedAt) != 1) {
            throw statusConflict("任务积分额度停止状态写入失败");
        }
        settle(required(task.userId(), task.publicId()), settledPoints,
                "AI_TASK_POINT_BUDGET_EXCEEDED",
                "可用积分已达到最低额度，生成已停止", completedAt);
    }

    private void completeWithMessage(
            ClientAiTaskRecord task, long stageId, AiModelRecord model,
            AiConnectionRecord connection, AiTextGenerationResult result,
            Long priorInputUnits, Long priorOutputUnits, boolean executionSucceeded) {
        final OffsetDateTime completedAt = OffsetDateTime.now(BUSINESS_ZONE);
        insertUsage(task, stageId, model, connection, result.providerRequestId(),
                result.usage().inputUnits(), result.usage().outputUnits(),
                result.latencyMs(), true, "PROVIDER_SUCCESS", completedAt);
        insertAssistantMessage(task, result.text(), completedAt);
        if (lifecycleMapper.completeStage(
                stageId, "SUCCEEDED", result.providerRequestId(), null, completedAt) != 1
                || lifecycleMapper.completeExecution(
                task.id(), task.version(), executionSucceeded
                        ? AiTaskStatus.SUCCEEDED : AiTaskStatus.FAILED,
                result.providerRequestId(), executionSucceeded ? null : "LOCAL_ACTION_FAILED",
                executionSucceeded ? null : "本地工作区动作执行失败", completedAt) != 1) {
            throw statusConflict("任务完成状态写入失败");
        }
        final long settledPoints = executionSucceeded
                ? calculateSettledPoints(task,
                sumUnits(priorInputUnits, result.usage().inputUnits()),
                sumUnits(priorOutputUnits, result.usage().outputUnits()))
                : Math.min(task.failureChargePoints(), task.reservedPoints());
        settle(required(task.userId(), task.publicId()), settledPoints,
                executionSucceeded ? null : "LOCAL_ACTION_FAILED",
                executionSucceeded ? null : "本地工作区动作执行失败", completedAt);
    }

    @Transactional
    public void fail(
            ClientAiTaskRecord task, long stageId, AiModelRecord model,
            AiConnectionRecord connection, String code, String message, Long latencyMs) {
        final OffsetDateTime completedAt = OffsetDateTime.now(BUSINESS_ZONE);
        if (model != null && connection != null) {
            insertUsage(task, stageId, model, connection, null, null, null,
                    latencyMs, false, code, completedAt);
        }
        insertAssistantMessage(task, failureNotice(code), completedAt);
        if (lifecycleMapper.completeStage(
                stageId, "FAILED", null, code, completedAt) != 1
                || lifecycleMapper.completeExecution(
                task.id(), task.version(), AiTaskStatus.FAILED,
                null, code, safeMessage(message), completedAt) != 1) {
            throw statusConflict("任务失败状态写入异常");
        }
        settle(required(task.userId(), task.publicId()),
                Math.min(task.failureChargePoints(), task.reservedPoints()),
                code, safeMessage(message), completedAt);
    }

    private void settle(
            ClientAiTaskRecord task, long settledPoints, String errorCode,
            String errorMessage, OffsetDateTime completedAt) {
        final long releasedPoints = task.reservedPoints() - settledPoints;
        final PointAccountRecord account = accountMapper.findByUserIdForUpdate(task.userId());
        if (account == null || accountMapper.settleTaskPoints(
                account.id(), account.version(), task.reservedPoints(),
                settledPoints, releasedPoints) != 1) {
            throw new IllegalStateException("任务积分结算异常");
        }
        if (transactionMapper.insert(new PointTransactionCreation(
                publicIdGenerator.generate(), account.id(), PointTransactionType.TASK_SETTLEMENT,
                -settledPoints, account.availablePoints() + releasedPoints,
                "TASK_SETTLEMENT:" + task.publicId(),
                errorCode == null ? "AI 任务成功结算" : "AI 任务失败结算",
                PointTransactionSource.TASK, null, null, null,
                RequestContext.requestId())) != 1) {
            throw new IllegalStateException("任务结算流水写入异常");
        }
        if (taskMapper.settle(task.id(), task.version(), settledPoints,
                errorCode, errorMessage, completedAt) != 1) {
            throw statusConflict("任务结算状态写入失败");
        }
    }

    private void insertAssistantMessage(
            ClientAiTaskRecord task, String content, OffsetDateTime completedAt) {
        if (messageMapper.insert(new ChatMessageCreation(
                publicIdGenerator.generate(), task.sessionId(), ChatMessageRole.ASSISTANT,
                task.sourceMessageOrigin(), task.originChannelLabel(), content,
                tokenGenerator.hash(content), completedAt.plusHours(24),
                task.id(), null, null)) != 1) {
            throw new IllegalStateException("助手消息写入异常");
        }
        if (sessionMapper.touch(task.sessionId(), task.userId(), completedAt) != 1) {
            throw new IllegalStateException("会话活跃时间更新异常");
        }
    }

    private void insertUsage(
            ClientAiTaskRecord task, long stageId, AiModelRecord model,
            AiConnectionRecord connection, String providerRequestId,
            Long inputUnits, Long outputUnits, Long latencyMs,
            boolean succeeded, String resultCode, OffsetDateTime occurredAt) {
        final long videoSeconds = ClientVideoDurationParser.requestedSeconds(
                task.sourceMessageContent());
        final Optional<AiUsageCostEstimate> estimate = model.imageGeneration()
                ? priceService.estimateImageCost(model.id())
                : model.videoGeneration()
                ? priceService.estimateVideoCost(model.id(), videoSeconds)
                : priceService.estimateTextCost(model.id(), inputUnits, outputUnits);
        if (usageMapper.insert(new AiUsageCreation(
                publicIdGenerator.generate(), task.id(), stageId,
                connection.id(), model.id(),
                estimate.map(AiUsageCostEstimate::priceVersionId).orElse(null),
                providerRequestId, null, inputUnits, outputUnits,
                model.imageGeneration() ? 1 : null,
                model.videoGeneration() ? videoSeconds : null,
                estimate.isPresent() ? AiCostBasis.ESTIMATED : AiCostBasis.UNKNOWN,
                estimate.map(AiUsageCostEstimate::costMinor).orElse(null),
                estimate.map(AiUsageCostEstimate::currency).orElse(null),
                latencyMs, succeeded, resultCode, occurredAt)) != 1) {
            throw new IllegalStateException("AI 用量记录写入异常");
        }
    }

    private long calculateSettledPoints(
            ClientAiTaskRecord task, Long inputUnits, Long outputUnits) {
        if ("IMAGE_GENERATION".equals(task.taskType()) && task.imagePoints() != null) {
            return Math.min(task.maximumSettledPoints(), task.imagePoints());
        }
        if ("VIDEO_GENERATION".equals(task.taskType())
                && task.videoSecondPoints() != null) {
            return Math.min(task.maximumSettledPoints(), Math.multiplyExact(
                    task.videoSecondPoints(), ClientVideoDurationParser.requestedSeconds(
                            task.sourceMessageContent())));
        }
        long points = task.basePoints();
        points = Math.addExact(points, unitPoints(inputUnits, task.inputUnitsPerPoint()));
        points = Math.addExact(points, unitPoints(outputUnits, task.outputUnitsPerPoint()));
        return Math.min(task.maximumSettledPoints(), points);
    }
    private long unitPoints(Long units, Long unitsPerPoint) {
        if (units == null || unitsPerPoint == null || unitsPerPoint <= 0 || units == 0) {
            return 0;
        }
        return 1 + (units - 1) / unitsPerPoint;
    }
    private Long sumUnits(Long first, Long second) {
        if (first == null) {
            return second;
        }
        if (second == null) {
            return first;
        }
        return Math.addExact(first, second);
    }
    private ClientAiTaskRecord required(long userId, String taskId) {
        final ClientAiTaskRecord task = lifecycleMapper.findByUserAndPublicIdForUpdate(
                userId, taskId);
        if (task == null) {
            throw new BusinessException(BusinessCode.AI_TASK_NOT_FOUND, "AI 任务不存在");
        }
        return task;
    }
    private String safeMessage(String message) {
        if (message == null || message.isBlank()) {
            return "AI 服务执行失败";
        }
        return message.length() <= 255 ? message : message.substring(0, 255);
    }

    private String failureNotice(String code) {
        return switch (code == null ? "" : code) {
            case "AI_TASK_TIMEOUT" ->
                    "本次生成已超时，任务已经停止。请求记录已保留，你可以点击重试。";
            case "AI_PROVIDER_COMMUNICATION_FAILED" ->
                    "AI 服务连接在生成过程中中断，本次没有得到完整结果。请求记录已保留，你可以点击重试。";
            case "OPENAI_GENERATION_RESPONSE_INVALID", "OPENAI_GENERATION_REASONING_ONLY",
                    "OPENAI_GENERATION_STREAM_INCOMPLETE", "AI_PROVIDER_RESPONSE_INVALID" ->
                    "AI 服务没有返回可用的完整结果，本次任务未完成。请求记录已保留，你可以点击重试。";
            case "LOCAL_ACTION_FAILED" ->
                    "成果文件创建失败，任务记录和错误信息已保留。请检查提示后重试。";
            default -> "本次任务执行失败，没有生成有效结果。请求记录已保留，你可以点击重试。";
        };
    }

    private BusinessException statusConflict(String message) {
        return new BusinessException(BusinessCode.AI_TASK_STATUS_CONFLICT, message);
    }
}
