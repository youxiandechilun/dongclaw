package com.dongclaw.backend.module.ai.support.bootstrap;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.api.SortDirection;
import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.module.ai.model.connection.AiConfigurationStatus;
import com.dongclaw.backend.module.ai.model.connection.AiConnectionProtocol;
import com.dongclaw.backend.module.ai.model.request.connection.AiConnectionCreateRequest;
import com.dongclaw.backend.module.ai.model.request.model.AiModelCreateRequest;
import com.dongclaw.backend.module.ai.model.request.route.AiSceneRouteCreateRequest;
import com.dongclaw.backend.module.ai.model.response.connection.AiConnectionResponse;
import com.dongclaw.backend.module.ai.model.response.model.AiModelResponse;
import com.dongclaw.backend.module.ai.model.response.route.AiSceneRouteResponse;
import com.dongclaw.backend.module.ai.model.route.AiSceneCapability;
import com.dongclaw.backend.module.ai.model.route.AssistantCapabilityRouteCatalog;
import com.dongclaw.backend.module.ai.integration.model.AiProviderCode;
import com.dongclaw.backend.module.ai.integration.service.AiIntegrationProvisioner;
import com.dongclaw.backend.module.ai.integration.support.AiProviderTemplateCatalog;
import com.dongclaw.backend.module.ai.service.connection.AiConnectionService;
import com.dongclaw.backend.module.ai.service.connection.AiConnectionProviderValidationService;
import com.dongclaw.backend.module.ai.service.model.AiModelService;
import com.dongclaw.backend.module.ai.service.route.AiSceneRouteService;
import com.dongclaw.backend.module.assistant.model.official.OfficialAssistantStatus;
import com.dongclaw.backend.module.assistant.service.manifest.OfficialAssistantManifestService;
import com.dongclaw.backend.module.assistant.service.official.OfficialAssistantService;
import com.dongclaw.backend.module.auth.mapper.AdminAccountMapper;
import com.dongclaw.backend.module.auth.model.enums.AdminStatus;
import com.dongclaw.backend.module.auth.model.record.AdminAccountRecord;
import com.dongclaw.backend.module.security.model.enums.SecurityCredentialPurpose;
import com.dongclaw.backend.module.security.model.enums.SecurityCredentialStatus;
import com.dongclaw.backend.module.security.model.request.SecurityCredentialCreateRequest;
import com.dongclaw.backend.module.security.model.request.SecurityCredentialPageQuery;
import com.dongclaw.backend.module.security.model.response.SecurityCredentialResponse;
import com.dongclaw.backend.module.security.service.SecurityCredentialService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Component
public class VolcengineAiBootstrapRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(VolcengineAiBootstrapRunner.class);
    private static final String COMMAND_OPTION = "dongclaw.command";
    private static final String COMMAND = "configure-volcengine-ai";
    private static final String CONNECTION_KEY = "VOLCENGINE_ARK";
    private static final String IP_ADDRESS = "127.0.0.1";
    private static final PageQuery PAGE = new PageQuery(1, 100, "createdAt", SortDirection.DESC);
    private final AdminAccountMapper adminAccountMapper;
    private final SecurityCredentialService credentialService;
    private final AiConnectionService connectionService;
    private final AiConnectionProviderValidationService connectionValidationService;
    private final AiModelService modelService;
    private final AiSceneRouteService routeService;
    private final OfficialAssistantService assistantService;
    private final OfficialAssistantManifestService manifestService;
    private final AiIntegrationProvisioner integrationProvisioner;
    private final AiProviderTemplateCatalog providerTemplateCatalog;

    public VolcengineAiBootstrapRunner(
            AdminAccountMapper adminAccountMapper,
            SecurityCredentialService credentialService,
            AiConnectionService connectionService,
            AiConnectionProviderValidationService connectionValidationService,
            AiModelService modelService,
            AiSceneRouteService routeService,
            OfficialAssistantService assistantService,
            OfficialAssistantManifestService manifestService,
            AiIntegrationProvisioner integrationProvisioner,
            AiProviderTemplateCatalog providerTemplateCatalog) {
        this.adminAccountMapper = adminAccountMapper;
        this.credentialService = credentialService;
        this.connectionService = connectionService;
        this.connectionValidationService = connectionValidationService;
        this.modelService = modelService;
        this.routeService = routeService;
        this.assistantService = assistantService;
        this.manifestService = manifestService;
        this.integrationProvisioner = integrationProvisioner;
        this.providerTemplateCatalog = providerTemplateCatalog;
    }

    @Override
    public void run(ApplicationArguments arguments) {
        if (!isCommand(arguments)) {
            return;
        }
        final AdminPrincipal principal = principal(requiredEnvironment("DONGCLAW_ADMIN_USERNAME"));
        final String credentialId = ensureCredential(principal);
        final String primaryIdentifier = requiredEnvironment("DONGCLAW_VOLCENGINE_PRIMARY_MODEL");
        final String fallbackIdentifier = requiredEnvironment("DONGCLAW_VOLCENGINE_FALLBACK_MODEL");
        final AiConnectionResponse connection = ensureConnection(
                credentialId, primaryIdentifier, principal);
        final AiModelResponse primary = ensureModel(new ModelSpec(
                "VOLC_DOUBAO_SEED_21_PRO", "豆包 Seed 2.1 Pro",
                primaryIdentifier, true, false, false, false,
                200_000L, 32_768L), connection, principal);
        final AiModelResponse fallback = ensureModel(new ModelSpec(
                "VOLC_DOUBAO_SEED_21_TURBO", "豆包 Seed 2.1 Turbo",
                fallbackIdentifier, true, false, false, false,
                200_000L, 32_768L), connection, principal);
        ensureModel(new ModelSpec(
                "VOLC_DEEPSEEK_V4_PRO", "DeepSeek V4 Pro",
                "deepseek-v4-pro-260425", true, false, false, false,
                200_000L, 32_768L), connection, principal);
        ensureModel(new ModelSpec(
                "VOLC_GLM_52", "GLM 5.2",
                "glm-5-2-260617", true, false, false, false,
                200_000L, 32_768L), connection, principal);
        final AiModelResponse vision = ensureModel(new ModelSpec(
                "VOLC_DOUBAO_SEED_21_VISION", "豆包 Seed 2.1 Pro 视觉理解",
                primaryIdentifier, true, true, false, false,
                200_000L, 32_768L), connection, principal);
        final AiModelResponse image = ensureModel(new ModelSpec(
                "VOLC_DOUBAO_SEEDREAM_50_PRO", "豆包 Seedream 5.0 Pro 图片生成",
                "doubao-seedream-5-0-pro-260628", false, false, true, false,
                null, null), connection, principal);
        final AiModelResponse video = ensureModel(new ModelSpec(
                "VOLC_DOUBAO_SEEDANCE_25", "豆包 Seedance 2.5 视频生成",
                "doubao-seedance-2-5-260628", false, false, false, true,
                null, null), connection, principal);
        final Set<String> sceneCodes = new LinkedHashSet<>();
        AssistantCapabilityRouteCatalog.BASE_SCENES.forEach(
                scene -> sceneCodes.add(scene.code()));
        routeService.page(PAGE).items().stream()
                .filter(route -> route.status() == AiConfigurationStatus.ACTIVE)
                .filter(route -> route.requiredCapability() == AiSceneCapability.TEXT_GENERATION)
                .map(route -> route.sceneCode())
                .filter(AssistantCapabilityRouteCatalog::supportsBaseScene)
                .forEach(sceneCodes::add);
        for (String sceneCode : sceneCodes) {
            ensureRoute(sceneCode, AiSceneCapability.TEXT_GENERATION,
                    primary.modelId(), fallback.modelId(), 300, principal);
            ensureRoute(AssistantCapabilityRouteCatalog.imageUnderstanding(sceneCode),
                    AiSceneCapability.IMAGE_UNDERSTANDING,
                    vision.modelId(), null, 300, principal);
            ensureRoute(AssistantCapabilityRouteCatalog.imageGeneration(sceneCode),
                    AiSceneCapability.IMAGE_GENERATION,
                    image.modelId(), null, 300, principal);
            ensureRoute(AssistantCapabilityRouteCatalog.videoGeneration(sceneCode),
                    AiSceneCapability.VIDEO_GENERATION,
                    video.modelId(), null, 1800, principal);
        }
        ensureRoute("IMAGE_UNDERSTANDING", AiSceneCapability.IMAGE_UNDERSTANDING,
                vision.modelId(), null, 300, principal);
        ensureRoute("IMAGE_GENERATION", AiSceneCapability.IMAGE_GENERATION,
                image.modelId(), null, 300, principal);
        ensureRoute("VIDEO_GENERATION", AiSceneCapability.VIDEO_GENERATION,
                video.modelId(), null, 1800, principal);
        final var commercials = integrationProvisioner.reconcileCommercials(
                connection.configurationId(),
                providerTemplateCatalog.required(AiProviderCode.VOLCENGINE_ARK).fallbackModels(),
                principal, IP_ADDRESS);
        log.info("火山方舟存量成本与积分核对完成 newPrices={} warnings={}",
                commercials.priceCount(), commercials.warnings().size());
        publishAssistants(principal);
        final var manifest = manifestService.publish(
                "volcengine-ai-bootstrap-v1", principal, IP_ADDRESS);
        log.info("火山方舟 AI 配置完成 models=7 routes={} manifestVersion={}",
                sceneCodes.size() * 4 + 3,
                manifest.manifestVersion());
    }

    private String ensureCredential(AdminPrincipal principal) {
        final var query = new SecurityCredentialPageQuery(
                1, 100, SecurityCredentialPurpose.AI_SERVICE_API_KEY,
                SecurityCredentialStatus.ACTIVE, "createdAt", SortDirection.DESC);
        final List<SecurityCredentialResponse> existing = credentialService.page(query).items();
        if (!existing.isEmpty()) {
            log.info("复用现有生效 AI 服务安全凭据 credentialId={}",
                    existing.getFirst().credentialId());
            return existing.getFirst().credentialId();
        }
        final var created = credentialService.create(new SecurityCredentialCreateRequest(
                SecurityCredentialPurpose.AI_SERVICE_API_KEY,
                requiredEnvironment("DONGCLAW_VOLCENGINE_API_KEY"), null),
                principal, IP_ADDRESS);
        log.info("火山方舟 API Key 已加密写入安全凭据 credentialId={}", created.credentialId());
        return created.credentialId();
    }

    private AiConnectionResponse ensureConnection(
            String credentialId,
            String validationModel,
            AdminPrincipal principal) {
        AiConnectionResponse current = connectionService.page(PAGE).items().stream()
                .filter(item -> CONNECTION_KEY.equals(item.connectionKey()))
                .findFirst()
                .orElse(null);
        if (current == null) {
            current = connectionService.create(new AiConnectionCreateRequest(
                    CONNECTION_KEY, "火山方舟北京区", AiConnectionProtocol.OPENAI_COMPATIBLE,
                    requiredEnvironment("DONGCLAW_VOLCENGINE_BASE_URL"), credentialId,
                    validationModel, 120_000, 20, null, null), principal, IP_ADDRESS);
        } else if (current.status() == AiConfigurationStatus.DISABLED) {
            current = connectionService.restoreAsDraft(
                    current.configurationId(), principal, IP_ADDRESS);
        }
        if (current.status() == AiConfigurationStatus.DRAFT
                || current.status() == AiConfigurationStatus.ERROR) {
            current = connectionService.validate(current.configurationId(), principal, IP_ADDRESS);
        }
        if (current.status() == AiConfigurationStatus.READY_TO_PUBLISH) {
            current = connectionService.publish(current.configurationId(), principal, IP_ADDRESS);
        }
        requireActive(current.status(), "火山方舟连接");
        final var liveValidation = connectionValidationService.validate(
                connectionService.requiredByConfigurationId(current.configurationId()),
                validationModel);
        if (!liveValidation.valid()) {
            throw new IllegalStateException("火山方舟连接复核失败：" + liveValidation.message());
        }
        log.info("火山方舟连接校验并发布完成 configurationId={}", current.configurationId());
        return current;
    }

    private AiModelResponse ensureModel(
            ModelSpec spec,
            AiConnectionResponse connection,
            AdminPrincipal principal) {
        AiModelResponse current = modelService.page(PAGE).items().stream()
                .filter(item -> spec.modelKey().equals(item.modelKey()))
                .findFirst()
                .orElse(null);
        if (current == null || current.status() == AiConfigurationStatus.DISABLED) {
            current = modelService.create(new AiModelCreateRequest(
                    spec.modelKey(), connection.configurationId(), spec.displayName(),
                    spec.providerIdentifier(), spec.textGeneration(),
                    spec.imageUnderstanding(), spec.imageGeneration(),
                    spec.videoGeneration(), false,
                    spec.maximumInputUnits(), spec.maximumOutputUnits()), principal, IP_ADDRESS);
        }
        if (current.status() == AiConfigurationStatus.DRAFT
                || current.status() == AiConfigurationStatus.ERROR) {
            current = modelService.validate(current.modelId(), principal, IP_ADDRESS);
        }
        if (current.status() == AiConfigurationStatus.READY_TO_PUBLISH) {
            current = modelService.enable(current.modelId(), principal, IP_ADDRESS);
        }
        requireActive(current.status(), spec.displayName());
        log.info("模型真实校验并启用完成 model={} providerId={}",
                spec.displayName(), spec.providerIdentifier());
        return current;
    }

    private void ensureRoute(
            String sceneCode,
            AiSceneCapability capability,
            String primaryModelId,
            String fallbackModelId,
            int timeoutSeconds,
            AdminPrincipal principal) {
        AiSceneRouteResponse current = routeService.page(PAGE).items().stream()
                .filter(item -> sceneCode.equals(item.sceneCode()))
                .findFirst()
                .orElse(null);
        if (current == null || current.status() == AiConfigurationStatus.DISABLED) {
            current = routeService.create(new AiSceneRouteCreateRequest(
                    sceneCode, capability, primaryModelId, fallbackModelId,
                    fallbackModelId == null ? 0 : 2, timeoutSeconds), principal, IP_ADDRESS);
        }
        if (current.status() == AiConfigurationStatus.DRAFT) {
            current = routeService.publish(current.routeId(), principal, IP_ADDRESS);
        }
        requireActive(current.status(), sceneCode + " 场景路由");
    }

    private void publishAssistants(AdminPrincipal principal) {
        final var assistants = assistantService.page(
                new PageQuery(1, 100, "sortOrder", SortDirection.ASC)).items();
        if (assistants.size() != 10) {
            throw new IllegalStateException("官方 dong虾 数量必须为 10，实际为 " + assistants.size());
        }
        for (var assistant : assistants) {
            if (assistant.status() == OfficialAssistantStatus.DRAFT) {
                assistantService.publish(assistant.assistantId(), principal, IP_ADDRESS);
                log.info("官方 dong虾 已发布 code={} name={}", assistant.code(), assistant.name());
            } else if (assistant.status() != OfficialAssistantStatus.ACTIVE) {
                throw new IllegalStateException("官方 dong虾 当前不可发布：" + assistant.name());
            }
        }
    }

    private AdminPrincipal principal(String username) {
        final AdminAccountRecord account = adminAccountMapper.findByUsername(username);
        if (account == null || account.status() != AdminStatus.ACTIVE) {
            throw new IllegalStateException("配置操作要求有效管理员：" + username);
        }
        return new AdminPrincipal(
                account.id(), 0, account.publicId(), account.displayName(),
                "local-volcengine-ai-bootstrap", OffsetDateTime.now().plusHours(1));
    }

    private boolean isCommand(ApplicationArguments arguments) {
        final List<String> values = arguments.getOptionValues(COMMAND_OPTION);
        return values != null && values.contains(COMMAND);
    }

    private String requiredEnvironment(String name) {
        final String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("缺少火山方舟配置输入：" + name);
        }
        return value.strip();
    }

    private void requireActive(AiConfigurationStatus status, String resource) {
        if (status != AiConfigurationStatus.ACTIVE) {
            throw new IllegalStateException(resource + " 未进入生效状态，当前为 " + status);
        }
    }

    private record ModelSpec(
            String modelKey,
            String displayName,
            String providerIdentifier,
            boolean textGeneration,
            boolean imageUnderstanding,
            boolean imageGeneration,
            boolean videoGeneration,
            Long maximumInputUnits,
            Long maximumOutputUnits) {
    }
}
