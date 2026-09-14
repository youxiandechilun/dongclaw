package com.dongclaw.backend.module.assistant.service.custom;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.module.ai.mapper.AiSceneRouteMapper;
import com.dongclaw.backend.module.ai.mapper.PointBillingRuleMapper;
import com.dongclaw.backend.module.ai.model.billing.PointBillingRuleRecord;
import com.dongclaw.backend.module.ai.model.connection.AiConfigurationStatus;
import com.dongclaw.backend.module.ai.model.route.AiSceneCapability;
import com.dongclaw.backend.module.ai.model.route.AiSceneRouteRecord;
import com.dongclaw.backend.module.ai.service.route.AiSceneRouteService;
import com.dongclaw.backend.module.assistant.mapper.CustomAssistantCreationSettingsMapper;
import com.dongclaw.backend.module.assistant.model.custom.settings.CustomAssistantCreationSettingsRecord;
import com.dongclaw.backend.module.assistant.model.custom.settings.CustomAssistantCreationSettingsUpdate;
import com.dongclaw.backend.module.assistant.model.request.custom.CustomAssistantCreationSettingsUpdateRequest;
import com.dongclaw.backend.module.assistant.model.response.custom.CustomAssistantCreationSettingsResponse;
import com.dongclaw.backend.module.auth.model.enums.AdminOperationEventType;
import com.dongclaw.backend.module.auth.model.enums.AdminResourceType;
import com.dongclaw.backend.module.auth.service.AdminOperationLogService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CustomAssistantCreationSettingsService {

    private final CustomAssistantCreationSettingsMapper settingsMapper;
    private final AiSceneRouteMapper routeMapper;
    private final AiSceneRouteService routeService;
    private final PointBillingRuleMapper billingMapper;
    private final AdminOperationLogService operationLogService;

    public CustomAssistantCreationSettingsService(
            CustomAssistantCreationSettingsMapper settingsMapper,
            AiSceneRouteMapper routeMapper,
            AiSceneRouteService routeService,
            PointBillingRuleMapper billingMapper,
            AdminOperationLogService operationLogService) {
        this.settingsMapper = settingsMapper;
        this.routeMapper = routeMapper;
        this.routeService = routeService;
        this.billingMapper = billingMapper;
        this.operationLogService = operationLogService;
    }

    @Transactional(readOnly = true)
    public CustomAssistantCreationSettingsResponse settings() {
        return response(requiredSettings());
    }

    @Transactional(readOnly = true)
    public CustomAssistantCreationSettingsRecord requiredSettings() {
        final CustomAssistantCreationSettingsRecord settings = settingsMapper.find();
        if (settings == null) {
            throw new BusinessException(
                    BusinessCode.ASSISTANT_CREATION_SETTINGS_NOT_CONFIGURED,
                    "自定义 dong虾创建向导尚未配置");
        }
        return settings;
    }

    @Transactional
    public CustomAssistantCreationSettingsResponse update(
            CustomAssistantCreationSettingsUpdateRequest request,
            AdminPrincipal principal,
            String ipAddress) {
        final AiSceneRouteRecord route = routeMapper.findByPublicId(request.sceneRouteId());
        if (route == null || route.status() != AiConfigurationStatus.ACTIVE
                || route.requiredCapability() != AiSceneCapability.TEXT_GENERATION) {
            throw invalid("创建向导场景路由必须是已发布的文本生成路由");
        }
        final PointBillingRuleRecord billing = billingMapper.findByPublicId(
                request.billingRuleId());
        if (billing == null || billing.status() != AiConfigurationStatus.ACTIVE) {
            throw invalid("创建向导积分规则必须处于生效状态");
        }
        if (!route.sceneCode().equals(billing.sceneCode())) {
            throw invalid("创建向导场景路由与积分规则的场景代码不一致");
        }
        final long estimatedPoints = parseNonNegativeLong(request.estimatedPoints());
        if (estimatedPoints != billing.reservedPoints()) {
            throw invalid("预计积分必须与积分规则的预留积分一致");
        }
        final AiSceneRouteRecord runtimeRoute = routeMapper.findByPublicId(
                request.runtimeSceneRouteId());
        if (runtimeRoute == null || runtimeRoute.status() != AiConfigurationStatus.ACTIVE
                || runtimeRoute.requiredCapability() != AiSceneCapability.TEXT_GENERATION) {
            throw invalid("默认任务场景路由必须是已发布的文本生成路由");
        }
        routeService.requireAssistantCapabilityRoutes(runtimeRoute.sceneCode());
        final PointBillingRuleRecord runtimeBilling = billingMapper.findByPublicId(
                request.runtimeBillingRuleId());
        if (runtimeBilling == null
                || runtimeBilling.status() != AiConfigurationStatus.ACTIVE) {
            throw invalid("默认任务积分规则必须处于生效状态");
        }
        if (!runtimeRoute.sceneCode().equals(runtimeBilling.sceneCode())) {
            throw invalid("默认任务场景路由与积分规则的场景代码不一致");
        }
        final CustomAssistantCreationSettingsRecord current = settingsMapper.find();
        final long version = current == null
                ? initialVersion(request.version()) : requiredVersion(request.version());
        final CustomAssistantCreationSettingsUpdate update =
                new CustomAssistantCreationSettingsUpdate(
                        route.id(), billing.id(), runtimeRoute.id(), runtimeBilling.id(),
                        request.maximumTurns(),
                        request.maximumOutputUnits(), request.requestTimeoutSeconds(),
                        estimatedPoints, request.avatarFreeRegenerations(),
                        principal.administratorId(), version);
        final int changed = current == null
                ? settingsMapper.insert(update) : settingsMapper.update(update);
        if (changed != 1) {
            throw versionConflict();
        }
        operationLogService.recordSuccess(
                principal.administratorId(),
                AdminOperationEventType.CUSTOM_ASSISTANT_CREATION_SETTINGS_UPDATED,
                AdminResourceType.CUSTOM_ASSISTANT_CREATION_SETTINGS,
                "CUSTOM_ASSISTANT_CREATION_SETTINGS", ipAddress);
        return settings();
    }

    private CustomAssistantCreationSettingsResponse response(
            CustomAssistantCreationSettingsRecord settings) {
        return new CustomAssistantCreationSettingsResponse(
                settings.sceneRoutePublicId(), settings.sceneCode(),
                settings.billingRulePublicId(), settings.billingRuleKey(),
                settings.runtimeSceneRoutePublicId(), settings.runtimeSceneCode(),
                settings.runtimeBillingRulePublicId(), settings.runtimeBillingRuleKey(),
                settings.maximumTurns(), settings.maximumOutputUnits(),
                settings.requestTimeoutSeconds(),
                Long.toString(settings.estimatedPoints()),
                settings.avatarFreeRegenerations(), Long.toString(settings.version()),
                settings.updatedAt());
    }

    private long parseNonNegativeLong(String value) {
        try {
            final long parsed = Long.parseLong(value);
            if (parsed < 0) {
                throw invalid("预计积分不能为负数");
            }
            return parsed;
        } catch (NumberFormatException exception) {
            throw invalid("预计积分超出允许范围");
        }
    }

    private long initialVersion(String value) {
        if (value == null || "0".equals(value)) {
            return 0;
        }
        throw versionConflict();
    }

    private long requiredVersion(String value) {
        if (value == null) {
            throw versionConflict();
        }
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException exception) {
            throw versionConflict();
        }
    }

    private BusinessException invalid(String message) {
        return new BusinessException(BusinessCode.ASSISTANT_CREATION_SETTINGS_INVALID, message);
    }

    private BusinessException versionConflict() {
        return new BusinessException(BusinessCode.COMMON_VERSION_CONFLICT,
                "创建向导配置已经变化，请刷新后重试");
    }
}
