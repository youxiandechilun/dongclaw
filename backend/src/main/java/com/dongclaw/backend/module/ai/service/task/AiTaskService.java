package com.dongclaw.backend.module.ai.service.task;

import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.security.TokenGenerator;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.module.ai.mapper.AiTaskMapper;
import com.dongclaw.backend.module.ai.model.request.task.AiTaskPageQuery;
import com.dongclaw.backend.module.ai.model.request.task.UserAiTaskPageCriteria;
import com.dongclaw.backend.module.ai.model.request.task.AiTaskPointRefundRequest;
import com.dongclaw.backend.module.ai.model.response.task.AiTaskDetailResponse;
import com.dongclaw.backend.module.ai.model.response.task.AiTaskPointRefundResponse;
import com.dongclaw.backend.module.ai.model.response.task.AiTaskResponse;
import com.dongclaw.backend.module.ai.model.response.task.AiTaskStageResponse;
import com.dongclaw.backend.module.ai.model.task.AiTaskPointRefundClaim;
import com.dongclaw.backend.module.ai.model.task.AiTaskPointRefundRecord;
import com.dongclaw.backend.module.ai.model.task.AiTaskRecord;
import com.dongclaw.backend.module.ai.model.task.AiTaskRefundStatus;
import com.dongclaw.backend.module.ai.model.task.AiTaskRetryCreation;
import com.dongclaw.backend.module.ai.model.task.AiTaskStatus;
import com.dongclaw.backend.module.ai.service.usage.AiUsageService;
import com.dongclaw.backend.module.auth.model.enums.AdminOperationEventType;
import com.dongclaw.backend.module.auth.model.enums.AdminResourceType;
import com.dongclaw.backend.module.auth.service.AdminOperationLogService;
import com.dongclaw.backend.module.point.mapper.PointAccountMapper;
import com.dongclaw.backend.module.point.mapper.PointTransactionMapper;
import com.dongclaw.backend.module.point.model.enums.PointTransactionSource;
import com.dongclaw.backend.module.point.model.enums.PointTransactionType;
import com.dongclaw.backend.module.point.model.record.PointAccountRecord;
import com.dongclaw.backend.module.point.model.record.PointTransactionCreation;
import com.dongclaw.backend.module.point.model.record.PointTransactionRecord;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

@Service
public class AiTaskService {

    private final AiTaskMapper taskMapper;
    private final AiUsageService usageService;
    private final PointAccountMapper pointAccountMapper;
    private final PointTransactionMapper pointTransactionMapper;
    private final AdminOperationLogService operationLogService;
    private final PublicIdGenerator publicIdGenerator;
    private final TokenGenerator tokenGenerator;

    public AiTaskService(
            AiTaskMapper taskMapper,
            AiUsageService usageService,
            PointAccountMapper pointAccountMapper,
            PointTransactionMapper pointTransactionMapper,
            AdminOperationLogService operationLogService,
            PublicIdGenerator publicIdGenerator,
            TokenGenerator tokenGenerator) {
        this.taskMapper = taskMapper;
        this.usageService = usageService;
        this.pointAccountMapper = pointAccountMapper;
        this.pointTransactionMapper = pointTransactionMapper;
        this.operationLogService = operationLogService;
        this.publicIdGenerator = publicIdGenerator;
        this.tokenGenerator = tokenGenerator;
    }

    public PageResult<AiTaskResponse> page(AiTaskPageQuery query) {
        final long total = taskMapper.count(query);
        if (total == 0) {
            return PageResult.empty(query.pageNo(), query.pageSize());
        }
        return PageResult.of(taskMapper.page(query).stream().map(this::response).toList(),
                query.pageNo(), query.pageSize(), total);
    }

    public PageResult<AiTaskResponse> pageByUser(String userId, AiTaskPageQuery query) {
        final UserAiTaskPageCriteria criteria = new UserAiTaskPageCriteria(userId, query);
        final long total = taskMapper.countByUser(criteria);
        if (total == 0) {
            return PageResult.empty(query.pageNo(), query.pageSize());
        }
        return PageResult.of(
                taskMapper.pageByUser(criteria).stream().map(this::response).toList(),
                query.pageNo(), query.pageSize(), total);
    }

    public AiTaskDetailResponse detail(String taskId) {
        final AiTaskRecord task = required(taskId);
        return new AiTaskDetailResponse(
                response(task),
                taskMapper.findStages(task.id()).stream()
                        .map(stage -> new AiTaskStageResponse(
                                stage.publicId(), stage.stageNumber(), stage.stageCode(),
                                stage.status(), stage.providerRequestId(), stage.errorCode(),
                                stage.startedAt(), stage.completedAt(), stage.createdAt(),
                                stage.updatedAt()))
                        .toList(),
                usageService.findByTaskId(task.id()));
    }

    @Transactional
    public AiTaskResponse retry(
            String taskId,
            String idempotencyKey,
            AdminPrincipal principal,
            String ipAddress) {
        final AiTaskRecord source = required(taskId);
        requireRetryable(source);
        final String hash = tokenGenerator.hash("ai-task-retry:" + idempotencyKey.strip());
        final AiTaskRecord existing = taskMapper.findByUserAndIdempotencyHash(source.userId(), hash);
        if (existing != null) {
            return resolveExistingRetry(existing, source.id());
        }
        final String publicId = publicIdGenerator.generate();
        final AiTaskRetryCreation creation = new AiTaskRetryCreation(
                publicId, source.userId(), source.deviceId(),
                source.assistantVersionId(), source.customAssistantRoleVersionId(),
                source.assistantCode(),
                source.assistantType(), source.assistantPublicId(), source.taskType(),
                source.inputType(), source.connectionVersionId(), source.modelId(),
                source.sceneRouteId(), source.billingRuleId(), source.id(),
                Math.addExact(source.attemptNumber(), 1), source.clientVersion(),
                hash, RequestContext.requestId());
        if (taskMapper.insertRetry(creation) != 1) {
            return resolveExistingRetry(
                    taskMapper.findByUserAndIdempotencyHash(source.userId(), hash), source.id());
        }
        record(principal, AdminOperationEventType.AI_TASK_RETRIED, publicId, ipAddress);
        return response(required(publicId));
    }

    @Transactional
    public AiTaskPointRefundResponse refundPoints(
            String taskId,
            AiTaskPointRefundRequest request,
            String idempotencyKey,
            AdminPrincipal principal,
            String ipAddress) {
        final long points = parsePositive(request.points());
        final String reason = request.reason().strip();
        final String idempotencyHash = tokenGenerator.hash(idempotencyKey.strip());
        final String fingerprint = tokenGenerator.hash(
                String.join("\n", taskId, Long.toString(points), reason));
        final AiTaskPointRefundRecord existing = taskMapper.findRefundByHash(idempotencyHash);
        if (existing != null) {
            return resolveExistingRefund(existing, fingerprint, taskId);
        }

        final AiTaskRecord task = requiredForUpdate(taskId);
        if (task.settledPoints() - task.refundedPoints() < points) {
            throw new BusinessException(BusinessCode.AI_TASK_REFUND_INVALID,
                    "返还积分不能超过任务尚未返还的已结算积分");
        }
        final String refundPublicId = publicIdGenerator.generate();
        final AiTaskPointRefundClaim claim = new AiTaskPointRefundClaim(
                refundPublicId, task.id(), points, reason, idempotencyHash,
                AiTaskRefundStatus.PROCESSING, fingerprint, principal.administratorId());
        if (taskMapper.insertRefundClaim(claim) != 1) {
            return resolveExistingRefund(
                    taskMapper.findRefundByHash(idempotencyHash), fingerprint, taskId);
        }

        final PointAccountRecord account = pointAccountMapper.findByUserIdForUpdate(task.userId());
        if (account == null) {
            throw new IllegalStateException("AI 任务关联的积分账户不存在");
        }
        final long balanceAfter;
        try {
            balanceAfter = Math.addExact(account.availablePoints(), points);
        } catch (ArithmeticException exception) {
            throw new BusinessException(BusinessCode.AI_TASK_REFUND_INVALID,
                    "积分返还后余额超出允许范围");
        }
        if (pointAccountMapper.updateAvailablePoints(
                account.id(), account.version(), points) != 1) {
            throw new BusinessException(BusinessCode.COMMON_VERSION_CONFLICT,
                    "积分账户已经变化，请刷新后重试");
        }
        final String businessReference = "AI_TASK_REFUND:" + refundPublicId;
        final PointTransactionCreation transaction = new PointTransactionCreation(
                publicIdGenerator.generate(), account.id(), PointTransactionType.TASK_REFUND,
                points, balanceAfter, businessReference, "管理员返还 AI 任务积分",
                PointTransactionSource.ADMIN, principal.administratorId(), idempotencyHash,
                fingerprint, RequestContext.requestId());
        if (pointTransactionMapper.insert(transaction) != 1) {
            throw new IllegalStateException("AI 任务积分返还流水写入异常");
        }
        final PointTransactionRecord stored =
                pointTransactionMapper.findByBusinessReference(businessReference);
        if (stored == null
                || taskMapper.addRefundedPoints(task.id(), task.version(), points) != 1
                || taskMapper.completeRefund(
                        taskMapper.findRefundByHash(idempotencyHash).id(), stored.id()) != 1) {
            throw new IllegalStateException("AI 任务积分返还结果写入异常");
        }
        record(principal, AdminOperationEventType.AI_TASK_POINTS_REFUNDED,
                refundPublicId, ipAddress);
        return resolveExistingRefund(
                taskMapper.findRefundByHash(idempotencyHash), fingerprint, taskId);
    }

    private void requireRetryable(AiTaskRecord task) {
        final boolean failedSettlement = task.status() == AiTaskStatus.SETTLED
                && task.errorCode() != null;
        if (task.status() != AiTaskStatus.FAILED
                && task.status() != AiTaskStatus.CANCELLED
                && !failedSettlement) {
            throw new BusinessException(BusinessCode.AI_TASK_STATUS_CONFLICT,
                    "只有失败或取消的 AI 任务可以重试");
        }
        if (task.connectionVersionId() == null || task.modelId() == null
                || task.sceneRouteId() == null || task.billingRuleId() == null) {
            throw new BusinessException(BusinessCode.AI_TASK_STATUS_CONFLICT,
                    "历史任务缺少可追溯的执行配置，不能重试");
        }
    }

    private AiTaskResponse resolveExistingRetry(AiTaskRecord existing, long sourceTaskId) {
        if (existing == null || existing.retryOfTaskId() == null
                || existing.retryOfTaskId() != sourceTaskId) {
            throw new BusinessException(BusinessCode.COMMON_IDEMPOTENCY_CONFLICT,
                    "相同幂等键已经用于其他任务重试");
        }
        return response(existing);
    }

    private AiTaskPointRefundResponse resolveExistingRefund(
            AiTaskPointRefundRecord refund,
            String fingerprint,
            String taskId) {
        if (refund == null || !secureEquals(refund.requestFingerprint(), fingerprint)) {
            throw new BusinessException(BusinessCode.COMMON_IDEMPOTENCY_CONFLICT,
                    "相同幂等键不能用于不同的积分返还请求");
        }
        if (refund.status() != AiTaskRefundStatus.COMPLETED
                || refund.pointTransactionPublicId() == null) {
            throw new BusinessException(BusinessCode.COMMON_IDEMPOTENCY_CONFLICT,
                    "相同积分返还请求正在处理中");
        }
        return new AiTaskPointRefundResponse(
                refund.publicId(), taskId, Long.toString(refund.points()), refund.reason(),
                refund.pointTransactionPublicId(), refund.createdAt());
    }

    private boolean secureEquals(String left, String right) {
        return MessageDigest.isEqual(
                left.getBytes(StandardCharsets.US_ASCII),
                right.getBytes(StandardCharsets.US_ASCII));
    }

    private long parsePositive(String points) {
        try {
            final long value = Long.parseLong(points);
            if (value > 0) {
                return value;
            }
        } catch (NumberFormatException ignored) {
            // 统一转换为业务校验错误。
        }
        throw new BusinessException(BusinessCode.AI_TASK_REFUND_INVALID,
                "返还积分必须是允许范围内的正整数");
    }

    private AiTaskRecord required(String taskId) {
        final AiTaskRecord task = taskMapper.findByPublicId(taskId);
        if (task == null) {
            throw new BusinessException(BusinessCode.AI_TASK_NOT_FOUND, "AI 任务不存在");
        }
        return task;
    }

    private AiTaskRecord requiredForUpdate(String taskId) {
        final AiTaskRecord task = taskMapper.findByPublicIdForUpdate(taskId);
        if (task == null) {
            throw new BusinessException(BusinessCode.AI_TASK_NOT_FOUND, "AI 任务不存在");
        }
        return task;
    }

    private AiTaskResponse response(AiTaskRecord task) {
        return new AiTaskResponse(
                task.publicId(), task.userPublicId(), task.devicePublicId(),
                task.assistantCode(), task.assistantType(), task.assistantPublicId(),
                task.taskType(), task.inputType(), task.status(),
                task.connectionConfigurationPublicId(), task.modelPublicId(), task.modelName(),
                task.sceneRoutePublicId(), task.billingRulePublicId(),
                task.retryOfTaskPublicId(), task.attemptNumber(),
                Long.toString(task.reservedPoints()), Long.toString(task.settledPoints()),
                Long.toString(task.refundedPoints()), task.providerTaskId(),
                task.resultDownloaded(), task.resultExpiresAt(), task.clientVersion(),
                task.requestId(), task.errorCode(), task.errorMessage(),
                Long.toString(task.version()), task.createdAt(), task.startedAt(),
                task.completedAt(), task.updatedAt());
    }

    private void record(
            AdminPrincipal principal,
            AdminOperationEventType event,
            String resourceId,
            String ipAddress) {
        operationLogService.recordSuccess(
                principal.administratorId(), event, AdminResourceType.AI_TASK,
                resourceId, ipAddress);
    }
}
