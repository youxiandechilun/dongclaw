package com.dongclaw.backend.module.ai.service.task.client;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.common.web.UserPrincipal;
import com.dongclaw.backend.module.ai.mapper.AiUsageMapper;
import com.dongclaw.backend.module.ai.mapper.client.ClientAiTaskMapper;
import com.dongclaw.backend.module.ai.model.request.client.ConfirmClientTaskRequest;
import com.dongclaw.backend.module.ai.model.request.client.CreateClientTaskRequest;
import com.dongclaw.backend.module.ai.model.response.client.ClientTaskResponses;
import com.dongclaw.backend.module.ai.model.task.AiTaskStatus;
import com.dongclaw.backend.module.ai.model.usage.AiCostBasis;
import com.dongclaw.backend.module.ai.support.AiEndpointPolicy;
import com.dongclaw.backend.module.assistant.model.request.custom.UpdateRoleInstructionRequest;
import com.dongclaw.backend.module.assistant.service.custom.CustomAssistantService;
import com.dongclaw.backend.module.auth.mapper.AdminAccountMapper;
import com.dongclaw.backend.module.auth.model.enums.AdminStatus;
import com.dongclaw.backend.module.auth.model.record.AdminAccountCreation;
import com.dongclaw.backend.module.auth.model.record.AdminAccountRecord;
import com.dongclaw.backend.module.conversation.model.request.message.SendMessageRequest;
import com.dongclaw.backend.module.conversation.model.request.session.CreateSessionRequest;
import com.dongclaw.backend.module.conversation.model.request.session.SessionListQuery;
import com.dongclaw.backend.module.conversation.model.session.AssistantType;
import com.dongclaw.backend.module.conversation.service.ClientMessageService;
import com.dongclaw.backend.module.conversation.service.ClientSessionService;
import com.dongclaw.backend.module.point.mapper.PointAccountMapper;
import com.dongclaw.backend.module.point.model.record.PointAccountCreation;
import com.dongclaw.backend.module.user.mapper.AdminUserMapper;
import com.dongclaw.backend.module.user.model.enums.UserStatus;
import com.dongclaw.backend.module.user.model.record.AdminUserSummaryRecord;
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
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

@SpringBootTest(properties =
        "DONGCLAW_CREDENTIAL_MASTER_KEY=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=")
@Transactional
class ClientAiTaskIntegrationTest {

    @Autowired private AdminAccountMapper adminAccountMapper;
    @Autowired private ClientAiTaskExecutionFixture executionFixture;
    @Autowired private CustomClientAiTaskFixture customFixture;
    @Autowired private AdminUserMapper adminUserMapper;
    @Autowired private PointAccountMapper pointAccountMapper;
    @Autowired private ClientSessionService sessionService;
    @Autowired private ClientMessageService messageService;
    @Autowired private ClientAiTaskService taskService;
    @Autowired private ClientAiTaskExecutionService executionService;
    @Autowired private ClientAiTaskMapper taskMapper;
    @Autowired private AiUsageMapper usageMapper;
    @Autowired private CustomAssistantService customAssistantService;

    @MockitoBean private AiEndpointPolicy endpointPolicy;

    private final PublicIdGenerator publicIdGenerator = new PublicIdGenerator();
    private final AtomicInteger providerRequestSequence = new AtomicInteger();
    private HttpServer server;

    @BeforeEach
    void startProviderServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/models", exchange -> respond(exchange, 200,
                "{\"data\":[{\"id\":\"client-task-model\"},"
                        + "{\"id\":\"client-task-fallback-model\"}]}"));
        server.createContext("/v1/chat/completions", exchange -> {
            final String body = new String(
                    exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            if (body.contains("触发供应商失败")
                    && !body.contains("触发主模型失败")) {
                respond(exchange, 503, "{\"error\":\"provider unavailable\"}");
                return;
            }
            if (body.contains("触发主模型失败")
                    && body.contains("\"model\":\"client-task-model\"")) {
                respond(exchange, 503, "{\"error\":\"primary unavailable\"}");
                return;
            }
            respond(exchange, 200,
                    "{\"id\":\"client-task-" + providerRequestSequence.incrementAndGet()
                            + "\",\"choices\":[{\"index\":0,"
                            + "\"message\":{\"role\":\"assistant\",\"content\":\"OK\"}}],"
                            + "\"usage\":{\"prompt_tokens\":23,\"completion_tokens\":7}}");
        });
        server.start();
        when(endpointPolicy.normalize(anyString()))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    @AfterEach
    void stopProviderServer() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    void shouldCreateEstimateReserveReplayAndCancelTask() {
        final AdminPrincipal administrator = createAdministrator();
        final String assistantId = executionFixture.configure(
                administrator, server.getAddress().getPort());
        final UserPrincipal user = createUserWithPoints(100);
        final var session = sessionService.create(user, new CreateSessionRequest(assistantId));
        final var message = messageService.send(user, session.sessionId(),
                new SendMessageRequest("请整理季度材料", List.of()), "task-message-key");
        final var request = new CreateClientTaskRequest(
                session.sessionId(), message.message().messageId());

        final var created = taskService.create(user, request, "task-create-key");
        assertThat(created.status()).isEqualTo(AiTaskStatus.CREATED);
        assertThat(created.reservedPoints()).isNull();
        assertThat(taskService.create(user, request, "task-create-key").taskId())
                .isEqualTo(created.taskId());
        assertBusinessCode(() -> taskService.create(user,
                        new CreateClientTaskRequest(session.sessionId(),
                                publicIdGenerator.generate()), "task-create-key"),
                BusinessCode.COMMON_IDEMPOTENCY_CONFLICT);

        final var estimate = taskService.estimate(user, created.taskId());
        assertThat(estimate.totalPoints()).isEqualTo("10");
        assertThat(estimate.currentBalance()).isEqualTo("100");
        assertThat(estimate.balanceSufficient()).isTrue();
        assertThat(estimate.confirmationRequired()).isTrue();

        final var confirmed = taskService.confirm(user, created.taskId(),
                new ConfirmClientTaskRequest("10"), "task-confirm-key");
        assertThat(confirmed.status()).isEqualTo(AiTaskStatus.POINTS_RESERVED);
        assertThat(confirmed.reservedPoints()).isEqualTo("10");
        assertThat(pointAccountMapper.findByUserId(user.userId()))
                .satisfies(account -> {
                    assertThat(account.availablePoints()).isEqualTo(90);
                    assertThat(account.frozenPoints()).isEqualTo(10);
                });
        assertThat(taskService.confirm(user, created.taskId(),
                new ConfirmClientTaskRequest("10"), "task-confirm-key").status())
                .isEqualTo(AiTaskStatus.POINTS_RESERVED);
        assertBusinessCode(() -> taskService.confirm(user, created.taskId(),
                        new ConfirmClientTaskRequest("10"), "different-confirm-key"),
                BusinessCode.COMMON_IDEMPOTENCY_CONFLICT);
        assertThat(taskService.running(user)).singleElement()
                .satisfies(item -> assertThat(item.taskId()).isEqualTo(created.taskId()));

        final var executionMessage = messageService.send(user, session.sessionId(),
                new SendMessageRequest("请执行真实供应商测试", List.of()), "execution-message-key");
        assertBusinessCode(() -> taskService.create(user,
                        new CreateClientTaskRequest(
                                session.sessionId(), executionMessage.message().messageId()),
                        "execution-task-key"),
                BusinessCode.AI_TASK_STATUS_CONFLICT);
        taskService.interruptSession(user, session.sessionId());
        final var executionTask = taskService.create(user,
                new CreateClientTaskRequest(
                        session.sessionId(), executionMessage.message().messageId()),
                "execution-task-key");
        taskService.confirm(user, executionTask.taskId(),
                new ConfirmClientTaskRequest("10"), "execution-confirm-key");
        executionService.execute(user, executionTask.taskId());
        assertThat(taskService.detail(user, executionTask.taskId()))
                .satisfies(detail -> {
                    assertThat(detail.status()).isEqualTo(AiTaskStatus.SETTLED);
                    assertThat(detail.settledPoints()).isEqualTo("4");
                    assertThat(detail.releasedPoints()).isEqualTo("6");
                    assertThat(detail.steps()).singleElement().satisfies(step -> {
                        assertThat(step.label()).isEqualTo("生成内容");
                        assertThat(step.state()).isEqualTo(
                                ClientTaskResponses.StepState.SUCCEEDED);
                        assertThat(step.progressPercent()).isNull();
                    });
                });
        assertThat(messageService.page(user, session.sessionId(),
                new com.dongclaw.backend.module.conversation.model.request.message.MessagePageQuery(
                        null, 20)).items())
                .anySatisfy(item -> {
                    assertThat(item.role()).isEqualTo(
                            com.dongclaw.backend.module.conversation.model.message.ChatMessageRole.ASSISTANT);
                    assertThat(item.content()).isEqualTo("OK");
                    assertThat(item.taskId()).isEqualTo(executionTask.taskId());
                });
        final long successfulTaskInternalId = taskMapper.findByUserAndPublicId(
                user.userId(), executionTask.taskId()).id();
        assertThat(usageMapper.findByTaskId(successfulTaskInternalId)).singleElement()
                .satisfies(usage -> {
                    assertThat(usage.costBasis()).isEqualTo(AiCostBasis.ESTIMATED);
                    assertThat(usage.costMinor()).isEqualTo(37);
                    assertThat(usage.currency()).isEqualTo("CNY");
                    assertThat(usage.priceVersionId()).isNotNull();
                });

        final var cancelled = taskService.detail(user, created.taskId());
        assertThat(cancelled.status()).isEqualTo(AiTaskStatus.CANCELLED);
        assertThat(cancelled.releasedPoints()).isEqualTo("10");
        assertThat(taskService.running(user)).isEmpty();
        assertThat(pointAccountMapper.findByUserId(user.userId()))
                .satisfies(account -> {
                    assertThat(account.availablePoints()).isEqualTo(96);
                    assertThat(account.frozenPoints()).isZero();
                });

        final var failedMessage = messageService.send(user, session.sessionId(),
                new SendMessageRequest("触发供应商失败", List.of()), "failed-message-key");
        final var failedTask = taskService.create(user,
                new CreateClientTaskRequest(
                        session.sessionId(), failedMessage.message().messageId()),
                "failed-task-key");
        taskService.confirm(user, failedTask.taskId(),
                new ConfirmClientTaskRequest("10"), "failed-confirm-key");
        executionService.execute(user, failedTask.taskId());
        assertThat(taskService.detail(user, failedTask.taskId()))
                .satisfies(detail -> {
                    assertThat(detail.status()).isEqualTo(AiTaskStatus.SETTLED);
                    assertThat(detail.settledPoints()).isEqualTo("2");
                    assertThat(detail.releasedPoints()).isEqualTo("8");
                    assertThat(detail.failureReason()).isEqualTo("AI 服务文本生成请求被拒绝");
                    assertThat(detail.steps()).hasSize(2).allSatisfy(step ->
                            assertThat(step.state()).isEqualTo(
                                    ClientTaskResponses.StepState.FAILED));
                });
        final long failedTaskInternalId = taskMapper.findByUserAndPublicId(
                user.userId(), failedTask.taskId()).id();
        assertThat(usageMapper.findByTaskId(failedTaskInternalId))
                .hasSize(2).allSatisfy(usage -> assertThat(usage.succeeded()).isFalse());
        assertThat(messageService.page(user, session.sessionId(),
                new com.dongclaw.backend.module.conversation.model.request.message.MessagePageQuery(
                        null, 50)).items())
                .anySatisfy(item -> {
                    assertThat(item.role()).isEqualTo(
                            com.dongclaw.backend.module.conversation.model.message.ChatMessageRole.ASSISTANT);
                    assertThat(item.taskId()).isEqualTo(failedTask.taskId());
                    assertThat(item.content()).contains("请求记录已保留");
                });
        assertThat(pointAccountMapper.findByUserId(user.userId()))
                .satisfies(account -> {
                    assertThat(account.availablePoints()).isEqualTo(94);
                    assertThat(account.frozenPoints()).isZero();
                });
        final var retry = taskService.retry(user, failedTask.taskId(), "failed-retry-key");
        assertThat(retry.status()).isEqualTo(AiTaskStatus.CREATED);
        assertThat(retry.taskId()).isNotEqualTo(failedTask.taskId());
        assertThat(taskService.retry(user, failedTask.taskId(), "failed-retry-key").taskId())
                .isEqualTo(retry.taskId());
        taskService.interruptSession(user, session.sessionId());
        assertThat(taskService.detail(user, retry.taskId()).status())
                .isEqualTo(AiTaskStatus.CANCELLED);

        final var fallbackMessage = messageService.send(user, session.sessionId(),
                new SendMessageRequest("触发主模型失败", List.of()), "fallback-message-key");
        final var fallbackTask = taskService.create(user,
                new CreateClientTaskRequest(
                        session.sessionId(), fallbackMessage.message().messageId()),
                "fallback-task-key");
        taskService.confirm(user, fallbackTask.taskId(),
                new ConfirmClientTaskRequest("10"), "fallback-confirm-key");
        executionService.execute(user, fallbackTask.taskId());
        assertThat(taskService.detail(user, fallbackTask.taskId())).satisfies(detail -> {
            assertThat(detail.status()).isEqualTo(AiTaskStatus.SETTLED);
            assertThat(detail.steps()).extracting(ClientTaskResponses.Step::state)
                    .containsExactly(ClientTaskResponses.StepState.FAILED,
                            ClientTaskResponses.StepState.SUCCEEDED);
        });
        final long fallbackTaskInternalId = taskMapper.findByUserAndPublicId(
                user.userId(), fallbackTask.taskId()).id();
        assertThat(usageMapper.findByTaskId(fallbackTaskInternalId)).satisfiesExactly(
                usage -> {
                    assertThat(usage.modelName()).isEqualTo("客户端任务模型");
                    assertThat(usage.succeeded()).isFalse();
                    assertThat(usage.costBasis()).isEqualTo(AiCostBasis.UNKNOWN);
                },
                usage -> {
                    assertThat(usage.modelName()).isEqualTo("客户端任务备用模型");
                    assertThat(usage.succeeded()).isTrue();
                    assertThat(usage.costBasis()).isEqualTo(AiCostBasis.ESTIMATED);
                    assertThat(usage.costMinor()).isEqualTo(67);
                });
    }

    @Test
    void shouldExecuteCustomAssistantSessionAndKeepImmutableRoleVersion() {
        final AdminPrincipal administrator = createAdministrator();
        executionFixture.configure(administrator, server.getAddress().getPort());
        final UserPrincipal owner = createUserWithPoints(100);
        final UserPrincipal anotherUser = createUserWithPoints(0);
        final String assistantId = customFixture.create(
                administrator, owner, "CLIENT_TASK_TEXT", "CLIENT_TASK_RULE");

        assertBusinessCode(
                () -> sessionService.create(
                        anotherUser, new CreateSessionRequest(assistantId)),
                BusinessCode.CUSTOM_ASSISTANT_NOT_FOUND);
        final var session = sessionService.create(
                owner, new CreateSessionRequest(assistantId));
        assertThat(session.assistantKind()).isEqualTo(AssistantType.CUSTOM);
        assertThat(session.assistantName()).isEqualTo("dong自定义任务");
        assertThat(session.assistantAvatarUrl())
                .startsWith("/api/public/v1/avatar-resources/");
        assertThat(sessionService.opening(owner, session.sessionId()).greeting())
                .isEqualTo("请发送自定义任务。");
        assertThat(sessionService.detail(owner, session.sessionId()).assistantKind())
                .isEqualTo(AssistantType.CUSTOM);
        assertThat(sessionService.list(owner,
                new SessionListQuery(null, null, null, assistantId)))
                .singleElement();

        final var failedMessage = messageService.send(owner, session.sessionId(),
                new SendMessageRequest("触发供应商失败", List.of()),
                "custom-failed-message-key");
        final var failedTask = taskService.create(owner,
                new CreateClientTaskRequest(
                        session.sessionId(), failedMessage.message().messageId()),
                "custom-failed-task-key");
        final var firstRecord = taskMapper.findByUserAndPublicId(
                owner.userId(), failedTask.taskId());
        assertThat(firstRecord.assistantVersionId()).isNull();
        assertThat(firstRecord.customAssistantRoleVersionId()).isNotNull();
        assertThat(firstRecord.assistantType()).isEqualTo("CUSTOM");
        assertThat(firstRecord.assistantRoleInstruction())
                .isEqualTo("只处理当前用户的自定义任务。");
        taskService.confirm(owner, failedTask.taskId(),
                new ConfirmClientTaskRequest("10"), "custom-failed-confirm-key");
        executionService.execute(owner, failedTask.taskId());

        customAssistantService.updateRole(
                owner, assistantId, new UpdateRoleInstructionRequest(
                        "使用更新后的角色指令处理任务。", "TEXT", List.of(), "1"));
        final var nextMessage = messageService.send(owner, session.sessionId(),
                new SendMessageRequest("请处理更新后的任务", List.of()),
                "custom-next-message-key");
        final var nextTask = taskService.create(owner,
                new CreateClientTaskRequest(
                        session.sessionId(), nextMessage.message().messageId()),
                "custom-next-task-key");
        final var nextRecord = taskMapper.findByUserAndPublicId(
                owner.userId(), nextTask.taskId());
        assertThat(nextRecord.customAssistantRoleVersionId())
                .isNotEqualTo(firstRecord.customAssistantRoleVersionId());
        assertThat(nextRecord.assistantRoleInstruction())
                .isEqualTo("使用更新后的角色指令处理任务。");
        assertThat(taskMapper.findByUserAndPublicId(
                owner.userId(), failedTask.taskId()).assistantRoleInstruction())
                .isEqualTo("只处理当前用户的自定义任务。");

        final var retry = taskService.retry(
                owner, failedTask.taskId(), "custom-failed-retry-key");
        final var retryRecord = taskMapper.findByUserAndPublicId(
                owner.userId(), retry.taskId());
        assertThat(retryRecord.assistantType()).isEqualTo("CUSTOM");
        assertThat(retryRecord.assistantVersionId()).isNull();
        assertThat(retryRecord.customAssistantRoleVersionId())
                .isEqualTo(firstRecord.customAssistantRoleVersionId());
        assertThat(retryRecord.assistantRoleInstruction())
                .isEqualTo("只处理当前用户的自定义任务。");
    }

    private AdminPrincipal createAdministrator() {
        final String publicId = publicIdGenerator.generate();
        final String username = "client-task-test-" + publicId;
        assertThat(adminAccountMapper.insert(new AdminAccountCreation(
                publicId, username, "$2a$12$client.task.integration.hash",
                "客户端任务测试管理员", AdminStatus.ACTIVE))).isEqualTo(1);
        final AdminAccountRecord account = adminAccountMapper.findByUsername(username);
        return new AdminPrincipal(account.id(), 0, account.publicId(), account.displayName(),
                "client-task-admin-token", OffsetDateTime.now().plusHours(1));
    }

    private UserPrincipal createUserWithPoints(long points) {
        final String publicId = publicIdGenerator.generate();
        assertThat(adminUserMapper.insert(new UserCreation(
                publicId, "client-task-" + publicId + "@example.test", null,
                "$2a$12$client.task.user.hash", UserStatus.ACTIVE))).isEqualTo(1);
        final AdminUserSummaryRecord user = adminUserMapper.findSummaryByPublicId(publicId);
        assertThat(pointAccountMapper.insert(new PointAccountCreation(user.id(), points, 0)))
                .isEqualTo(1);
        return new UserPrincipal(user.id(), 0, publicId, publicIdGenerator.generate(),
                OffsetDateTime.now().plusHours(1));
    }

    private void assertBusinessCode(Runnable action, String code) {
        assertThatThrownBy(action::run).isInstanceOfSatisfying(
                BusinessException.class,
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
