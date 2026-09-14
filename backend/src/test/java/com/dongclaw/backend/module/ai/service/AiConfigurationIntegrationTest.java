package com.dongclaw.backend.module.ai.service;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.module.ai.model.connection.AiConfigurationStatus;
import com.dongclaw.backend.module.ai.model.connection.AiConnectionProtocol;
import com.dongclaw.backend.module.ai.model.request.connection.AiConnectionCreateRequest;
import com.dongclaw.backend.module.ai.model.request.billing.PointBillingRuleCreateRequest;
import com.dongclaw.backend.module.ai.model.request.model.AiModelCreateRequest;
import com.dongclaw.backend.module.ai.model.request.route.AiSceneRouteCreateRequest;
import com.dongclaw.backend.module.ai.model.request.task.AiTaskPointRefundRequest;
import com.dongclaw.backend.module.ai.model.response.connection.AiConnectionResponse;
import com.dongclaw.backend.module.ai.model.response.model.AiModelResponse;
import com.dongclaw.backend.module.ai.model.response.route.AiSceneRouteResponse;
import com.dongclaw.backend.module.ai.model.route.AiSceneCapability;
import com.dongclaw.backend.module.ai.model.task.AiTaskCreation;
import com.dongclaw.backend.module.ai.model.task.AiTaskRecord;
import com.dongclaw.backend.module.ai.model.task.AiTaskStatus;
import com.dongclaw.backend.module.ai.mapper.AiTaskMapper;
import com.dongclaw.backend.module.ai.mapper.AiUsageMapper;
import com.dongclaw.backend.module.ai.model.monitoring.AiCostGroupBy;
import com.dongclaw.backend.module.ai.model.request.monitoring.AiCostStatisticsQuery;
import com.dongclaw.backend.module.ai.model.request.task.AiTaskPageQuery;
import com.dongclaw.backend.module.ai.model.request.usage.AiUsagePageQuery;
import com.dongclaw.backend.module.ai.model.usage.AiCostBasis;
import com.dongclaw.backend.module.ai.model.usage.AiUsageCreation;
import com.dongclaw.backend.module.ai.service.billing.PointBillingRuleService;
import com.dongclaw.backend.module.ai.service.connection.AiConnectionService;
import com.dongclaw.backend.module.ai.service.model.AiModelService;
import com.dongclaw.backend.module.ai.service.monitoring.AiConnectionSynchronizationService;
import com.dongclaw.backend.module.ai.service.monitoring.AiMonitoringService;
import com.dongclaw.backend.module.ai.service.route.AiSceneRouteService;
import com.dongclaw.backend.module.ai.service.task.AiTaskService;
import com.dongclaw.backend.module.ai.service.usage.AiUsageService;
import com.dongclaw.backend.module.ai.support.AiEndpointPolicy;
import com.dongclaw.backend.module.auth.mapper.AdminAccountMapper;
import com.dongclaw.backend.module.auth.model.enums.AdminStatus;
import com.dongclaw.backend.module.auth.model.record.AdminAccountCreation;
import com.dongclaw.backend.module.auth.model.record.AdminAccountRecord;
import com.dongclaw.backend.module.security.model.enums.SecurityCredentialPurpose;
import com.dongclaw.backend.module.security.model.request.SecurityCredentialCreateRequest;
import com.dongclaw.backend.module.security.service.SecurityCredentialService;
import com.dongclaw.backend.module.point.mapper.PointAccountMapper;
import com.dongclaw.backend.module.point.model.record.PointAccountCreation;
import com.dongclaw.backend.module.user.mapper.AdminUserMapper;
import com.dongclaw.backend.module.user.mapper.DeviceBindingMapper;
import com.dongclaw.backend.module.user.model.enums.DeviceStatus;
import com.dongclaw.backend.module.user.model.enums.UserStatus;
import com.dongclaw.backend.module.user.model.record.AdminUserSummaryRecord;
import com.dongclaw.backend.module.user.model.record.UsbDeviceCreation;
import com.dongclaw.backend.module.user.model.record.UserCreation;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.groups.Tuple.tuple;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

@SpringBootTest(properties =
        "DONGCLAW_CREDENTIAL_MASTER_KEY=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=")
@Transactional
class AiConfigurationIntegrationTest {

    @Autowired
    private AdminAccountMapper adminAccountMapper;
    @Autowired
    private SecurityCredentialService credentialService;
    @Autowired
    private AiConnectionService connectionService;
    @Autowired
    private AiModelService modelService;
    @Autowired
    private AiSceneRouteService routeService;
    @Autowired
    private PointBillingRuleService billingRuleService;
    @Autowired
    private AiTaskMapper taskMapper;
    @Autowired
    private AiTaskService taskService;
    @Autowired
    private AiUsageMapper usageMapper;
    @Autowired
    private AiUsageService usageService;
    @Autowired
    private AiMonitoringService monitoringService;
    @Autowired
    private AiConnectionSynchronizationService synchronizationService;
    @Autowired
    private AdminUserMapper adminUserMapper;
    @Autowired
    private DeviceBindingMapper deviceBindingMapper;
    @Autowired
    private PointAccountMapper pointAccountMapper;

    @MockitoBean
    private AiEndpointPolicy endpointPolicy;

    private final PublicIdGenerator publicIdGenerator = new PublicIdGenerator();
    private HttpServer server;

    @BeforeEach
    void startProviderServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/models", exchange -> respond(exchange, 200,
                "{\"data\":[{\"id\":\"model-a\"}]}"));
        server.createContext("/v1/chat/completions", exchange -> respond(exchange, 200,
                "{\"id\":\"chat-test\",\"choices\":[{\"index\":0,\"message\":{" +
                        "\"role\":\"assistant\",\"content\":\"OK\"}}]}"));
        server.start();
        when(endpointPolicy.normalize(anyString())).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @AfterEach
    void stopProviderServer() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    void shouldValidatePublishAndReplaceConnectionBoundModelVersions() {
        final AdminPrincipal principal = createAdministrator();
        final String credentialId = createApiKey(principal);
        final AiConnectionResponse connection = createConnection(
                "AI_TEST_PRIMARY", credentialId, principal);

        assertThat(connection.status()).isEqualTo(AiConfigurationStatus.DRAFT);
        assertBusinessCode(
                () -> connectionService.publish(connection.configurationId(), principal, "127.0.0.51"),
                BusinessCode.AI_SERVICE_CONFIG_INVALID);

        final AiConnectionResponse validatedConnection = connectionService.validate(
                connection.configurationId(), principal, "127.0.0.51");
        assertThat(validatedConnection.status()).isEqualTo(AiConfigurationStatus.READY_TO_PUBLISH);
        final AiConnectionResponse activeConnection = connectionService.publish(
                connection.configurationId(), principal, "127.0.0.51");
        assertThat(activeConnection.status()).isEqualTo(AiConfigurationStatus.ACTIVE);
        assertBusinessCode(
                () -> synchronizationService.synchronize(activeConnection.connectionId()),
                BusinessCode.AI_SERVICE_SYNCHRONIZATION_UNSUPPORTED);

        final AiModelResponse first = createModel(
                "AI_TEXT_PRIMARY", activeConnection.configurationId(), principal);
        assertBusinessCode(
                () -> modelService.enable(first.modelId(), principal, "127.0.0.51"),
                BusinessCode.AI_MODEL_STATUS_CONFLICT);
        final AiModelResponse firstActive = modelService.enable(
                modelService.validate(first.modelId(), principal, "127.0.0.51").modelId(),
                principal, "127.0.0.51");
        assertThat(firstActive.status()).isEqualTo(AiConfigurationStatus.ACTIVE);
        assertThat(firstActive.modelVersion()).isEqualTo("1");

        assertBusinessCode(
                () -> routeService.create(new AiSceneRouteCreateRequest(
                                "GENERAL_TEXT", AiSceneCapability.TEXT_GENERATION,
                                firstActive.modelId(), firstActive.modelId(), 1, 120),
                        principal, "127.0.0.51"),
                BusinessCode.AI_SCENE_ROUTE_INVALID);
        final AiSceneRouteResponse firstRoute = routeService.publish(
                routeService.create(new AiSceneRouteCreateRequest(
                                "GENERAL_TEXT", AiSceneCapability.TEXT_GENERATION,
                                firstActive.modelId(), null, 1, 120),
                        principal, "127.0.0.51").routeId(),
                principal, "127.0.0.51");
        assertThat(firstRoute.status()).isEqualTo(AiConfigurationStatus.ACTIVE);
        assertBusinessCode(
                () -> modelService.disable(firstActive.modelId(), principal, "127.0.0.51"),
                BusinessCode.AI_SERVICE_CAPABILITY_REQUIRED);

        final AiModelResponse second = createModel(
                "AI_TEXT_PRIMARY", activeConnection.configurationId(), principal);
        final AiModelResponse secondActive = modelService.enable(
                modelService.validate(second.modelId(), principal, "127.0.0.51").modelId(),
                principal, "127.0.0.51");

        assertThat(secondActive.status()).isEqualTo(AiConfigurationStatus.ACTIVE);
        assertThat(secondActive.modelVersion()).isEqualTo("2");
        assertThat(modelService.detail(first.modelId()).status())
                .isEqualTo(AiConfigurationStatus.DISABLED);

        final AiSceneRouteResponse secondRoute = routeService.publish(
                routeService.create(new AiSceneRouteCreateRequest(
                                "GENERAL_TEXT", AiSceneCapability.TEXT_GENERATION,
                                secondActive.modelId(), null, 2, 180),
                        principal, "127.0.0.51").routeId(),
                principal, "127.0.0.51");
        assertThat(secondRoute.routeVersion()).isEqualTo("2");
        assertThat(secondRoute.status()).isEqualTo(AiConfigurationStatus.ACTIVE);
        assertThat(routeService.detail(firstRoute.routeId()).status())
                .isEqualTo(AiConfigurationStatus.DISABLED);

        final var billingRule = billingRuleService.publish(
                billingRuleService.create(new PointBillingRuleCreateRequest(
                                "TEXT_STANDARD", "文本标准积分规则", "GENERAL_TEXT", "10", "2",
                                "1000", "500", null, null, "10", "2"),
                        principal, "127.0.0.51").ruleId(),
                principal, "127.0.0.51");
        final String userPublicId = publicIdGenerator.generate();
        assertThat(adminUserMapper.insert(new UserCreation(
                userPublicId, "ai-task-" + userPublicId + "@example.test", null,
                "$2a$12$ai.task.integration.hash", UserStatus.ACTIVE))).isEqualTo(1);
        final AdminUserSummaryRecord user = adminUserMapper.findSummaryByPublicId(userPublicId);
        final String devicePublicId = publicIdGenerator.generate();
        assertThat(deviceBindingMapper.insertDevice(new UsbDeviceCreation(
                devicePublicId, "AI-TEST", "a".repeat(64), "TEST", DeviceStatus.ACTIVE)))
                .isEqualTo(1);
        final long deviceId = deviceBindingMapper.findDeviceIdByPublicId(devicePublicId);
        assertThat(pointAccountMapper.insert(new PointAccountCreation(user.id(), 100, 0)))
                .isEqualTo(1);
        final String taskPublicId = publicIdGenerator.generate();
        final var modelRecord = modelService.requiredByPublicId(secondActive.modelId());
        assertThat(taskMapper.insert(new AiTaskCreation(
                taskPublicId, user.id(), deviceId, null, null, "UNASSIGNED", null, null,
                "TEXT", "TEXT", AiTaskStatus.FAILED, 10,
                modelRecord.connectionVersionId(), modelRecord.id(),
                routeService.requiredActiveBySceneCode("GENERAL_TEXT").id(),
                billingRuleService.requiredActiveByRuleKey("TEXT_STANDARD").id(),
                "1.0.0", null, "ai-task-integration"))).isEqualTo(1);
        final AiTaskRecord failed = taskMapper.findByPublicId(taskPublicId);
        assertThat(taskMapper.settle(failed.id(), failed.version(), 10,
                "PROVIDER_FAILED", "上游调用失败", OffsetDateTime.now())).isEqualTo(1);
        final OffsetDateTime usageTime = OffsetDateTime.now();
        insertUsage(failed, modelRecord.id(), modelRecord.connectionVersionId(),
                AiCostBasis.ACTUAL, 100L, "USD", true, usageTime, "actual-usd");
        insertUsage(failed, modelRecord.id(), modelRecord.connectionVersionId(),
                AiCostBasis.ACTUAL, 200L, "CNY", true, usageTime, "actual-cny");
        insertUsage(failed, modelRecord.id(), modelRecord.connectionVersionId(),
                AiCostBasis.ESTIMATED, 50L, "USD", true, usageTime, "estimated-usd");
        insertUsage(failed, modelRecord.id(), modelRecord.connectionVersionId(),
                AiCostBasis.UNKNOWN, null, null, false, usageTime, "unknown");

        assertThat(taskService.page(new AiTaskPageQuery(
                1, 20, null, "TEXT", taskPublicId)).items()).hasSize(1);
        assertThat(usageService.page(new AiUsagePageQuery(
                1, 20, taskPublicId, secondActive.modelId(), null, null)).items())
                .hasSize(4);
        final var costs = monitoringService.costStatistics(new AiCostStatisticsQuery(
                usageTime.minusMinutes(1), usageTime.plusMinutes(1), AiCostGroupBy.COST_BASIS));
        assertThat(costs.items()).hasSize(4);
        assertThat(costs.items()).filteredOn(item -> item.costBasis() == AiCostBasis.UNKNOWN)
                .singleElement().satisfies(item -> {
                    assertThat(item.costMinor()).isNull();
                    assertThat(item.currency()).isNull();
                });
        final var summary = monitoringService.summary();
        assertThat(summary.actualCosts24h()).extracting("currency", "costMinor")
                .containsExactlyInAnyOrder(tuple("CNY", "200"), tuple("USD", "100"));
        assertThat(summary.estimatedCosts24h()).extracting("currency", "costMinor")
                .contains(tuple("USD", "50"));
        assertThat(Long.parseLong(summary.unknownCostRecordCount24h())).isGreaterThanOrEqualTo(1);
        assertThat(summary.errorRateBasisPoints24h()).isBetween(1, 10_000);

        final var retry = taskService.retry(
                taskPublicId, "retry-key", principal, "127.0.0.51");
        assertThat(retry.retryOfTaskId()).isEqualTo(taskPublicId);
        assertThat(taskService.retry(taskPublicId, "retry-key", principal, "127.0.0.51").taskId())
                .isEqualTo(retry.taskId());
        final var refund = taskService.refundPoints(
                taskPublicId, new AiTaskPointRefundRequest("5", "任务失败人工返还"),
                "refund-key", principal, "127.0.0.51");
        assertThat(refund.points()).isEqualTo("5");
        assertThat(taskService.refundPoints(
                taskPublicId, new AiTaskPointRefundRequest("5", "任务失败人工返还"),
                "refund-key", principal, "127.0.0.51").refundId())
                .isEqualTo(refund.refundId());
        assertThat(pointAccountMapper.findByUserIdForUpdate(user.id()).availablePoints())
                .isEqualTo(105);
    }

    @Test
    void shouldRejectModelBoundToUnpublishedConnection() {
        final AdminPrincipal principal = createAdministrator();
        final AiConnectionResponse draft = createConnection(
                "AI_TEST_DRAFT", createApiKey(principal), principal);

        assertBusinessCode(
                () -> createModel("AI_TEXT_DRAFT", draft.configurationId(), principal),
                BusinessCode.AI_SERVICE_UNAVAILABLE);
    }

    private String createApiKey(AdminPrincipal principal) {
        return credentialService.create(
                new SecurityCredentialCreateRequest(
                        SecurityCredentialPurpose.AI_SERVICE_API_KEY,
                        "integration-ai-provider-key",
                        OffsetDateTime.now().plusDays(7)),
                principal,
                "127.0.0.51").credentialId();
    }

    private AiConnectionResponse createConnection(
            String connectionKey,
            String credentialId,
            AdminPrincipal principal) {
        return connectionService.create(
                new AiConnectionCreateRequest(
                        connectionKey,
                        "AI 集成测试连接",
                        AiConnectionProtocol.OPENAI_COMPATIBLE,
                        "http://127.0.0.1:" + server.getAddress().getPort() + "/v1/",
                        credentialId,
                        "model-a",
                        2_000,
                        2,
                        null,
                        null),
                principal,
                "127.0.0.51");
    }

    private AiModelResponse createModel(
            String modelKey,
            String connectionConfigurationId,
            AdminPrincipal principal) {
        return modelService.create(
                new AiModelCreateRequest(
                        modelKey,
                        connectionConfigurationId,
                        "文本模型",
                        "model-a",
                        true,
                        false,
                        false,
                        false,
                        false,
                        8_192L,
                        2_048L),
                principal,
                "127.0.0.51");
    }

    private void insertUsage(
            AiTaskRecord task,
            long modelId,
            long connectionVersionId,
            AiCostBasis basis,
            Long costMinor,
            String currency,
            boolean succeeded,
            OffsetDateTime occurredAt,
            String suffix) {
        assertThat(usageMapper.insert(new AiUsageCreation(
                publicIdGenerator.generate(), task.id(), null, connectionVersionId, modelId,
                null, "provider-" + suffix + '-' + task.publicId(), null,
                100L, 50L, 0, 0L, basis, costMinor, currency, 20L,
                succeeded, succeeded ? "PROVIDER_SUCCESS" : "PROVIDER_UNKNOWN",
                occurredAt))).isEqualTo(1);
    }

    private AdminPrincipal createAdministrator() {
        final String publicId = publicIdGenerator.generate();
        final String username = "ai-config-test-" + publicId;
        assertThat(adminAccountMapper.insert(new AdminAccountCreation(
                publicId,
                username,
                "$2a$12$ai.configuration.integration.hash",
                "AI 配置集成测试管理员",
                AdminStatus.ACTIVE))).isEqualTo(1);
        final AdminAccountRecord account = adminAccountMapper.findByUsername(username);
        return new AdminPrincipal(
                account.id(),
                0,
                account.publicId(),
                account.displayName(),
                "ai-integration-access-token",
                OffsetDateTime.now().plusHours(1));
    }

    private void assertBusinessCode(Runnable action, String code) {
        assertThatThrownBy(action::run)
                .isInstanceOfSatisfying(BusinessException.class,
                        exception -> assertThat(exception.code()).isEqualTo(code));
    }

    private void respond(HttpExchange exchange, int status, String body) throws IOException {
        try (exchange) {
            final byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, bytes.length);
            exchange.getResponseBody().write(bytes);
        }
    }
}
