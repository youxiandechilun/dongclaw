package com.dongclaw.backend.module.user.service;

import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.module.auth.model.enums.AdminOperationEventType;
import com.dongclaw.backend.module.auth.model.enums.AdminResourceType;
import com.dongclaw.backend.module.auth.service.AdminOperationLogService;
import com.dongclaw.backend.module.user.mapper.AdminUserMapper;
import com.dongclaw.backend.module.user.model.enums.UserStatus;
import com.dongclaw.backend.module.user.model.record.AdminUserSummaryRecord;
import com.dongclaw.backend.module.user.model.request.AdminUserPageQuery;
import com.dongclaw.backend.module.user.model.request.UserStatusActionRequest;
import com.dongclaw.backend.module.user.model.response.AdminUserDetailResponse;
import com.dongclaw.backend.module.user.model.response.AdminUserListItemResponse;
import com.dongclaw.backend.module.user.model.response.UserStatusResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;

@Service
public class AdminUserService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    private final AdminUserMapper adminUserMapper;
    private final AdminOperationLogService adminOperationLogService;

    public AdminUserService(
            AdminUserMapper adminUserMapper,
            AdminOperationLogService adminOperationLogService) {
        this.adminUserMapper = adminUserMapper;
        this.adminOperationLogService = adminOperationLogService;
    }

    public PageResult<AdminUserListItemResponse> page(AdminUserPageQuery query) {
        final long total = adminUserMapper.countBy(query);
        if (total == 0) {
            return PageResult.empty(query.pageNo(), query.pageSize());
        }
        final List<AdminUserListItemResponse> items = adminUserMapper.pageBy(query)
                .stream()
                .map(this::toListItem)
                .toList();
        return PageResult.of(items, query.pageNo(), query.pageSize(), total);
    }

    public AdminUserDetailResponse detail(String userId) {
        return toDetail(requiredUser(userId));
    }

    @Transactional
    public UserStatusResponse freeze(
            String userId,
            UserStatusActionRequest request,
            AdminPrincipal principal,
            String ipAddress) {
        final AdminUserSummaryRecord user = requiredUser(userId);
        if (user.status() == UserStatus.FROZEN) {
            throw new BusinessException(BusinessCode.USER_ALREADY_FROZEN, "用户已经冻结");
        }
        if (user.status() != UserStatus.ACTIVE) {
            throw new BusinessException(BusinessCode.USER_STATUS_CONFLICT, "当前用户状态不允许冻结");
        }
        return changeStatus(
                user,
                UserStatus.ACTIVE,
                UserStatus.FROZEN,
                request.reason(),
                principal,
                ipAddress,
                AdminOperationEventType.USER_FROZEN);
    }

    @Transactional
    public UserStatusResponse unfreeze(
            String userId,
            UserStatusActionRequest request,
            AdminPrincipal principal,
            String ipAddress) {
        final AdminUserSummaryRecord user = requiredUser(userId);
        if (user.status() != UserStatus.FROZEN) {
            throw new BusinessException(BusinessCode.USER_STATUS_CONFLICT, "只有被冻结的用户可以恢复");
        }
        return changeStatus(
                user,
                UserStatus.FROZEN,
                UserStatus.ACTIVE,
                request.reason(),
                principal,
                ipAddress,
                AdminOperationEventType.USER_UNFROZEN);
    }

    private UserStatusResponse changeStatus(
            AdminUserSummaryRecord user,
            UserStatus expectedStatus,
            UserStatus targetStatus,
            String reason,
            AdminPrincipal principal,
            String ipAddress,
            AdminOperationEventType eventType) {
        final OffsetDateTime changedAt = OffsetDateTime.now(BUSINESS_ZONE);
        final int affected = adminUserMapper.updateStatus(
                user.id(),
                expectedStatus,
                targetStatus,
                reason.strip(),
                principal.administratorId(),
                changedAt);
        if (affected != 1) {
            throw new BusinessException(BusinessCode.COMMON_VERSION_CONFLICT, "用户状态已经发生变化，请刷新后重试");
        }
        adminOperationLogService.recordSuccess(
                principal.administratorId(),
                eventType,
                AdminResourceType.USER,
                user.publicId(),
                ipAddress);
        return new UserStatusResponse(
                user.publicId(),
                targetStatus,
                reason.strip(),
                changedAt,
                Long.toString(user.version() + 1));
    }

    private AdminUserSummaryRecord requiredUser(String userId) {
        final AdminUserSummaryRecord user = adminUserMapper.findSummaryByPublicId(userId);
        if (user == null) {
            throw new BusinessException(BusinessCode.USER_NOT_FOUND, "用户不存在");
        }
        return user;
    }

    private AdminUserListItemResponse toListItem(AdminUserSummaryRecord user) {
        return new AdminUserListItemResponse(
                user.publicId(),
                maskEmail(user.email()),
                maskPhone(user.phone()),
                user.status(),
                statusLabel(user.status()),
                Long.toString(user.availablePoints()),
                Long.toString(user.totalRechargeFen()),
                Long.toString(user.totalConsumedPoints()),
                Long.toString(user.taskCount()),
                user.createdAt(),
                user.lastActiveAt(),
                Long.toString(user.version()),
                allowedActions(user.status()));
    }

    private AdminUserDetailResponse toDetail(AdminUserSummaryRecord user) {
        return new AdminUserDetailResponse(
                user.publicId(),
                maskEmail(user.email()),
                maskPhone(user.phone()),
                user.status(),
                statusLabel(user.status()),
                user.statusReason(),
                Long.toString(user.availablePoints()),
                Long.toString(user.pointAccountVersion()),
                Long.toString(user.totalRechargeFen()),
                Long.toString(user.totalConsumedPoints()),
                Long.toString(user.taskCount()),
                user.createdAt(),
                user.lastActiveAt(),
                Long.toString(user.version()),
                allowedActions(user.status()));
    }

    private String maskEmail(String email) {
        if (email == null) {
            return null;
        }
        final int separator = email.indexOf('@');
        if (separator <= 0) {
            return "***";
        }
        return email.charAt(0) + "***" + email.substring(separator);
    }

    private String maskPhone(String phone) {
        if (phone == null) {
            return null;
        }
        return phone.length() <= 4 ? "****" : "****" + phone.substring(phone.length() - 4);
    }

    private String statusLabel(UserStatus status) {
        return switch (status) {
            case ACTIVE -> "正常";
            case FROZEN -> "已冻结";
            case CLOSED -> "已关闭";
        };
    }

    private List<String> allowedActions(UserStatus status) {
        return switch (status) {
            case ACTIVE -> List.of("VIEW", "FREEZE", "ADJUST_POINTS");
            case FROZEN -> List.of("VIEW", "UNFREEZE", "ADJUST_POINTS");
            case CLOSED -> List.of("VIEW");
        };
    }
}
