package com.dongclaw.backend.module.ai.service.route;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.module.ai.mapper.AiSceneRouteMapper;
import com.dongclaw.backend.module.ai.model.connection.AiConfigurationStatus;
import com.dongclaw.backend.module.ai.model.model.AiModelRecord;
import com.dongclaw.backend.module.ai.model.request.route.AiSceneRouteCreateRequest;
import com.dongclaw.backend.module.ai.model.request.route.AiSceneRouteUpdateRequest;
import com.dongclaw.backend.module.ai.model.response.route.AiSceneRouteResponse;
import com.dongclaw.backend.module.ai.model.route.AiSceneCapability;
import com.dongclaw.backend.module.ai.model.route.AssistantCapabilityRouteCatalog;
import com.dongclaw.backend.module.ai.model.route.AiSceneRouteCreation;
import com.dongclaw.backend.module.ai.model.route.AiSceneRouteRecord;
import com.dongclaw.backend.module.ai.model.route.AiSceneRouteUpdate;
import com.dongclaw.backend.module.ai.service.model.AiModelService;
import com.dongclaw.backend.module.auth.model.enums.AdminOperationEventType;
import com.dongclaw.backend.module.auth.model.enums.AdminResourceType;
import com.dongclaw.backend.module.auth.service.AdminOperationLogService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneId;

@Service
public class AiSceneRouteService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    private final AiSceneRouteMapper routeMapper;
    private final AiModelService modelService;
    private final AdminOperationLogService operationLogService;
    private final PublicIdGenerator publicIdGenerator;

    public AiSceneRouteService(
            AiSceneRouteMapper routeMapper,
            AiModelService modelService,
            AdminOperationLogService operationLogService,
            PublicIdGenerator publicIdGenerator) {
        this.routeMapper = routeMapper;
        this.modelService = modelService;
        this.operationLogService = operationLogService;
        this.publicIdGenerator = publicIdGenerator;
    }

    public PageResult<AiSceneRouteResponse> page(PageQuery query) {
        final long total = routeMapper.count();
        if (total == 0) {
            return PageResult.empty(query.pageNo(), query.pageSize());
        }
        return PageResult.of(routeMapper.page(query).stream().map(this::response).toList(),
                query.pageNo(), query.pageSize(), total);
    }

    public AiSceneRouteResponse detail(String routeId) {
        return response(required(routeId));
    }

    @Transactional
    public AiSceneRouteResponse create(
            AiSceneRouteCreateRequest request,
            AdminPrincipal principal,
            String ipAddress) {
        final AiModelRecord primary = activeModel(
                request.primaryModelId(), request.requiredCapability());
        final AiModelRecord fallback = optionalActiveModel(
                request.fallbackModelId(), request.requiredCapability());
        requireDistinctModels(primary, fallback);
        final String publicId = publicIdGenerator.generate();
        final AiSceneRouteCreation creation = new AiSceneRouteCreation(
                publicId,
                request.sceneCode(),
                routeMapper.maxVersionForUpdate(request.sceneCode()) + 1,
                AiConfigurationStatus.DRAFT,
                request.requiredCapability(),
                primary.id(),
                fallback == null ? null : fallback.id(),
                request.maximumRetries(),
                request.taskTimeoutSeconds(),
                principal.administratorId());
        if (routeMapper.insert(creation) != 1) {
            throw new IllegalStateException("AI 场景路由写入异常");
        }
        record(principal, AdminOperationEventType.AI_SCENE_ROUTE_CREATED, publicId, ipAddress);
        return detail(publicId);
    }

    @Transactional
    public AiSceneRouteResponse update(
            String routeId,
            AiSceneRouteUpdateRequest request,
            AdminPrincipal principal,
            String ipAddress) {
        final AiSceneRouteRecord current = required(routeId);
        if (current.status() != AiConfigurationStatus.DRAFT) {
            throw statusConflict("只有草稿状态的场景路由可以修改");
        }
        final AiModelRecord primary = activeModel(
                request.primaryModelId(), request.requiredCapability());
        final AiModelRecord fallback = optionalActiveModel(
                request.fallbackModelId(), request.requiredCapability());
        requireDistinctModels(primary, fallback);
        final AiSceneRouteUpdate update = new AiSceneRouteUpdate(
                current.id(), request.requiredCapability(), primary.id(),
                fallback == null ? null : fallback.id(), request.maximumRetries(),
                request.taskTimeoutSeconds(), parseVersion(request.version()));
        if (routeMapper.updateDraft(update) != 1) {
            throw versionConflict();
        }
        record(principal, AdminOperationEventType.AI_SCENE_ROUTE_UPDATED, routeId, ipAddress);
        return detail(routeId);
    }

    @Transactional
    public AiSceneRouteResponse publish(
            String routeId,
            AdminPrincipal principal,
            String ipAddress) {
        final AiSceneRouteRecord current = required(routeId);
        if (current.status() != AiConfigurationStatus.DRAFT) {
            throw statusConflict("只有草稿状态的场景路由可以发布");
        }
        final AiModelRecord primary = activeModel(
                current.primaryModelPublicId(), current.requiredCapability());
        final AiModelRecord fallback = optionalActiveModel(
                current.fallbackModelPublicId(), current.requiredCapability());
        requireDistinctModels(primary, fallback);
        routeMapper.disableOtherActive(current.sceneCode(), current.id());
        if (routeMapper.publish(current.id(), current.version(),
                OffsetDateTime.now(BUSINESS_ZONE)) != 1) {
            throw versionConflict();
        }
        record(principal, AdminOperationEventType.AI_SCENE_ROUTE_PUBLISHED, routeId, ipAddress);
        return detail(routeId);
    }

    public AiSceneRouteRecord requiredActiveBySceneCode(String sceneCode) {
        final AiSceneRouteRecord route = routeMapper.findActiveBySceneCode(sceneCode);
        if (route == null) {
            throw new BusinessException(BusinessCode.AI_SCENE_ROUTE_NOT_FOUND,
                    "场景没有生效路由");
        }
        return route;
    }

    public void requireAssistantCapabilityRoutes(String baseSceneCode) {
        for (AssistantCapabilityRouteCatalog.RequiredRoute required
                : AssistantCapabilityRouteCatalog.requiredRoutes(baseSceneCode)) {
            final AiSceneRouteRecord route = requiredActiveBySceneCode(required.sceneCode());
            if (route.requiredCapability() != required.capability()) {
                throw invalid("dong虾场景路由能力不匹配：" + required.sceneCode());
            }
        }
    }

    private AiModelRecord activeModel(String modelId, AiSceneCapability capability) {
        final AiModelRecord model = modelService.requiredByPublicId(modelId);
        if (model.status() != AiConfigurationStatus.ACTIVE) {
            throw invalid("场景路由只能绑定生效模型");
        }
        if (!capability.isSupportedBy(model)) {
            throw invalid("模型不支持场景要求的能力");
        }
        return model;
    }

    private AiModelRecord optionalActiveModel(String modelId, AiSceneCapability capability) {
        return modelId == null || modelId.isBlank() ? null : activeModel(modelId, capability);
    }

    private void requireDistinctModels(AiModelRecord primary, AiModelRecord fallback) {
        if (fallback != null && primary.id() == fallback.id()) {
            throw invalid("主模型和备用模型不能相同");
        }
    }

    private AiSceneRouteRecord required(String routeId) {
        final AiSceneRouteRecord route = routeMapper.findByPublicId(routeId);
        if (route == null) {
            throw new BusinessException(BusinessCode.AI_SCENE_ROUTE_NOT_FOUND,
                    "场景路由不存在");
        }
        return route;
    }

    private AiSceneRouteResponse response(AiSceneRouteRecord route) {
        return new AiSceneRouteResponse(
                route.publicId(), route.sceneCode(), Long.toString(route.routeVersion()),
                route.status(), route.requiredCapability(), route.primaryModelPublicId(),
                route.primaryModelName(), route.fallbackModelPublicId(),
                route.fallbackModelName(), route.maximumRetries(), route.taskTimeoutSeconds(),
                route.publishedAt(), Long.toString(route.version()),
                route.createdAt(), route.updatedAt());
    }

    private long parseVersion(String version) {
        try {
            return Long.parseLong(version);
        } catch (NumberFormatException exception) {
            throw versionConflict();
        }
    }

    private void record(
            AdminPrincipal principal,
            AdminOperationEventType event,
            String routeId,
            String ipAddress) {
        operationLogService.recordSuccess(
                principal.administratorId(), event, AdminResourceType.AI_SCENE_ROUTE,
                routeId, ipAddress);
    }

    private BusinessException invalid(String message) {
        return new BusinessException(BusinessCode.AI_SCENE_ROUTE_INVALID, message);
    }

    private BusinessException statusConflict(String message) {
        return new BusinessException(BusinessCode.AI_SCENE_ROUTE_STATUS_CONFLICT, message);
    }

    private BusinessException versionConflict() {
        return new BusinessException(BusinessCode.COMMON_VERSION_CONFLICT,
                "场景路由已经变化，请刷新后重试");
    }
}
