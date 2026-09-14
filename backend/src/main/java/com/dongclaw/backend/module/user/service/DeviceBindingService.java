package com.dongclaw.backend.module.user.service;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.module.auth.model.enums.AdminOperationEventType;
import com.dongclaw.backend.module.auth.model.enums.AdminResourceType;
import com.dongclaw.backend.module.auth.service.AdminOperationLogService;
import com.dongclaw.backend.module.user.mapper.AdminUserMapper;
import com.dongclaw.backend.module.user.mapper.DeviceBindingMapper;
import com.dongclaw.backend.module.user.model.enums.DeviceBindingStatus;
import com.dongclaw.backend.module.user.model.enums.DeviceRebindingApprovalStatus;
import com.dongclaw.backend.module.user.model.record.DeviceBindingRecord;
import com.dongclaw.backend.module.user.model.record.DeviceRebindingApprovalCreation;
import com.dongclaw.backend.module.user.model.request.DeviceBindingFreezeRequest;
import com.dongclaw.backend.module.user.model.request.DeviceRebindingApprovalRequest;
import com.dongclaw.backend.module.user.model.response.DeviceBindingResponse;
import com.dongclaw.backend.module.user.model.response.DeviceRebindingApprovalResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;

@Service
public class DeviceBindingService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    private final AdminUserMapper adminUserMapper;
    private final DeviceBindingMapper deviceBindingMapper;
    private final AdminOperationLogService adminOperationLogService;
    private final PublicIdGenerator publicIdGenerator;

    public DeviceBindingService(
            AdminUserMapper adminUserMapper,
            DeviceBindingMapper deviceBindingMapper,
            AdminOperationLogService adminOperationLogService,
            PublicIdGenerator publicIdGenerator) {
        this.adminUserMapper = adminUserMapper;
        this.deviceBindingMapper = deviceBindingMapper;
        this.adminOperationLogService = adminOperationLogService;
        this.publicIdGenerator = publicIdGenerator;
    }

    public List<DeviceBindingResponse> findByUser(String userId) {
        requireUser(userId);
        return deviceBindingMapper.findByUserPublicId(userId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    public boolean hasActiveBinding(String userId) {
        return deviceBindingMapper.countActiveByUserPublicId(userId) > 0;
    }

    @Transactional
    public DeviceBindingResponse freeze(
            String userId,
            String bindingId,
            DeviceBindingFreezeRequest request,
            AdminPrincipal principal,
            String ipAddress) {
        requireUser(userId);
        final DeviceBindingRecord binding = requiredBinding(userId, bindingId);
        if (binding.status() != DeviceBindingStatus.ACTIVE) {
            throw new BusinessException(
                    BusinessCode.DEVICE_BINDING_STATUS_CONFLICT,
                    "只有有效授权可以冻结");
        }
        final OffsetDateTime frozenAt = OffsetDateTime.now(BUSINESS_ZONE);
        final int affected = deviceBindingMapper.freeze(
                binding.id(),
                DeviceBindingStatus.ACTIVE,
                binding.version(),
                request.reason().strip(),
                principal.administratorId(),
                frozenAt);
        if (affected != 1) {
            throw new BusinessException(BusinessCode.COMMON_VERSION_CONFLICT, "授权绑定已经发生变化，请刷新后重试");
        }
        adminOperationLogService.recordSuccess(
                principal.administratorId(),
                AdminOperationEventType.DEVICE_BINDING_FROZEN,
                AdminResourceType.DEVICE_BINDING,
                binding.publicId(),
                ipAddress);
        return toResponse(new DeviceBindingRecord(
                binding.id(), binding.publicId(), binding.userId(), binding.userPublicId(),
                binding.devicePublicId(), binding.factoryCode(), binding.productBatch(),
                DeviceBindingStatus.FROZEN, binding.deviceStatus(), binding.boundAt(), binding.unboundAt(),
                frozenAt, request.reason().strip(), binding.version() + 1));
    }

    @Transactional
    public DeviceRebindingApprovalResponse approveRebinding(
            String userId,
            DeviceRebindingApprovalRequest request,
            AdminPrincipal principal,
            String ipAddress) {
        requireUser(userId);
        final DeviceBindingRecord binding = requiredBinding(userId, request.sourceBindingId());
        if (binding.status() != DeviceBindingStatus.FROZEN) {
            throw new BusinessException(
                    BusinessCode.DEVICE_BINDING_STATUS_CONFLICT,
                    "原授权冻结后才能批准重新绑定");
        }
        final OffsetDateTime now = OffsetDateTime.now(BUSINESS_ZONE);
        if (deviceBindingMapper.countUsableApprovals(binding.userId(), now) > 0) {
            throw new BusinessException(
                    BusinessCode.DEVICE_BINDING_STATUS_CONFLICT,
                    "该用户已经存在有效的重新绑定审批");
        }
        final String approvalId = publicIdGenerator.generate();
        final OffsetDateTime expiresAt = now.plusHours(request.validHours());
        final DeviceRebindingApprovalCreation creation = new DeviceRebindingApprovalCreation(
                approvalId,
                binding.userId(),
                binding.id(),
                principal.administratorId(),
                DeviceRebindingApprovalStatus.APPROVED,
                request.reason().strip(),
                expiresAt);
        if (deviceBindingMapper.insertRebindingApproval(creation) != 1) {
            throw new IllegalStateException("U 盘重新绑定审批写入异常");
        }
        adminOperationLogService.recordSuccess(
                principal.administratorId(),
                AdminOperationEventType.DEVICE_REBINDING_APPROVED,
                AdminResourceType.DEVICE_REBINDING_APPROVAL,
                approvalId,
                ipAddress);
        return new DeviceRebindingApprovalResponse(
                approvalId,
                userId,
                binding.publicId(),
                DeviceRebindingApprovalStatus.APPROVED,
                expiresAt,
                "0");
    }

    private void requireUser(String userId) {
        if (adminUserMapper.findSummaryByPublicId(userId) == null) {
            throw new BusinessException(BusinessCode.USER_NOT_FOUND, "用户不存在");
        }
    }

    private DeviceBindingRecord requiredBinding(String userId, String bindingId) {
        final DeviceBindingRecord binding = deviceBindingMapper.findByUserAndPublicId(userId, bindingId);
        if (binding == null) {
            throw new BusinessException(BusinessCode.DEVICE_BINDING_NOT_FOUND, "指定 U 盘授权绑定不存在");
        }
        return binding;
    }

    private DeviceBindingResponse toResponse(DeviceBindingRecord binding) {
        return new DeviceBindingResponse(
                binding.publicId(),
                binding.userPublicId(),
                binding.devicePublicId(),
                maskFactoryCode(binding.factoryCode()),
                binding.productBatch(),
                binding.status(),
                binding.deviceStatus(),
                binding.boundAt(),
                binding.unboundAt(),
                binding.frozenAt(),
                binding.frozenReason(),
                Long.toString(binding.version()));
    }

    private String maskFactoryCode(String factoryCode) {
        if (factoryCode.length() <= 6) {
            return "******";
        }
        return factoryCode.substring(0, 3) + "***" + factoryCode.substring(factoryCode.length() - 3);
    }
}
