package com.dongclaw.backend.module.system.service;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.module.ai.model.task.AiTaskStatus;
import com.dongclaw.backend.module.auth.model.enums.AdminOperationEventType;
import com.dongclaw.backend.module.auth.model.enums.AdminResourceType;
import com.dongclaw.backend.module.auth.service.AdminOperationLogService;
import com.dongclaw.backend.module.payment.model.order.RechargeOrderStatus;
import com.dongclaw.backend.module.system.mapper.SystemMetadataMapper;
import com.dongclaw.backend.module.system.model.SystemMetadataModels;
import com.dongclaw.backend.module.user.model.enums.DeviceBindingStatus;
import com.dongclaw.backend.module.user.model.enums.UserStatus;
import com.dongclaw.backend.module.userauth.model.enums.WechatLoginStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class SystemMetadataService {

    private final SystemMetadataMapper metadataMapper;
    private final AdminOperationLogService operationLogService;
    private final PublicIdGenerator publicIdGenerator;

    public SystemMetadataService(
            SystemMetadataMapper metadataMapper,
            AdminOperationLogService operationLogService,
            PublicIdGenerator publicIdGenerator) {
        this.metadataMapper = metadataMapper;
        this.operationLogService = operationLogService;
        this.publicIdGenerator = publicIdGenerator;
    }

    public List<SystemMetadataModels.Setting> settings() {
        return metadataMapper.settings().stream().map(this::settingResponse).toList();
    }

    @Transactional
    public List<SystemMetadataModels.Setting> updateSettings(
            SystemMetadataModels.UpdateSettings request,
            AdminPrincipal principal,
            String ipAddress) {
        final Set<String> keys = new HashSet<>();
        for (SystemMetadataModels.SettingMutation mutation : request.settings()) {
            if (!keys.add(mutation.group() + "\n" + mutation.key())) {
                throw new BusinessException(
                        BusinessCode.COMMON_VALIDATION_FAILED,
                        "基础设置请求包含重复设置键");
            }
            upsert(mutation, principal, ipAddress);
        }
        return settings();
    }

    public List<SystemMetadataModels.Capability> capabilities() {
        final SystemMetadataModels.CapabilityCounts counts = metadataMapper.capabilityCounts();
        return List.of(
                capability("USER_AUTH", "用户登录", counts.userAuth()),
                capability("AI_SERVICE", "AI 服务", counts.aiService()),
                capability("PAYMENT", "支付服务", counts.payment()),
                capability("MESSAGE", "消息与验证码", counts.message()),
                capability("CHAT_CHANNEL", "手机连接", counts.chatChannel()),
                capability("CLIENT_RELEASE", "客户端发布", counts.clientRelease()),
                capability("SKILL_MARKETPLACE", "Skill 大厅", counts.skillMarketplace()),
                capability("OFFICIAL_ASSISTANT", "官方 dong虾", counts.officialAssistant()),
                capability("LEGAL_CONTENT", "协议与法务", counts.legalContent()));
    }

    public List<SystemMetadataModels.Dictionary> dictionaries() {
        return List.of(
                dictionary("USER_STATUS", "用户状态", UserStatus.values()),
                dictionary("DEVICE_BINDING_STATUS", "U 盘授权状态", DeviceBindingStatus.values()),
                dictionary("AI_TASK_STATUS", "AI 任务状态", AiTaskStatus.values()),
                dictionary("RECHARGE_ORDER_STATUS", "充值订单状态", RechargeOrderStatus.values()),
                dictionary("WECHAT_LOGIN_STATUS", "微信扫码状态", WechatLoginStatus.values()));
    }

    private void upsert(
            SystemMetadataModels.SettingMutation mutation,
            AdminPrincipal principal,
            String ipAddress) {
        final SystemMetadataModels.SettingRecord current = metadataMapper.settingForUpdate(
                mutation.group(), mutation.key());
        final String publicId;
        if (current == null) {
            if (!"0".equals(mutation.version())) {
                throw versionConflict();
            }
            publicId = publicIdGenerator.generate();
            if (metadataMapper.insertSetting(
                    publicId, mutation.group(), mutation.key(), mutation.value(),
                    mutation.description(), principal.administratorId()) != 1) {
                throw new IllegalStateException("系统基础设置写入异常");
            }
        } else {
            publicId = current.publicId();
            if (metadataMapper.updateSetting(
                    current.id(), parseVersion(mutation.version()), mutation.value(),
                    mutation.description(), principal.administratorId()) != 1) {
                throw versionConflict();
            }
        }
        operationLogService.recordSuccess(
                principal.administratorId(), AdminOperationEventType.SYSTEM_SETTINGS_UPDATED,
                AdminResourceType.SYSTEM_SETTING, publicId, ipAddress);
    }

    private SystemMetadataModels.Setting settingResponse(SystemMetadataModels.SettingRecord item) {
        return new SystemMetadataModels.Setting(
                item.settingGroup(), item.settingKey(), item.valueText(), item.description(),
                item.updatedAt(), Long.toString(item.version()));
    }

    private SystemMetadataModels.Capability capability(
            String key, String label, long activeCount) {
        return new SystemMetadataModels.Capability(
                key, label, activeCount > 0,
                activeCount > 0 ? null : "当前没有生效配置或已发布资源");
    }

    private SystemMetadataModels.Dictionary dictionary(
            String key, String label, Enum<?>[] values) {
        return new SystemMetadataModels.Dictionary(
                key, label, java.util.Arrays.stream(values)
                .map(value -> new SystemMetadataModels.DictionaryEntry(
                        value.name(), value.name()))
                .toList());
    }

    private long parseVersion(String value) {
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException exception) {
            throw versionConflict();
        }
    }

    private BusinessException versionConflict() {
        return new BusinessException(
                BusinessCode.COMMON_VERSION_CONFLICT,
                "系统基础设置已经变化，请刷新后重试");
    }
}
