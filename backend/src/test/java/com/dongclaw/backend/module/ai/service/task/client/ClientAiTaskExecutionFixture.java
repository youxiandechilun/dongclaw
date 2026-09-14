package com.dongclaw.backend.module.ai.service.task.client;

import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.module.ai.model.connection.AiConnectionProtocol;
import com.dongclaw.backend.module.ai.model.connection.AiConfigurationStatus;
import com.dongclaw.backend.module.ai.model.price.AiModelPriceStatus;
import com.dongclaw.backend.module.ai.model.request.billing.PointBillingRuleCreateRequest;
import com.dongclaw.backend.module.ai.model.request.connection.AiConnectionCreateRequest;
import com.dongclaw.backend.module.ai.model.request.model.AiModelCreateRequest;
import com.dongclaw.backend.module.ai.model.request.price.AiModelPriceCreateRequest;
import com.dongclaw.backend.module.ai.model.request.price.AiModelPriceUpdateRequest;
import com.dongclaw.backend.module.ai.model.request.route.AiSceneRouteCreateRequest;
import com.dongclaw.backend.module.ai.model.response.model.AiModelResponse;
import com.dongclaw.backend.module.ai.model.route.AiSceneCapability;
import com.dongclaw.backend.module.ai.model.route.AssistantCapabilityRouteCatalog;
import com.dongclaw.backend.module.ai.service.billing.PointBillingRuleService;
import com.dongclaw.backend.module.ai.service.connection.AiConnectionService;
import com.dongclaw.backend.module.ai.service.model.AiModelService;
import com.dongclaw.backend.module.ai.service.model.AiModelValidationStateService;
import com.dongclaw.backend.module.ai.service.price.AiModelPriceService;
import com.dongclaw.backend.module.ai.service.route.AiSceneRouteService;
import com.dongclaw.backend.module.assistant.model.request.official.OfficialAssistantCreateRequest;
import com.dongclaw.backend.module.assistant.service.official.OfficialAssistantService;
import com.dongclaw.backend.module.security.model.enums.SecurityCredentialPurpose;
import com.dongclaw.backend.module.security.model.request.SecurityCredentialCreateRequest;
import com.dongclaw.backend.module.security.service.SecurityCredentialService;
import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;

@Component
class ClientAiTaskExecutionFixture {

    private static final String TEST_IP = "127.0.0.81";

    private final SecurityCredentialService credentialService;
    private final AiConnectionService connectionService;
    private final AiModelService modelService;
    private final AiModelValidationStateService modelValidationStateService;
    private final AiModelPriceService priceService;
    private final AiSceneRouteService routeService;
    private final PointBillingRuleService billingRuleService;
    private final OfficialAssistantService assistantService;
    private final PublicIdGenerator publicIdGenerator;

    ClientAiTaskExecutionFixture(
            SecurityCredentialService credentialService,
            AiConnectionService connectionService,
            AiModelService modelService,
            AiModelValidationStateService modelValidationStateService,
            AiModelPriceService priceService,
            AiSceneRouteService routeService,
            PointBillingRuleService billingRuleService,
            OfficialAssistantService assistantService,
            PublicIdGenerator publicIdGenerator) {
        this.credentialService = credentialService;
        this.connectionService = connectionService;
        this.modelService = modelService;
        this.modelValidationStateService = modelValidationStateService;
        this.priceService = priceService;
        this.routeService = routeService;
        this.billingRuleService = billingRuleService;
        this.assistantService = assistantService;
        this.publicIdGenerator = publicIdGenerator;
    }

    String configure(AdminPrincipal administrator, int providerPort) {
        final String credentialId = credentialService.create(
                new SecurityCredentialCreateRequest(
                        SecurityCredentialPurpose.AI_SERVICE_API_KEY,
                        "client-task-provider-key", OffsetDateTime.now().plusDays(7)),
                administrator, TEST_IP).credentialId();
        final var connectionDraft = connectionService.create(new AiConnectionCreateRequest(
                        "CLIENT_TASK_" + publicIdGenerator.generate(), "客户端任务连接",
                        AiConnectionProtocol.OPENAI_COMPATIBLE,
                        "http://127.0.0.1:" + providerPort + "/v1/",
                        credentialId, "client-task-model", 2_000, 2, null, null),
                administrator, TEST_IP);
        connectionService.validate(connectionDraft.configurationId(), administrator, TEST_IP);
        final var connection = connectionService.publish(
                connectionDraft.configurationId(), administrator, TEST_IP);
        final var modelDraft = modelService.create(new AiModelCreateRequest(
                        "CLIENT_TASK_MODEL_" + publicIdGenerator.generate(),
                        connection.configurationId(), "客户端任务模型", "client-task-model",
                        true, false, false, false, false, 8_192L, 2_048L),
                administrator, TEST_IP);
        final var model = modelService.enable(
                modelService.validate(modelDraft.modelId(), administrator, TEST_IP).modelId(),
                administrator, TEST_IP);
        final var fallbackDraft = modelService.create(new AiModelCreateRequest(
                        "CLIENT_TASK_FALLBACK_" + publicIdGenerator.generate(),
                        connection.configurationId(), "客户端任务备用模型",
                        "client-task-fallback-model", true, false, false, false, false,
                        8_192L, 2_048L), administrator, TEST_IP);
        final var fallback = modelService.enable(modelService.validate(
                        fallbackDraft.modelId(), administrator, TEST_IP).modelId(),
                administrator, TEST_IP);
        final var vision = capabilityModel(connection.configurationId(),
                "CLIENT_TASK_VISION_", "客户端任务图片理解模型",
                AiSceneCapability.IMAGE_UNDERSTANDING, administrator);
        final var image = capabilityModel(connection.configurationId(),
                "CLIENT_TASK_IMAGE_", "客户端任务图片生成模型",
                AiSceneCapability.IMAGE_GENERATION, administrator);
        final var video = capabilityModel(connection.configurationId(),
                "CLIENT_TASK_VIDEO_", "客户端任务视频生成模型",
                AiSceneCapability.VIDEO_GENERATION, administrator);
        configurePrices(administrator, model.modelId(), fallback.modelId());
        routeService.publish(routeService.create(new AiSceneRouteCreateRequest(
                        "CLIENT_TASK_TEXT", AiSceneCapability.TEXT_GENERATION,
                        model.modelId(), fallback.modelId(), 1, 120), administrator, TEST_IP)
                .routeId(), administrator, TEST_IP);
        publishCapabilityRoute("CLIENT_TASK_TEXT", AiSceneCapability.IMAGE_UNDERSTANDING,
                vision.modelId(), 120, administrator);
        publishCapabilityRoute("CLIENT_TASK_TEXT", AiSceneCapability.IMAGE_GENERATION,
                image.modelId(), 120, administrator);
        publishCapabilityRoute("CLIENT_TASK_TEXT", AiSceneCapability.VIDEO_GENERATION,
                video.modelId(), 1800, administrator);
        billingRuleService.publish(billingRuleService.create(
                        new PointBillingRuleCreateRequest(
                                "CLIENT_TASK_RULE", "客户端任务积分规则", "CLIENT_TASK_TEXT", "10", "2",
                                "1000", "500", null, null, "10", "2"),
                        administrator, TEST_IP).ruleId(), administrator, TEST_IP);
        final var assistant = assistantService.create(new OfficialAssistantCreateRequest(
                        "CLIENT_TASK_ASSISTANT", "dong任务测试", "测试任务链路",
                        "仅处理任务集成测试。", "请发送测试任务。",
                        "CLIENT_TASK_TEXT", "CLIENT_TASK_RULE",
                        "https://assets.example.test/assistants/client-task.png", 1, 30),
                administrator, TEST_IP);
        return assistantService.publish(
                assistant.assistantId(), administrator, TEST_IP).assistantId();
    }

    private AiModelResponse capabilityModel(
            String configurationId,
            String modelKeyPrefix,
            String displayName,
            AiSceneCapability capability,
            AdminPrincipal administrator) {
        final var draft = modelService.create(new AiModelCreateRequest(
                        modelKeyPrefix + publicIdGenerator.generate(), configurationId,
                        displayName, modelKeyPrefix.toLowerCase(),
                        false, capability == AiSceneCapability.IMAGE_UNDERSTANDING,
                        capability == AiSceneCapability.IMAGE_GENERATION,
                        capability == AiSceneCapability.VIDEO_GENERATION,
                        false, null, null), administrator, TEST_IP);
        final var validating = modelValidationStateService.begin(draft.modelId());
        modelValidationStateService.complete(validating.id(),
                AiConfigurationStatus.READY_TO_PUBLISH,
                "TEST_CAPABILITY_ACCEPTED", "集成测试能力目录");
        return modelService.enable(draft.modelId(), administrator, TEST_IP);
    }

    private void publishCapabilityRoute(
            String baseScene,
            AiSceneCapability capability,
            String modelId,
            int timeout,
            AdminPrincipal administrator) {
        final String sceneCode = switch (capability) {
            case IMAGE_UNDERSTANDING -> AssistantCapabilityRouteCatalog.imageUnderstanding(baseScene);
            case IMAGE_GENERATION -> AssistantCapabilityRouteCatalog.imageGeneration(baseScene);
            case VIDEO_GENERATION -> AssistantCapabilityRouteCatalog.videoGeneration(baseScene);
            default -> throw new IllegalArgumentException("测试夹具只接受多模态能力");
        };
        final var route = routeService.create(new AiSceneRouteCreateRequest(
                sceneCode, capability, modelId, null, 0, timeout), administrator, TEST_IP);
        routeService.publish(route.routeId(), administrator, TEST_IP);
    }

    private void configurePrices(
            AdminPrincipal administrator, String modelId, String fallbackModelId) {
        final var firstPrice = priceService.publish(priceService.create(
                        new AiModelPriceCreateRequest(modelId, "CNY",
                                "900000", "1900000", null, null, null),
                        administrator, TEST_IP).priceVersionId(), administrator, TEST_IP);
        final var replacementDraft = priceService.create(
                new AiModelPriceCreateRequest(modelId, "CNY",
                        "900000", "1900000", null, null, null), administrator, TEST_IP);
        final var replacement = priceService.update(replacementDraft.priceVersionId(),
                new AiModelPriceUpdateRequest("CNY", "1000000", "2000000",
                        null, null, null, replacementDraft.version()), administrator, TEST_IP);
        priceService.publish(replacement.priceVersionId(), administrator, TEST_IP);
        if (priceService.detail(firstPrice.priceVersionId()).status()
                != AiModelPriceStatus.DISABLED) {
            throw new AssertionError("发布新价格版本后旧版本未停用");
        }
        priceService.publish(priceService.create(
                        new AiModelPriceCreateRequest(fallbackModelId, "CNY",
                                "2000000", "3000000", null, null, null),
                        administrator, TEST_IP).priceVersionId(), administrator, TEST_IP);
    }
}
