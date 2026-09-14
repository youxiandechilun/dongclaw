package com.dongclaw.backend.module.ai.integration.service;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.api.SortDirection;
import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.module.ai.integration.model.AiIntegratedModelResponse;
import com.dongclaw.backend.module.ai.integration.model.AiProviderCode;
import com.dongclaw.backend.module.ai.integration.support.AiIntegrationModelSpec;
import com.dongclaw.backend.module.ai.integration.support.AiPointPricingPolicy;
import com.dongclaw.backend.module.ai.model.billing.PointBillingRuleRecord;
import com.dongclaw.backend.module.ai.model.connection.AiConfigurationStatus;
import com.dongclaw.backend.module.ai.model.request.billing.PointBillingRuleCreateRequest;
import com.dongclaw.backend.module.ai.model.request.model.AiModelCreateRequest;
import com.dongclaw.backend.module.ai.model.request.price.AiModelPriceCreateRequest;
import com.dongclaw.backend.module.ai.model.request.price.AiModelPricePageQuery;
import com.dongclaw.backend.module.ai.model.request.route.AiSceneRouteCreateRequest;
import com.dongclaw.backend.module.ai.model.price.AiModelPriceStatus;
import com.dongclaw.backend.module.ai.model.response.model.AiModelResponse;
import com.dongclaw.backend.module.ai.model.route.AiSceneCapability;
import com.dongclaw.backend.module.ai.model.route.AssistantCapabilityRouteCatalog;
import com.dongclaw.backend.module.ai.service.billing.PointBillingRuleService;
import com.dongclaw.backend.module.ai.service.model.AiModelService;
import com.dongclaw.backend.module.ai.service.model.AiModelValidationStateService;
import com.dongclaw.backend.module.ai.service.price.AiModelPriceService;
import com.dongclaw.backend.module.ai.service.route.AiSceneRouteService;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class AiIntegrationProvisioner {

    private static final PageQuery PAGE = new PageQuery(1, 100, "createdAt", SortDirection.DESC);
    private final AiModelService modelService;
    private final AiModelValidationStateService validationStateService;
    private final AiSceneRouteService routeService;
    private final AiModelPriceService priceService;
    private final PointBillingRuleService billingRuleService;
    private final AiPointPricingPolicy pricingPolicy;

    public AiIntegrationProvisioner(
            AiModelService modelService,
            AiModelValidationStateService validationStateService,
            AiSceneRouteService routeService,
            AiModelPriceService priceService,
            PointBillingRuleService billingRuleService,
            AiPointPricingPolicy pricingPolicy) {
        this.modelService = modelService;
        this.validationStateService = validationStateService;
        this.routeService = routeService;
        this.priceService = priceService;
        this.billingRuleService = billingRuleService;
        this.pricingPolicy = pricingPolicy;
    }

    public Provisioned provision(
            AiProviderCode providerCode,
            String connectionKey,
            String configurationId,
            List<AiIntegrationModelSpec> specs,
            boolean setAsDefaultRoutes,
            AdminPrincipal principal,
            String ipAddress) {
        final List<ModelBinding> bindings = new ArrayList<>();
        for (AiIntegrationModelSpec spec : specs) {
            bindings.add(importModel(providerCode, connectionKey, configurationId,
                    spec, principal, ipAddress));
        }
        int priceCount = publishPrices(bindings, principal, ipAddress);
        int routeCount = setAsDefaultRoutes
                ? publishRoutes(bindings, principal, ipAddress) : 0;
        final List<String> warnings = ensureBillingRules(bindings, principal, ipAddress);
        if (!setAsDefaultRoutes) {
            warnings.add("模型已经接入，但没有替换当前默认场景路由。");
        }
        if (priceCount == 0) {
            warnings.add("服务商没有提供可核验的结构化价格，现有积分规则未被自动覆盖。");
        }
        return new Provisioned(bindings.stream().map(this::response).toList(),
                routeCount, priceCount, warnings);
    }

    public CommercialReconciliation reconcileCommercials(
            String configurationId,
            List<AiIntegrationModelSpec> specs,
            AdminPrincipal principal,
            String ipAddress) {
        final Map<String, AiIntegrationModelSpec> byIdentifier = new LinkedHashMap<>();
        specs.forEach(spec -> byIdentifier.putIfAbsent(spec.providerIdentifier(), spec));
        final List<ModelBinding> bindings = modelService.page(PAGE).items().stream()
                .filter(model -> model.status() == AiConfigurationStatus.ACTIVE)
                .filter(model -> configurationId.equals(model.connectionConfigurationId()))
                .filter(model -> byIdentifier.containsKey(model.providerModelIdentifier()))
                .map(model -> new ModelBinding(model,
                        byIdentifier.get(model.providerModelIdentifier())))
                .toList();
        final int priceCount = publishMissingPrices(bindings, principal, ipAddress);
        final List<String> warnings = ensureBillingRules(bindings, principal, ipAddress);
        if (bindings.isEmpty()) {
            warnings.add("当前连接没有命中系统维护的成本目录，未修改价格和积分规则。");
        }
        return new CommercialReconciliation(priceCount, warnings);
    }

    private ModelBinding importModel(
            AiProviderCode providerCode, String connectionKey, String configurationId,
            AiIntegrationModelSpec spec, AdminPrincipal principal, String ipAddress) {
        AiModelResponse model = modelService.create(new AiModelCreateRequest(
                modelKey(providerCode, connectionKey, spec.providerIdentifier()),
                configurationId, fit(spec.displayName(), 128), spec.providerIdentifier(),
                spec.textGeneration(), spec.imageUnderstanding(), spec.imageGeneration(),
                spec.videoGeneration(), false, spec.maximumInputUnits(),
                spec.maximumOutputUnits()), principal, ipAddress);
        final var validating = validationStateService.begin(model.modelId());
        validationStateService.complete(validating.id(), AiConfigurationStatus.READY_TO_PUBLISH,
                "INTEGRATION_CATALOG_ACCEPTED",
                "连接鉴权已通过；模型能力来自" + spec.catalogSource());
        model = modelService.enable(model.modelId(), principal, ipAddress);
        return new ModelBinding(model, spec);
    }

    private int publishRoutes(
            List<ModelBinding> models, AdminPrincipal principal, String ipAddress) {
        final List<AiModelResponse> text = select(models, AiSceneCapability.TEXT_GENERATION);
        final List<AiModelResponse> vision = select(models, AiSceneCapability.IMAGE_UNDERSTANDING);
        final List<AiModelResponse> image = select(models, AiSceneCapability.IMAGE_GENERATION);
        final List<AiModelResponse> video = select(models, AiSceneCapability.VIDEO_GENERATION);
        final Set<String> sceneCodes = new LinkedHashSet<>();
        AssistantCapabilityRouteCatalog.BASE_SCENES.forEach(
                scene -> sceneCodes.add(scene.code()));
        routeService.page(PAGE).items().stream()
                .filter(route -> route.status() == AiConfigurationStatus.ACTIVE)
                .filter(route -> route.requiredCapability() == AiSceneCapability.TEXT_GENERATION)
                .map(route -> route.sceneCode())
                .filter(AssistantCapabilityRouteCatalog::supportsBaseScene)
                .forEach(sceneCodes::add);
        int count = 0;
        for (String sceneCode : sceneCodes) {
            if (!text.isEmpty()) {
                final String fallback = text.size() > 1 ? text.get(1).modelId() : null;
                publishRoute(sceneCode, AiSceneCapability.TEXT_GENERATION,
                        text.getFirst().modelId(), fallback, 300, principal, ipAddress);
                count++;
            }
            count += publishSelectedRoute(vision,
                    AssistantCapabilityRouteCatalog.imageUnderstanding(sceneCode),
                    AiSceneCapability.IMAGE_UNDERSTANDING, 300, principal, ipAddress);
            count += publishSelectedRoute(image,
                    AssistantCapabilityRouteCatalog.imageGeneration(sceneCode),
                    AiSceneCapability.IMAGE_GENERATION, 300, principal, ipAddress);
            count += publishSelectedRoute(video,
                    AssistantCapabilityRouteCatalog.videoGeneration(sceneCode),
                    AiSceneCapability.VIDEO_GENERATION, 1800, principal, ipAddress);
        }
        count += publishOptionalRoute(models, "IMAGE_UNDERSTANDING",
                AiSceneCapability.IMAGE_UNDERSTANDING, 300, principal, ipAddress);
        count += publishOptionalRoute(models, "IMAGE_GENERATION",
                AiSceneCapability.IMAGE_GENERATION, 300, principal, ipAddress);
        count += publishOptionalRoute(models, "VIDEO_GENERATION",
                AiSceneCapability.VIDEO_GENERATION, 1800, principal, ipAddress);
        return count;
    }

    private int publishOptionalRoute(
            List<ModelBinding> models, String sceneCode, AiSceneCapability capability,
            int timeout, AdminPrincipal principal, String ipAddress) {
        return publishSelectedRoute(select(models, capability), sceneCode, capability,
                timeout, principal, ipAddress);
    }

    private int publishSelectedRoute(
            List<AiModelResponse> candidates, String sceneCode, AiSceneCapability capability,
            int timeout, AdminPrincipal principal, String ipAddress) {
        if (candidates.isEmpty()) return 0;
        publishRoute(sceneCode, capability, candidates.getFirst().modelId(), null,
                timeout, principal, ipAddress);
        return 1;
    }

    private void publishRoute(
            String sceneCode, AiSceneCapability capability, String primary, String fallback,
            int timeout, AdminPrincipal principal, String ipAddress) {
        final var route = routeService.create(new AiSceneRouteCreateRequest(
                sceneCode, capability, primary, fallback, fallback == null ? 0 : 2,
                timeout), principal, ipAddress);
        routeService.publish(route.routeId(), principal, ipAddress);
    }

    private List<AiModelResponse> select(
            List<ModelBinding> models, AiSceneCapability capability) {
        return models.stream().map(ModelBinding::model).filter(model -> switch (capability) {
            case TEXT_GENERATION -> model.textGeneration();
            case IMAGE_UNDERSTANDING -> model.imageUnderstanding();
            case IMAGE_GENERATION -> model.imageGeneration();
            case VIDEO_GENERATION -> model.videoGeneration();
            case TOOL_CALLING -> model.toolCalling();
        }).toList();
    }

    private int publishPrices(
            List<ModelBinding> models, AdminPrincipal principal, String ipAddress) {
        int count = 0;
        for (ModelBinding binding : models) {
            final AiIntegrationModelSpec spec = binding.spec();
            if (spec.inputCostPerMillionMinor() == null && spec.outputCostPerMillionMinor() == null
                    && spec.imageCostMinor() == null && spec.videoSecondCostMinor() == null) {
                continue;
            }
            final var price = priceService.create(new AiModelPriceCreateRequest(
                    binding.model().modelId(), "CNY", string(spec.inputCostPerMillionMinor()),
                    string(spec.outputCostPerMillionMinor()), string(spec.imageCostMinor()),
                    string(spec.videoSecondCostMinor()), null), principal, ipAddress);
            priceService.publish(price.priceVersionId(), principal, ipAddress);
            count++;
        }
        return count;
    }

    private int publishMissingPrices(
            List<ModelBinding> models, AdminPrincipal principal, String ipAddress) {
        final List<ModelBinding> missing = models.stream().filter(binding ->
                priceService.page(new AiModelPricePageQuery(
                        1, 1, binding.model().modelId(), AiModelPriceStatus.ACTIVE))
                        .items().isEmpty()).toList();
        return publishPrices(missing, principal, ipAddress);
    }

    private List<String> ensureBillingRules(
            List<ModelBinding> models, AdminPrincipal principal, String ipAddress) {
        final List<String> warnings = new ArrayList<>();
        final Map<String, PointBillingRuleRecord> existing = new LinkedHashMap<>();
        billingRuleService.page(PAGE).items().forEach(item -> {
            if (item.status() == AiConfigurationStatus.ACTIVE) existing.put(item.ruleKey(), null);
        });
        final AiIntegrationModelSpec text = models.stream().map(ModelBinding::spec)
                .filter(item -> item.inputCostPerMillionMinor() != null
                        && item.outputCostPerMillionMinor() != null).findFirst().orElse(null);
        if (text != null) {
            for (AssistantCapabilityRouteCatalog.BaseScene scene
                    : AssistantCapabilityRouteCatalog.BASE_SCENES) {
                final String key = "OFFICIAL_" + scene.code().replace("_WORK", "") + "_STANDARD";
                if (!existing.containsKey(key)) {
                    publishRule(key, scene.name() + "标准积分规则", scene.code(),
                            "20", "0", Long.toString(pricingPolicy.unitsPerPoint(text.inputCostPerMillionMinor())),
                            Long.toString(pricingPolicy.unitsPerPoint(text.outputCostPerMillionMinor())), null, null,
                            "200", principal, ipAddress);
                }
            }
        }
        final AiIntegrationModelSpec image = models.stream().map(ModelBinding::spec)
                .filter(item -> item.imageCostMinor() != null).findFirst().orElse(null);
        if (image != null && !existing.containsKey("MEDIA_IMAGE_GENERATION_STANDARD")) {
            final String points = Long.toString(pricingPolicy.points(image.imageCostMinor(), 1));
            publishRule("MEDIA_IMAGE_GENERATION_STANDARD", "图片生成标准积分规则",
                    "IMAGE_GENERATION", points, "0", null, null, points, null,
                    points, principal, ipAddress);
        }
        final AiIntegrationModelSpec video = models.stream().map(ModelBinding::spec)
                .filter(item -> item.videoSecondCostMinor() != null).findFirst().orElse(null);
        if (video != null && !existing.containsKey("MEDIA_VIDEO_GENERATION_STANDARD")) {
            final String perSecond = Long.toString(pricingPolicy.points(video.videoSecondCostMinor(), 1));
            final String tenSeconds = Long.toString(pricingPolicy.points(video.videoSecondCostMinor(), 10));
            publishRule("MEDIA_VIDEO_GENERATION_STANDARD", "视频生成标准积分规则",
                    "VIDEO_GENERATION", tenSeconds, "0", null, null, null,
                    perSecond, tenSeconds, principal, ipAddress);
        }
        if (text == null) warnings.add("没有可核验的文本成本价，未创建新的文本积分规则。");
        return warnings;
    }

    private void publishRule(
            String key, String name, String scene, String reserved, String base,
            String input, String output, String image, String video, String maximum,
            AdminPrincipal principal, String ipAddress) {
        final var rule = billingRuleService.create(new PointBillingRuleCreateRequest(
                key, name, scene, reserved, base, input, output, image, video,
                maximum, "0"), principal, ipAddress);
        billingRuleService.publish(rule.ruleId(), principal, ipAddress);
    }

    private String modelKey(AiProviderCode provider, String connectionKey, String identifier) {
        try {
            final byte[] digest = MessageDigest.getInstance("SHA-256").digest(
                    (connectionKey + "\n" + identifier).getBytes(StandardCharsets.UTF_8));
            return ("AUTO_" + provider.name() + "_" + HexFormat.of().formatHex(digest, 0, 8))
                    .substring(0, Math.min(64, 6 + provider.name().length() + 16));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("运行环境缺少 SHA-256", exception);
        }
    }

    private AiIntegratedModelResponse response(ModelBinding binding) {
        final List<String> capabilities = new ArrayList<>();
        if (binding.model().textGeneration()) capabilities.add("文本生成");
        if (binding.model().imageUnderstanding()) capabilities.add("图片理解");
        if (binding.model().imageGeneration()) capabilities.add("图片生成");
        if (binding.model().videoGeneration()) capabilities.add("视频生成");
        return new AiIntegratedModelResponse(binding.model().modelId(),
                binding.model().displayName(), binding.model().providerModelIdentifier(),
                capabilities, binding.spec().catalogSource());
    }

    private String fit(String value, int maximum) {
        return value.length() <= maximum ? value : value.substring(0, maximum);
    }

    private String string(Long value) {
        return value == null ? null : Long.toString(value);
    }

    public record Provisioned(
            List<AiIntegratedModelResponse> models,
            int routeCount,
            int priceCount,
            List<String> warnings) {
    }

    public record CommercialReconciliation(int priceCount, List<String> warnings) {
    }

    private record ModelBinding(AiModelResponse model, AiIntegrationModelSpec spec) {
    }

}
