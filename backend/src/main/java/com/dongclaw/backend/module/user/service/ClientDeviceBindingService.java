package com.dongclaw.backend.module.user.service;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.security.TokenGenerator;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.UserPrincipal;
import com.dongclaw.backend.module.user.mapper.DeviceBindingMapper;
import com.dongclaw.backend.module.user.model.enums.DeviceBindingStatus;
import com.dongclaw.backend.module.user.model.enums.DeviceStatus;
import com.dongclaw.backend.module.user.model.record.ClientDeviceRecords;
import com.dongclaw.backend.module.user.model.request.ClientDeviceRequests;
import com.dongclaw.backend.module.user.model.response.ClientDeviceResponses;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;

@Service
public class ClientDeviceBindingService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    private final DeviceBindingMapper bindingMapper;
    private final TokenGenerator tokenGenerator;
    private final PublicIdGenerator publicIdGenerator;

    public ClientDeviceBindingService(
            DeviceBindingMapper bindingMapper,
            TokenGenerator tokenGenerator,
            PublicIdGenerator publicIdGenerator) {
        this.bindingMapper = bindingMapper;
        this.tokenGenerator = tokenGenerator;
        this.publicIdGenerator = publicIdGenerator;
    }

    public ClientDeviceResponses.Binding current(UserPrincipal principal) {
        final ClientDeviceRecords.Binding binding = bindingMapper.findLatestByUser(
                principal.userId());
        if (binding == null) {
            throw new BusinessException(
                    BusinessCode.DEVICE_BINDING_NOT_FOUND,
                    "账号与 U 盘授权无绑定关系，请读取当前 U 盘的 license.key 状态");
        }
        return response(binding, status(binding));
    }

    public boolean isAuthorized(UserPrincipal principal, String deviceFingerprint) {
        return deviceFingerprint != null && !deviceFingerprint.isBlank()
                && bindingMapper.countAuthorizedDevice(
                principal.userPublicId(), tokenGenerator.hash(deviceFingerprint)) > 0;
    }

    @Transactional
    public ClientDeviceResponses.Binding bind(
            UserPrincipal principal,
            ClientDeviceRequests.Bind request,
            String idempotencyKey) {
        validateIdempotencyKey(idempotencyKey);
        final String keyHash = tokenGenerator.hash(
                "client-device-bind:" + principal.userId() + ":" + idempotencyKey);
        final String serialHash = tokenGenerator.hash(request.deviceFingerprint());
        final String fingerprint = tokenGenerator.hash(
                serialHash + ":" + request.freezeExistingBinding());
        final ClientDeviceRecords.Binding replay = bindingMapper.findByBindIdempotencyHash(
                principal.userId(), keyHash);
        if (replay != null) {
            requireSameFingerprint(replay.bindRequestFingerprint(), fingerprint);
            return response(replay, status(replay));
        }

        final ClientDeviceRecords.Device device = bindingMapper.findDeviceBySerialHash(serialHash);
        if (device == null) {
            throw new BusinessException(
                    BusinessCode.DEVICE_NOT_REGISTERED, "当前 U 盘未在系统中登记");
        }
        requireBindableDevice(device);

        final ClientDeviceRecords.Binding deviceBinding =
                bindingMapper.findActiveByDeviceForUpdate(device.id());
        final ClientDeviceRecords.Binding currentBinding =
                bindingMapper.findActiveByUserForUpdate(principal.userId());
        if (deviceBinding != null) {
            if (deviceBinding.userId() == principal.userId()) {
                return response(deviceBinding, ClientDeviceResponses.BindingStatus.ACTIVE);
            }
            throw new BusinessException(
                    BusinessCode.DEVICE_ALREADY_BOUND_TO_OTHER_USER,
                    "当前 U 盘已经绑定其他用户");
        }
        if (currentBinding != null) {
            if (!request.freezeExistingBinding()) {
                recordConflict(principal.userId(), device.id(), currentBinding.id());
                return response(currentBinding, ClientDeviceResponses.BindingStatus.CONFLICT);
            }
            throw new BusinessException(
                    BusinessCode.DEVICE_BINDING_STATUS_CONFLICT,
                    "原 U 盘授权需先由管理员冻结并批准重新绑定");
        }

        final OffsetDateTime now = OffsetDateTime.now(BUSINESS_ZONE);
        final ClientDeviceRecords.Binding latest = bindingMapper.findLatestByUser(
                principal.userId());
        final ClientDeviceRecords.RebindingApproval approval = requiredApproval(
                principal, latest, request.freezeExistingBinding(), now);
        if (device.status() == DeviceStatus.PENDING_ACTIVATION
                && bindingMapper.activatePendingDevice(device.id()) != 1) {
            throw statusConflict("U 盘激活状态已经发生变化，请重试");
        }

        final String bindingId = publicIdGenerator.generate();
        if (bindingMapper.insertClientBinding(new ClientDeviceRecords.BindingCreation(
                bindingId, principal.userId(), device.id(), keyHash, fingerprint, now)) != 1) {
            final ClientDeviceRecords.Binding concurrent =
                    bindingMapper.findByBindIdempotencyHash(principal.userId(), keyHash);
            if (concurrent == null) {
                throw statusConflict("U 盘授权绑定已被并发修改，请重新检查");
            }
            requireSameFingerprint(concurrent.bindRequestFingerprint(), fingerprint);
            return response(concurrent, status(concurrent));
        }
        if (approval != null && bindingMapper.consumeApproval(
                approval.id(), approval.version(), now) != 1) {
            throw statusConflict("重新绑定审批已经失效，请重新申请");
        }
        bindingMapper.resolveOpenConflicts(principal.userId(), now);
        return response(requiredClientBinding(principal.userId(), bindingId),
                ClientDeviceResponses.BindingStatus.ACTIVE);
    }

    @Transactional
    public void unbind(
            UserPrincipal principal,
            ClientDeviceRequests.Unbind request,
            String idempotencyKey) {
        validateIdempotencyKey(idempotencyKey);
        final String keyHash = tokenGenerator.hash(
                "client-device-unbind:" + principal.userId() + ":" + idempotencyKey);
        final String fingerprint = tokenGenerator.hash(
                request.bindingId() + ":" + request.reason());
        final ClientDeviceRecords.Binding replay = bindingMapper.findByUnbindIdempotencyHash(
                principal.userId(), keyHash);
        if (replay != null) {
            requireSameFingerprint(replay.unbindRequestFingerprint(), fingerprint);
            return;
        }
        final ClientDeviceRecords.Binding binding = bindingMapper.findClientBindingForUpdate(
                principal.userId(), request.bindingId());
        if (binding == null) {
            throw new BusinessException(
                    BusinessCode.DEVICE_BINDING_NOT_FOUND, "U 盘授权绑定不存在");
        }
        if (binding.status() != DeviceBindingStatus.ACTIVE) {
            throw statusConflict("只有有效的 U 盘授权可以解绑");
        }
        final OffsetDateTime now = OffsetDateTime.now(BUSINESS_ZONE);
        if (bindingMapper.unbind(new ClientDeviceRecords.UnbindCommand(
                binding.id(), binding.version(), now, keyHash, fingerprint)) != 1) {
            throw statusConflict("U 盘授权绑定已经发生变化，请重试");
        }
        bindingMapper.resolveOpenConflicts(principal.userId(), now);
    }

    public ClientDeviceResponses.Conflict conflict(UserPrincipal principal) {
        final ClientDeviceRecords.Conflict conflict = bindingMapper.findOpenConflict(
                principal.userId());
        if (conflict == null) {
            throw statusConflict("当前没有待处理的 U 盘绑定冲突");
        }
        return new ClientDeviceResponses.Conflict(
                descriptor(conflict.candidateFactoryCode(), false),
                descriptor(conflict.sourceFactoryCode(),
                        conflict.sourceLastVerifiedAt() != null),
                conflict.sourceLastVerifiedAt());
    }

    @Transactional
    public ClientDeviceResponses.AuthorizationCheck authorizationCheck(
            UserPrincipal principal,
            String deviceFingerprint) {
        final OffsetDateTime now = OffsetDateTime.now(BUSINESS_ZONE);
        final ClientDeviceRecords.Device device = bindingMapper.findDeviceBySerialHash(
                tokenGenerator.hash(deviceFingerprint.strip()));
        if (device == null) {
            return new ClientDeviceResponses.AuthorizationCheck(
                    false, ClientDeviceResponses.BindingStatus.UNBOUND, now);
        }
        final ClientDeviceRecords.Binding binding =
                bindingMapper.findActiveByDeviceForUpdate(device.id());
        if (binding != null && binding.userId() == principal.userId()
                && device.status() == DeviceStatus.ACTIVE) {
            if (bindingMapper.markVerified(binding.id(), now) != 1) {
                throw statusConflict("U 盘授权核验时绑定状态发生变化，请重试");
            }
            return new ClientDeviceResponses.AuthorizationCheck(
                    true, ClientDeviceResponses.BindingStatus.ACTIVE, now);
        }
        if (binding != null || bindingMapper.findActiveByUserForUpdate(
                principal.userId()) != null) {
            return new ClientDeviceResponses.AuthorizationCheck(
                    false, ClientDeviceResponses.BindingStatus.CONFLICT, now);
        }
        final ClientDeviceRecords.Binding latest = bindingMapper.findLatestByUser(
                principal.userId());
        final ClientDeviceResponses.BindingStatus status = latest != null
                && latest.status() == DeviceBindingStatus.FROZEN
                ? ClientDeviceResponses.BindingStatus.FROZEN
                : ClientDeviceResponses.BindingStatus.UNBOUND;
        return new ClientDeviceResponses.AuthorizationCheck(false, status, now);
    }

    public List<ClientDeviceResponses.LoginDevice> loginDevices(UserPrincipal principal) {
        return bindingMapper.findClientBindingsByUser(principal.userId()).stream()
                .map(binding -> new ClientDeviceResponses.LoginDevice(
                        binding.publicId(), mask(binding.factoryCode()),
                        binding.lastVerifiedAt() == null
                                ? binding.boundAt() : binding.lastVerifiedAt(),
                        binding.status() == DeviceBindingStatus.ACTIVE
                                && binding.deviceStatus() == DeviceStatus.ACTIVE))
                .toList();
    }

    private ClientDeviceRecords.RebindingApproval requiredApproval(
            UserPrincipal principal,
            ClientDeviceRecords.Binding latest,
            boolean approvalRequested,
            OffsetDateTime now) {
        if (latest == null || latest.status() != DeviceBindingStatus.FROZEN) {
            return null;
        }
        if (!approvalRequested) {
            throw statusConflict("当前用户需要有效的管理员重新绑定审批");
        }
        final ClientDeviceRecords.RebindingApproval approval =
                bindingMapper.findUsableApprovalForUpdate(
                        principal.userId(), latest.id(), now);
        if (approval == null) {
            throw statusConflict("当前用户没有可用的管理员重新绑定审批");
        }
        return approval;
    }

    private void recordConflict(long userId, long candidateDeviceId, long sourceBindingId) {
        bindingMapper.resolveOpenConflicts(userId, OffsetDateTime.now(BUSINESS_ZONE));
        if (bindingMapper.insertConflict(new ClientDeviceRecords.ConflictCreation(
                publicIdGenerator.generate(), userId,
                candidateDeviceId, sourceBindingId)) != 1) {
            throw new IllegalStateException("U 盘绑定冲突记录写入异常");
        }
    }

    private ClientDeviceRecords.Binding requiredClientBinding(long userId, String bindingId) {
        final ClientDeviceRecords.Binding binding = bindingMapper.findClientBindingForUpdate(
                userId, bindingId);
        if (binding == null) {
            throw new IllegalStateException("U 盘授权绑定写入后不可见");
        }
        return binding;
    }

    private ClientDeviceResponses.Binding response(
            ClientDeviceRecords.Binding binding,
            ClientDeviceResponses.BindingStatus status) {
        return new ClientDeviceResponses.Binding(
                binding.publicId(), status,
                descriptor(binding.factoryCode(), binding.lastVerifiedAt() != null),
                binding.boundAt(), binding.lastVerifiedAt());
    }

    private ClientDeviceResponses.Descriptor descriptor(String factoryCode, boolean verified) {
        return new ClientDeviceResponses.Descriptor(mask(factoryCode), null, null, verified);
    }

    private ClientDeviceResponses.BindingStatus status(ClientDeviceRecords.Binding binding) {
        return switch (binding.status()) {
            case ACTIVE -> binding.deviceStatus() == DeviceStatus.ACTIVE
                    ? ClientDeviceResponses.BindingStatus.ACTIVE
                    : ClientDeviceResponses.BindingStatus.FROZEN;
            case FROZEN -> ClientDeviceResponses.BindingStatus.FROZEN;
            case UNBOUND -> ClientDeviceResponses.BindingStatus.UNBOUND;
        };
    }

    private void requireBindableDevice(ClientDeviceRecords.Device device) {
        if (device.status() != DeviceStatus.ACTIVE
                && device.status() != DeviceStatus.PENDING_ACTIVATION) {
            throw statusConflict("当前 U 盘状态不允许建立授权绑定");
        }
    }

    private void requireSameFingerprint(String actual, String expected) {
        if (!expected.equals(actual)) {
            throw new BusinessException(
                    BusinessCode.COMMON_IDEMPOTENCY_CONFLICT,
                    "相同 Idempotency-Key 已用于不同的 U 盘请求");
        }
    }

    private void validateIdempotencyKey(String idempotencyKey) {
        if (idempotencyKey == null || idempotencyKey.isBlank()
                || idempotencyKey.length() > 128) {
            throw new BusinessException(
                    BusinessCode.COMMON_VALIDATION_FAILED,
                    "Idempotency-Key 长度必须在 1 到 128 之间");
        }
    }

    private String mask(String factoryCode) {
        if (factoryCode.length() <= 6) {
            return "******";
        }
        return factoryCode.substring(0, 3) + "***"
                + factoryCode.substring(factoryCode.length() - 3);
    }

    private BusinessException statusConflict(String message) {
        return new BusinessException(BusinessCode.DEVICE_BINDING_STATUS_CONFLICT, message);
    }
}
