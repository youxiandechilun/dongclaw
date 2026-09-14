package com.dongclaw.backend.module.payment.service;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.module.auth.model.enums.AdminOperationEventType;
import com.dongclaw.backend.module.auth.model.enums.AdminResourceType;
import com.dongclaw.backend.module.auth.service.AdminOperationLogService;
import com.dongclaw.backend.module.payment.mapper.RechargePackageMapper;
import com.dongclaw.backend.module.payment.model.recharge.RechargePackageCreation;
import com.dongclaw.backend.module.payment.model.recharge.RechargePackageRecord;
import com.dongclaw.backend.module.payment.model.recharge.RechargePackageStatus;
import com.dongclaw.backend.module.payment.model.recharge.RechargePackageUpdate;
import com.dongclaw.backend.module.payment.model.request.RechargePackageCreateRequest;
import com.dongclaw.backend.module.payment.model.request.RechargePackageUpdateRequest;
import com.dongclaw.backend.module.payment.model.response.RechargePackageResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;

@Service
public class RechargePackageService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    private final RechargePackageMapper packageMapper;
    private final AdminOperationLogService operationLogService;
    private final PublicIdGenerator publicIdGenerator;

    public RechargePackageService(
            RechargePackageMapper packageMapper,
            AdminOperationLogService operationLogService,
            PublicIdGenerator publicIdGenerator) {
        this.packageMapper = packageMapper;
        this.operationLogService = operationLogService;
        this.publicIdGenerator = publicIdGenerator;
    }

    public PageResult<RechargePackageResponse> page(PageQuery query) {
        final long total = packageMapper.count();
        if (total == 0) {
            return PageResult.empty(query.pageNo(), query.pageSize());
        }
        return PageResult.of(
                packageMapper.page(query).stream().map(this::response).toList(),
                query.pageNo(), query.pageSize(), total);
    }

    public RechargePackageResponse detail(String packageId) {
        return response(required(packageId));
    }

    public List<RechargePackageRecord> activeRecords() {
        return packageMapper.findCurrentlyActive(OffsetDateTime.now(BUSINESS_ZONE));
    }

    @Transactional
    public RechargePackageResponse create(
            RechargePackageCreateRequest request,
            AdminPrincipal principal,
            String ipAddress) {
        validate(request.basePoints(), request.bonusPoints(), request.effectiveAt(), request.expiresAt());
        final String publicId = publicIdGenerator.generate();
        final RechargePackageCreation creation = new RechargePackageCreation(
                publicId,
                request.packageKey(),
                packageMapper.maxVersionForUpdate(request.packageKey()) + 1,
                RechargePackageStatus.DRAFT,
                request.title().strip(),
                request.priceFen(),
                request.basePoints(),
                request.bonusPoints(),
                request.recommended(),
                request.purchaseLimitPerUser(),
                request.effectiveAt(),
                request.expiresAt(),
                principal.administratorId());
        if (packageMapper.insert(creation) != 1) {
            throw new IllegalStateException("充值套餐写入异常");
        }
        record(principal, AdminOperationEventType.RECHARGE_PACKAGE_CREATED, publicId, ipAddress);
        return detail(publicId);
    }

    @Transactional
    public RechargePackageResponse update(
            String packageId,
            RechargePackageUpdateRequest request,
            AdminPrincipal principal,
            String ipAddress) {
        final RechargePackageRecord current = required(packageId);
        if (current.status() != RechargePackageStatus.DRAFT) {
            throw invalid("只有草稿状态的充值套餐可以修改");
        }
        validate(request.basePoints(), request.bonusPoints(), request.effectiveAt(), request.expiresAt());
        final RechargePackageUpdate update = new RechargePackageUpdate(
                current.id(), request.title().strip(), request.priceFen(), request.basePoints(),
                request.bonusPoints(), request.recommended(), request.purchaseLimitPerUser(),
                request.effectiveAt(), request.expiresAt(), parseVersion(request.version()));
        if (packageMapper.updateDraft(update) != 1) {
            throw versionConflict();
        }
        record(principal, AdminOperationEventType.RECHARGE_PACKAGE_UPDATED, packageId, ipAddress);
        return detail(packageId);
    }

    @Transactional
    public RechargePackageResponse publish(
            String packageId,
            AdminPrincipal principal,
            String ipAddress) {
        final RechargePackageRecord current = required(packageId);
        if (current.status() != RechargePackageStatus.DRAFT) {
            throw invalid("只有草稿状态的充值套餐可以发布");
        }
        validate(current.basePoints(), current.bonusPoints(), current.effectiveAt(), current.expiresAt());
        packageMapper.disableOtherVersions(current.packageKey(), current.id());
        if (current.recommended()) {
            packageMapper.clearOtherRecommendations(current.id());
        }
        if (packageMapper.publish(
                current.id(), current.version(), OffsetDateTime.now(BUSINESS_ZONE)) != 1) {
            throw versionConflict();
        }
        record(principal, AdminOperationEventType.RECHARGE_PACKAGE_PUBLISHED, packageId, ipAddress);
        return detail(packageId);
    }

    @Transactional
    public void remove(
            String packageId,
            AdminPrincipal principal,
            String ipAddress) {
        final RechargePackageRecord current = required(packageId);
        final int changed = packageMapper.countOrders(current.id()) == 0
                ? packageMapper.deleteUnreferenced(current.id(), current.version())
                : packageMapper.markRemoved(current.id(), current.version());
        if (changed != 1) {
            throw versionConflict();
        }
        record(principal, AdminOperationEventType.RECHARGE_PACKAGE_DELETED, packageId, ipAddress);
    }

    @Transactional
    public RechargePackageResponse disable(
            String packageId,
            AdminPrincipal principal,
            String ipAddress) {
        final RechargePackageRecord current = required(packageId);
        if (current.status() != RechargePackageStatus.ACTIVE) {
            throw invalid("只有已发布的充值套餐可以下架");
        }
        if (packageMapper.disable(current.id(), current.version()) != 1) {
            throw versionConflict();
        }
        record(principal, AdminOperationEventType.RECHARGE_PACKAGE_DISABLED, packageId, ipAddress);
        return detail(packageId);
    }

    RechargePackageRecord activeRequired(String packageId) {
        final RechargePackageRecord selected = required(packageId);
        final OffsetDateTime now = OffsetDateTime.now(BUSINESS_ZONE);
        if (selected.status() != RechargePackageStatus.ACTIVE
                || selected.effectiveAt() != null && selected.effectiveAt().isAfter(now)
                || selected.expiresAt() != null && !selected.expiresAt().isAfter(now)) {
            throw invalid("充值套餐当前不可购买");
        }
        return selected;
    }

    private RechargePackageRecord required(String packageId) {
        final RechargePackageRecord rechargePackage = packageMapper.findByPublicId(packageId);
        if (rechargePackage == null) {
            throw new BusinessException(BusinessCode.RECHARGE_PACKAGE_NOT_FOUND, "充值套餐不存在");
        }
        return rechargePackage;
    }

    private void validate(
            long basePoints,
            long bonusPoints,
            OffsetDateTime effectiveAt,
            OffsetDateTime expiresAt) {
        if (basePoints == 0 && bonusPoints == 0) {
            throw invalid("充值套餐积分总额必须大于零");
        }
        try {
            Math.addExact(basePoints, bonusPoints);
        } catch (ArithmeticException exception) {
            throw invalid("充值套餐积分总额超出允许范围");
        }
        if (effectiveAt != null && expiresAt != null && !expiresAt.isAfter(effectiveAt)) {
            throw invalid("充值套餐失效时间必须晚于生效时间");
        }
    }

    private RechargePackageResponse response(RechargePackageRecord item) {
        return new RechargePackageResponse(
                item.publicId(), item.packageKey(), Long.toString(item.packageVersion()),
                item.status(), item.title(), Long.toString(item.priceFen()),
                Long.toString(item.basePoints()), Long.toString(item.bonusPoints()),
                Long.toString(item.totalPoints()), item.recommended(), item.purchaseLimitPerUser(),
                item.effectiveAt(), item.expiresAt(), item.publishedAt(),
                Long.toString(item.version()), item.createdAt(), item.updatedAt());
    }

    private void record(AdminPrincipal principal, AdminOperationEventType event, String id, String ipAddress) {
        operationLogService.recordSuccess(
                principal.administratorId(), event, AdminResourceType.RECHARGE_PACKAGE, id, ipAddress);
    }

    private long parseVersion(String version) {
        try {
            return Long.parseLong(version);
        } catch (NumberFormatException exception) {
            throw invalid("版本号超出允许范围");
        }
    }

    private BusinessException invalid(String message) {
        return new BusinessException(BusinessCode.RECHARGE_PACKAGE_INVALID, message);
    }

    private BusinessException versionConflict() {
        return new BusinessException(BusinessCode.COMMON_VERSION_CONFLICT, "充值套餐已经变化，请刷新后重试");
    }
}
