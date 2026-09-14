package com.dongclaw.backend.module.point.service;

import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.common.web.RequestContext;
import com.dongclaw.backend.module.auth.model.enums.AdminOperationEventType;
import com.dongclaw.backend.module.auth.model.enums.AdminResourceType;
import com.dongclaw.backend.module.auth.service.AdminOperationLogService;
import com.dongclaw.backend.module.point.mapper.PointAccountMapper;
import com.dongclaw.backend.module.point.mapper.PointTransactionMapper;
import com.dongclaw.backend.module.point.model.enums.PointAdjustmentRequestStatus;
import com.dongclaw.backend.module.point.model.enums.PointTransactionSource;
import com.dongclaw.backend.module.point.model.enums.PointTransactionType;
import com.dongclaw.backend.module.point.model.record.PointAccountRecord;
import com.dongclaw.backend.module.point.model.record.PointAdjustmentRequestCreation;
import com.dongclaw.backend.module.point.model.record.PointAdjustmentRequestRecord;
import com.dongclaw.backend.module.point.model.record.PointTransactionCreation;
import com.dongclaw.backend.module.point.model.record.PointTransactionRecord;
import com.dongclaw.backend.module.point.model.request.PointTransactionPageQuery;
import com.dongclaw.backend.module.point.model.request.UserPointAdjustmentRequest;
import com.dongclaw.backend.module.point.model.response.PointAdjustmentResponse;
import com.dongclaw.backend.module.point.model.response.PointTransactionListItemResponse;
import com.dongclaw.backend.module.user.model.enums.UserStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;

@Service
public class AdminPointService {

    private final PointAccountMapper pointAccountMapper;
    private final PointTransactionMapper pointTransactionMapper;
    private final AdminOperationLogService adminOperationLogService;
    private final PublicIdGenerator publicIdGenerator;

    public AdminPointService(
            PointAccountMapper pointAccountMapper,
            PointTransactionMapper pointTransactionMapper,
            AdminOperationLogService adminOperationLogService,
            PublicIdGenerator publicIdGenerator) {
        this.pointAccountMapper = pointAccountMapper;
        this.pointTransactionMapper = pointTransactionMapper;
        this.adminOperationLogService = adminOperationLogService;
        this.publicIdGenerator = publicIdGenerator;
    }

    public PageResult<PointTransactionListItemResponse> page(PointTransactionPageQuery query) {
        final long total = pointTransactionMapper.countBy(query);
        if (total == 0) {
            return PageResult.empty(query.pageNo(), query.pageSize());
        }
        final List<PointTransactionListItemResponse> items = pointTransactionMapper.pageBy(query)
                .stream()
                .map(this::toResponse)
                .toList();
        return PageResult.of(items, query.pageNo(), query.pageSize(), total);
    }

    public PageResult<PointTransactionListItemResponse> pageByUser(
            String userId,
            PointTransactionPageQuery query) {
        requiredAccount(userId);
        return page(new PointTransactionPageQuery(
                query.pageNo(),
                query.pageSize(),
                userId,
                query.type(),
                query.source(),
                query.sortBy(),
                query.sortDirection()));
    }

    @Transactional
    public PointAdjustmentResponse adjust(
            String userId,
            UserPointAdjustmentRequest request,
            String idempotencyKey,
            AdminPrincipal principal,
            String ipAddress) {
        final long pointsDelta = parseLong(request.pointsDelta(), "积分变动值格式错误");
        final long expectedVersion = parseLong(request.accountVersion(), "账户版本格式错误");
        if (pointsDelta == 0) {
            throw new BusinessException(BusinessCode.COMMON_VALIDATION_FAILED, "积分变动值不能为零");
        }
        final String reason = request.reason().strip();
        final String businessReference = request.businessReference().strip();
        final String fingerprint = fingerprint(
                userId,
                pointsDelta,
                reason,
                businessReference,
                expectedVersion);
        final PointAdjustmentRequestRecord existingRequest =
                pointTransactionMapper.findAdjustmentRequest(idempotencyKey);
        if (existingRequest != null) {
            return resolveExisting(existingRequest, fingerprint);
        }

        final PointAccountRecord account = requiredAccount(userId);
        if (account.userStatus() == UserStatus.CLOSED) {
            throw new BusinessException(BusinessCode.USER_STATUS_CONFLICT, "已关闭用户不能调整积分");
        }
        final PointAdjustmentRequestCreation idempotencyRequest = new PointAdjustmentRequestCreation(
                publicIdGenerator.generate(),
                idempotencyKey,
                account.userId(),
                fingerprint);
        if (pointTransactionMapper.insertAdjustmentRequest(idempotencyRequest) != 1) {
            return resolveExisting(
                    pointTransactionMapper.findAdjustmentRequest(idempotencyKey),
                    fingerprint);
        }
        if (account.version() != expectedVersion) {
            throw new BusinessException(
                    BusinessCode.COMMON_VERSION_CONFLICT,
                    "积分账户已经被其他操作修改，请刷新后重试");
        }
        final long balanceAfter = addPoints(account.availablePoints(), pointsDelta);
        if (balanceAfter < 0) {
            throw new BusinessException(BusinessCode.POINTS_INSUFFICIENT, "可用积分不足");
        }
        if (pointTransactionMapper.findByBusinessReference(businessReference) != null) {
            throw new BusinessException(BusinessCode.POINTS_ADJUSTMENT_DUPLICATE, "业务参考号已经用于其他积分流水");
        }
        if (pointAccountMapper.updateAvailablePoints(account.id(), expectedVersion, pointsDelta) != 1) {
            throw new BusinessException(
                    BusinessCode.COMMON_VERSION_CONFLICT,
                    "积分账户已经被其他操作修改，请刷新后重试");
        }

        final String transactionPublicId = publicIdGenerator.generate();
        final PointTransactionCreation creation = new PointTransactionCreation(
                transactionPublicId,
                account.id(),
                PointTransactionType.ADMIN_ADJUSTMENT,
                pointsDelta,
                balanceAfter,
                businessReference,
                reason,
                PointTransactionSource.ADMIN,
                principal.administratorId(),
                idempotencyKey,
                fingerprint,
                RequestContext.requestId());
        if (pointTransactionMapper.insert(creation) != 1) {
            throw new IllegalStateException("人工积分流水写入异常");
        }
        final PointTransactionRecord transaction = pointTransactionMapper.findByBusinessReference(businessReference);
        final PointAdjustmentRequestRecord claimedRequest =
                pointTransactionMapper.findAdjustmentRequest(idempotencyKey);
        if (transaction == null || claimedRequest == null
                || pointTransactionMapper.completeAdjustmentRequest(
                        claimedRequest.id(),
                        transaction.id(),
                        account.availablePoints(),
                        expectedVersion + 1) != 1) {
            throw new IllegalStateException("人工积分调整幂等结果写入异常");
        }
        adminOperationLogService.recordSuccess(
                principal.administratorId(),
                AdminOperationEventType.POINTS_ADJUSTED,
                AdminResourceType.POINT_TRANSACTION,
                transactionPublicId,
                ipAddress);
        return new PointAdjustmentResponse(
                toResponse(transaction),
                Long.toString(account.availablePoints()),
                Long.toString(balanceAfter),
                Long.toString(expectedVersion + 1));
    }

    private PointAdjustmentResponse resolveExisting(
            PointAdjustmentRequestRecord existing,
            String fingerprint) {
        if (existing == null) {
            throw new BusinessException(
                    BusinessCode.COMMON_IDEMPOTENCY_CONFLICT,
                    "积分调整幂等请求状态暂不可用，请稍后重试");
        }
        if (!MessageDigest.isEqual(
                existing.requestFingerprint().getBytes(StandardCharsets.UTF_8),
                fingerprint.getBytes(StandardCharsets.UTF_8))) {
            throw new BusinessException(
                    BusinessCode.COMMON_IDEMPOTENCY_CONFLICT,
                    "同一幂等键不能用于不同的积分调整请求");
        }
        if (existing.status() != PointAdjustmentRequestStatus.COMPLETED
                || existing.transactionId() == null
                || existing.balanceBefore() == null
                || existing.accountVersionAfter() == null) {
            throw new BusinessException(
                    BusinessCode.COMMON_IDEMPOTENCY_CONFLICT,
                    "相同积分调整请求正在处理中");
        }
        final PointTransactionRecord transaction = pointTransactionMapper.findById(existing.transactionId());
        if (transaction == null) {
            throw new IllegalStateException("人工积分调整结果关联的流水不存在");
        }
        return new PointAdjustmentResponse(
                toResponse(transaction),
                Long.toString(existing.balanceBefore()),
                Long.toString(transaction.balanceAfter()),
                Long.toString(existing.accountVersionAfter()));
    }

    private PointAccountRecord requiredAccount(String userId) {
        final PointAccountRecord account = pointAccountMapper.findByUserPublicId(userId);
        if (account == null) {
            throw new BusinessException(BusinessCode.USER_NOT_FOUND, "用户或积分账户不存在");
        }
        return account;
    }

    private PointTransactionListItemResponse toResponse(PointTransactionRecord transaction) {
        return new PointTransactionListItemResponse(
                transaction.publicId(),
                transaction.userPublicId(),
                transaction.transactionType(),
                Long.toString(transaction.pointsDelta()),
                Long.toString(transaction.balanceAfter()),
                transaction.businessReference(),
                transaction.createdAt(),
                transaction.description(),
                transaction.source(),
                transaction.administratorPublicId());
    }

    private long parseLong(String value, String message) {
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException exception) {
            throw new BusinessException(BusinessCode.COMMON_VALIDATION_FAILED, message);
        }
    }

    private long addPoints(long current, long delta) {
        try {
            return Math.addExact(current, delta);
        } catch (ArithmeticException exception) {
            throw new BusinessException(BusinessCode.COMMON_VALIDATION_FAILED, "积分调整结果超出允许范围");
        }
    }

    private String fingerprint(
            String userId,
            long pointsDelta,
            String reason,
            String businessReference,
            long accountVersion) {
        final String canonical = String.join(
                "\n",
                userId,
                Long.toString(pointsDelta),
                reason,
                businessReference,
                Long.toString(accountVersion));
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(canonical.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("当前运行环境不支持 SHA-256", exception);
        }
    }
}
