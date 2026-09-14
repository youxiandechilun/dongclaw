package com.dongclaw.backend.module.ai.integration.service;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.module.ai.integration.mapper.AiIntegrationMapper;
import com.dongclaw.backend.module.ai.integration.model.AiIntegrationCreateRequest;
import com.dongclaw.backend.module.ai.integration.model.AiIntegrationResultResponse;
import com.dongclaw.backend.module.ai.integration.model.AiIntegrationSummaryRecord;
import com.dongclaw.backend.module.ai.integration.model.AiIntegrationSummaryResponse;
import com.dongclaw.backend.module.ai.integration.model.AiProviderCode;
import com.dongclaw.backend.module.ai.integration.model.AiProviderDefinitionResponse;
import com.dongclaw.backend.module.ai.integration.support.AiIntegrationModelResolver;
import com.dongclaw.backend.module.ai.integration.support.AiIntegrationModelSpec;
import com.dongclaw.backend.module.ai.integration.support.AiProviderTemplate;
import com.dongclaw.backend.module.ai.integration.support.AiProviderTemplateCatalog;
import com.dongclaw.backend.module.ai.model.connection.AiConfigurationStatus;
import com.dongclaw.backend.module.ai.model.connection.AiConnectionRecord;
import com.dongclaw.backend.module.ai.model.connection.AiValidationResult;
import com.dongclaw.backend.module.ai.model.request.connection.AiConnectionCreateRequest;
import com.dongclaw.backend.module.ai.provider.AiAdapterRegistry;
import com.dongclaw.backend.module.ai.provider.AiProviderCommunicationException;
import com.dongclaw.backend.module.ai.provider.AiProviderResponseException;
import com.dongclaw.backend.module.ai.provider.adapter.AiServiceAdapter;
import com.dongclaw.backend.module.ai.provider.model.AiProviderModelDescriptor;
import com.dongclaw.backend.module.ai.service.connection.AiConnectionService;
import com.dongclaw.backend.module.ai.support.AiEndpointPolicy;
import com.dongclaw.backend.module.security.model.enums.SecurityCredentialPurpose;
import com.dongclaw.backend.module.security.model.request.SecurityCredentialCreateRequest;
import com.dongclaw.backend.module.security.service.SecurityCredentialService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
public class AiIntegrationService {

    private static final int REQUEST_TIMEOUT_MS = 120_000;
    private static final int MAXIMUM_CONCURRENCY = 20;

    private final AiProviderTemplateCatalog providerCatalog;
    private final AiIntegrationModelResolver modelResolver;
    private final AiIntegrationMapper integrationMapper;
    private final AiAdapterRegistry adapterRegistry;
    private final AiEndpointPolicy endpointPolicy;
    private final SecurityCredentialService credentialService;
    private final AiConnectionService connectionService;
    private final AiIntegrationProvisioner provisioner;

    public AiIntegrationService(
            AiProviderTemplateCatalog providerCatalog,
            AiIntegrationModelResolver modelResolver,
            AiIntegrationMapper integrationMapper,
            AiAdapterRegistry adapterRegistry,
            AiEndpointPolicy endpointPolicy,
            SecurityCredentialService credentialService,
            AiConnectionService connectionService,
            AiIntegrationProvisioner provisioner) {
        this.providerCatalog = providerCatalog;
        this.modelResolver = modelResolver;
        this.integrationMapper = integrationMapper;
        this.adapterRegistry = adapterRegistry;
        this.endpointPolicy = endpointPolicy;
        this.credentialService = credentialService;
        this.connectionService = connectionService;
        this.provisioner = provisioner;
    }

    public List<AiProviderDefinitionResponse> providers() {
        return providerCatalog.definitions();
    }

    public List<AiIntegrationSummaryResponse> integrations() {
        return integrationMapper.listSummaries().stream().map(this::response).toList();
    }

    @Transactional
    public AiIntegrationResultResponse create(
            AiIntegrationCreateRequest request,
            AdminPrincipal principal,
            String ipAddress) {
        final AiProviderTemplate provider = providerCatalog.required(request.providerCode());
        final String baseUri = baseUri(request.baseUri(), provider);
        final AiServiceAdapter adapter = adapterRegistry.required(provider.protocol());
        final char[] apiKey = request.apiKey().toCharArray();
        final List<String> warnings = new ArrayList<>();
        try {
            final AiConnectionRecord probe = probeConnection(provider, baseUri,
                    requestedValidationModel(request, provider));
            final List<AiProviderModelDescriptor> discovered = discover(
                    adapter, probe, apiKey, warnings);
            final List<AiIntegrationModelSpec> models = modelResolver.resolve(
                    provider, discovered, request.validationModelIdentifier(),
                    request.importKnownMediaModels());
            final String validationModel = modelResolver.validationModel(
                    provider, models, request.validationModelIdentifier());
            requireValid(adapter.validate(probe, apiKey, validationModel));
            final var credential = credentialService.create(
                    new SecurityCredentialCreateRequest(
                            SecurityCredentialPurpose.AI_SERVICE_API_KEY,
                            request.apiKey(), null), principal, ipAddress);
            final String connectionKey = connectionKey(provider.code());
            var connection = connectionService.create(new AiConnectionCreateRequest(
                    connectionKey, request.displayName().strip(), provider.protocol(), baseUri,
                    credential.credentialId(), validationModel, REQUEST_TIMEOUT_MS,
                    MAXIMUM_CONCURRENCY, null, null), principal, ipAddress);
            connection = connectionService.validate(
                    connection.configurationId(), principal, ipAddress);
            connection = connectionService.publish(
                    connection.configurationId(), principal, ipAddress);
            final var provisioned = provisioner.provision(
                    provider.code(), connectionKey, connection.configurationId(), models,
                    request.setAsDefaultRoutes(), principal, ipAddress);
            warnings.addAll(provisioned.warnings());
            final AiIntegrationSummaryRecord summary = requiredSummary(connection.connectionId());
            return new AiIntegrationResultResponse(response(summary),
                    provisioned.models(), List.copyOf(warnings));
        } finally {
            Arrays.fill(apiKey, '\0');
        }
    }

    @Transactional
    public AiIntegrationResultResponse synchronize(
            String integrationId,
            AdminPrincipal principal,
            String ipAddress) {
        final AiIntegrationSummaryRecord summary = requiredSummary(integrationId);
        final AiConnectionRecord connection = connectionService.requiredByConfigurationId(
                summary.configurationId());
        if (connection.status() != AiConfigurationStatus.ACTIVE) {
            throw invalid("只有生效中的 AI 服务才能同步模型目录");
        }
        final AiProviderCode code = providerCatalog.identify(
                summary.connectionKey(), summary.baseUri(), summary.protocol());
        final AiProviderTemplate provider = providerCatalog.required(code);
        final AiServiceAdapter adapter = adapterRegistry.required(connection.protocol());
        final char[] apiKey = credentialService.resolveActive(
                connection.apiKeyCredentialPublicId(),
                SecurityCredentialPurpose.AI_SERVICE_API_KEY);
        try {
            requireValid(adapter.validate(
                    connection, apiKey, connection.validationModelIdentifier()));
            final List<String> warnings = new ArrayList<>();
            final List<AiProviderModelDescriptor> discovered = discover(
                    adapter, connection, apiKey, warnings);
            final List<AiIntegrationModelSpec> resolved = modelResolver.resolve(
                    provider, discovered, connection.validationModelIdentifier(), true);
            final Set<String> existing = new HashSet<>(integrationMapper.listModelIdentifiers(
                    connection.publicId()));
            final List<AiIntegrationModelSpec> added = resolved.stream()
                    .filter(model -> !existing.contains(model.providerIdentifier())).toList();
            final var provisioned = added.isEmpty() ? null : provisioner.provision(
                    code, connection.connectionKey(), connection.publicId(), added,
                    false, principal, ipAddress);
            if (provisioned != null) warnings.addAll(provisioned.warnings());
            final var commercials = provisioner.reconcileCommercials(
                    connection.publicId(), resolved, principal, ipAddress);
            warnings.addAll(commercials.warnings());
            if (added.isEmpty()) {
                warnings.add("模型目录已经是最新版本；存量成本价和积分规则也已核对。");
            }
            return new AiIntegrationResultResponse(response(requiredSummary(integrationId)),
                    provisioned == null ? List.of() : provisioned.models(),
                    List.copyOf(warnings));
        } finally {
            Arrays.fill(apiKey, '\0');
        }
    }

    private List<AiProviderModelDescriptor> discover(
            AiServiceAdapter adapter, AiConnectionRecord connection,
            char[] apiKey, List<String> warnings) {
        try {
            return adapter.discoverModels(connection, apiKey);
        } catch (AiProviderResponseException | AiProviderCommunicationException exception) {
            warnings.add("服务没有返回可读取的模型目录，已改用内置目录或校验模型。");
            return List.of();
        }
    }

    private AiConnectionRecord probeConnection(
            AiProviderTemplate provider, String baseUri, String validationModel) {
        return new AiConnectionRecord(0, "PROBE", 0, "PROBE", "PROBE",
                provider.displayName(), 0, AiConfigurationStatus.DRAFT,
                provider.protocol(), baseUri, "PROBE", validationModel,
                REQUEST_TIMEOUT_MS, MAXIMUM_CONCURRENCY, null, null,
                null, null, null, null, null, 0, 0, null, null);
    }

    private String requestedValidationModel(
            AiIntegrationCreateRequest request, AiProviderTemplate provider) {
        final String requested = request.validationModelIdentifier();
        if (requested != null && !requested.isBlank()) return requested.strip();
        if (provider.defaultValidationModel() != null) return provider.defaultValidationModel();
        return "AUTO_DISCOVERY";
    }

    private String baseUri(String requested, AiProviderTemplate provider) {
        final String candidate = requested == null || requested.isBlank()
                ? provider.defaultBaseUri() : requested.strip();
        if (candidate == null || candidate.isBlank()) {
            throw invalid("请填写 AI 服务接口地址");
        }
        if (!provider.baseUriEditable() && !provider.defaultBaseUri().equals(candidate)) {
            throw invalid("已知服务商必须使用系统维护的官方接口地址");
        }
        final String normalized = endpointPolicy.normalize(candidate);
        endpointPolicy.requirePublicResolution(normalized);
        return normalized;
    }

    private void requireValid(AiValidationResult validation) {
        if (!validation.valid()) throw invalid(validation.message());
    }

    private AiIntegrationSummaryRecord requiredSummary(String integrationId) {
        final AiIntegrationSummaryRecord summary = integrationMapper.findSummary(integrationId);
        if (summary == null) throw invalid("AI 服务接入记录不存在");
        return summary;
    }

    private AiIntegrationSummaryResponse response(AiIntegrationSummaryRecord record) {
        final AiProviderCode code = providerCatalog.identify(
                record.connectionKey(), record.baseUri(), record.protocol());
        return new AiIntegrationSummaryResponse(
                record.integrationId(), record.configurationId(), code,
                providerCatalog.required(code).displayName(), record.displayName(),
                record.status(), record.protocol(), record.baseUri(), record.modelCount(),
                record.routeCount(), record.pricedModelCount(), record.billingRuleCount(),
                record.lastValidatedAt(), record.updatedAt());
    }

    private String connectionKey(AiProviderCode provider) {
        return provider.name() + "_" + UUID.randomUUID().toString()
                .replace("-", "").substring(0, 12).toUpperCase();
    }

    private BusinessException invalid(String message) {
        return new BusinessException(BusinessCode.AI_SERVICE_CONFIG_INVALID, message);
    }
}
