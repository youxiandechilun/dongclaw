package com.dongclaw.backend.module.ai.service.task.client;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.common.web.UserPrincipal;
import com.dongclaw.backend.module.ai.model.request.client.ConfirmClientTaskRequest;
import com.dongclaw.backend.module.ai.model.request.client.CreateClientTaskRequest;
import com.dongclaw.backend.module.ai.model.task.AiTaskStatus;
import com.dongclaw.backend.module.auth.mapper.AdminAccountMapper;
import com.dongclaw.backend.module.auth.model.enums.AdminStatus;
import com.dongclaw.backend.module.auth.model.record.AdminAccountCreation;
import com.dongclaw.backend.module.auth.model.record.AdminAccountRecord;
import com.dongclaw.backend.module.conversation.model.request.message.SendMessageRequest;
import com.dongclaw.backend.module.conversation.model.request.session.CreateSessionRequest;
import com.dongclaw.backend.module.conversation.service.ClientMessageService;
import com.dongclaw.backend.module.conversation.service.ClientSessionService;
import com.dongclaw.backend.module.local.mapper.ClientLocalActionMapper;
import com.dongclaw.backend.module.local.model.ClientLocalActions;
import com.dongclaw.backend.module.local.service.ClientLocalActionService;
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
class ClientLocalWorkspaceTaskIntegrationTest {

    @Autowired private AdminAccountMapper adminAccountMapper;
    @Autowired private AdminUserMapper adminUserMapper;
    @Autowired private PointAccountMapper pointAccountMapper;
    @Autowired private ClientSessionService sessionService;
    @Autowired private ClientMessageService messageService;
    @Autowired private ClientAiTaskService taskService;
    @Autowired private ClientAiTaskExecutionService executionService;
    @Autowired private ClientLocalActionService localActionService;
    @Autowired private ClientLocalActionMapper localActionMapper;
    @Autowired private ClientAiTaskExecutionFixture executionFixture;

    @MockitoBean private com.dongclaw.backend.module.ai.support.AiEndpointPolicy endpointPolicy;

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
            final String request = new String(
                    exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            final String content = request.contains("本地只读动作已经执行")
                    && request.contains("只输出严格 JSON")
                    ? "{\"sheets\":[{\"name\":\"账号凭证\",\"rows\":["
                    + "[\"文件/文件夹名称\",\"类型\",\"完整路径\"],"
                    + "[\"凭证.txt\",\"文件\",\"E:\\\\同于野\\\\账号凭证\\\\凭证.txt\"]]}]}"
                    : request.contains("本地只读动作已经执行")
                    ? "本地动作已按真实结果完成"
                    : request.contains("直接输出完整的 Markdown 成果正文")
                    ? "# 工作报告\n\n这是完整的真实报告正文。"
                    : request.contains("调研国内中转站现状")
                    ? "国内中转站正在向自动化、区域集约和绿色运输方向发展。"
                    : "{\"reply\":\"完成后回复\",\"actions\":["
                    + "{\"type\":\"LIST_DIRECTORY\","
                    + "\"path\":\"E:\\\\同于野\\\\账号凭证\"}]}";
            respond(exchange, 200, completionResponse(content));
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
    void shouldPersistValidateAndCompleteLocalActionBatch() {
        final String assistantId = executionFixture.configure(
                createAdministrator(), server.getAddress().getPort());
        final UserPrincipal owner = createUser(100);
        final UserPrincipal anotherUser = createUser(0);
        final var session = sessionService.create(
                owner, new CreateSessionRequest(assistantId));
        final var message = messageService.send(
                owner, session.sessionId(),
                new SendMessageRequest("查看 E:\\同于野\\账号凭证 目录", List.of()),
                "local-message-key");
        final var created = taskService.create(owner, new CreateClientTaskRequest(
                        session.sessionId(), message.message().messageId(), true),
                "local-task-key");
        taskService.confirm(owner, created.taskId(),
                new ConfirmClientTaskRequest("10"), "local-confirm-key");

        executionService.execute(owner, created.taskId());

        assertThat(taskService.detail(owner, created.taskId()).status())
                .isEqualTo(AiTaskStatus.WAITING_LOCAL);
        final ClientLocalActions.Batch batch = localActionService.batch(
                owner, created.taskId());
        assertThat(batch.sessionId()).isEqualTo(session.sessionId());
        assertThat(batch.actions()).satisfiesExactly(
                action -> {
                    assertThat(action.type()).isEqualTo(ClientLocalActions.Type.LIST_DIRECTORY);
                    assertThat(action.path()).isEqualTo("E:\\同于野\\账号凭证");
                    assertThat(action.arguments()).isEmpty();
                });
        assertBusinessCode(() -> localActionService.batch(anotherUser, created.taskId()),
                BusinessCode.AI_TASK_NOT_FOUND);

        final ClientLocalActions.Result first = successful(batch.actions().getFirst());
        assertBusinessCode(() -> localActionService.accept(owner, created.taskId(),
                        new ClientLocalActions.CompleteRequest(
                                publicIdGenerator.generate(), List.of(first))),
                BusinessCode.AI_TASK_STATUS_CONFLICT);
        assertBusinessCode(() -> localActionService.accept(owner, created.taskId(),
                        new ClientLocalActions.CompleteRequest(
                                batch.batchId(), List.of(first, first))),
                BusinessCode.COMMON_VALIDATION_FAILED);

        final List<ClientLocalActions.Result> results = batch.actions().stream()
                .map(this::successful).toList();
        executionService.completeLocal(owner, created.taskId(),
                new ClientLocalActions.CompleteRequest(batch.batchId(), results));

        assertThat(taskService.detail(owner, created.taskId())).satisfies(detail -> {
            assertThat(detail.status()).isEqualTo(AiTaskStatus.SETTLED);
            assertThat(detail.failureReason()).isNull();
        });
        assertThat(localActionMapper.findBatch(owner.userId(), created.taskId()).status())
                .isEqualTo("SUCCEEDED");
        assertBusinessCode(() -> localActionService.batch(owner, created.taskId()),
                BusinessCode.AI_TASK_STATUS_CONFLICT);
    }

    @Test
    void shouldReadDirectoryThenCreateNamedSpreadsheetOnUsbDrive() {
        final String assistantId = executionFixture.configure(
                createAdministrator(), server.getAddress().getPort());
        final UserPrincipal owner = createUser(100);
        final var session = sessionService.create(owner, new CreateSessionRequest(assistantId));
        final var message = messageService.send(owner, session.sessionId(),
                new SendMessageRequest("E:\\同于野\\账号凭证 看一下目录，不要修改，"
                        + "给我创建一个 Excel 表格", List.of()), "directory-sheet-message-key");
        final var task = taskService.create(owner, new CreateClientTaskRequest(
                session.sessionId(), message.message().messageId(), true),
                "directory-sheet-task-key");
        taskService.confirm(owner, task.taskId(),
                new ConfirmClientTaskRequest("10"), "directory-sheet-confirm-key");

        executionService.execute(owner, task.taskId());
        final ClientLocalActions.Batch readBatch = localActionService.batch(owner, task.taskId());
        assertThat(readBatch.actions()).singleElement().satisfies(action -> {
            assertThat(action.type()).isEqualTo(ClientLocalActions.Type.LIST_DIRECTORY);
            assertThat(action.path()).isEqualTo("E:\\同于野\\账号凭证");
        });

        final ClientLocalActions.Result directoryResult = new ClientLocalActions.Result(
                readBatch.actions().getFirst().actionId(), true, 0,
                "[{\"name\":\"凭证.txt\",\"type\":\"FILE\","
                        + "\"fullPath\":\"E:\\\\同于野\\\\账号凭证\\\\凭证.txt\"}]",
                null, null);
        executionService.completeLocal(owner, task.taskId(),
                new ClientLocalActions.CompleteRequest(readBatch.batchId(),
                        List.of(directoryResult)));

        assertThat(taskService.detail(owner, task.taskId()).status())
                .isEqualTo(AiTaskStatus.WAITING_LOCAL);
        final ClientLocalActions.Batch artifactBatch = localActionService.batch(owner, task.taskId());
        assertThat(artifactBatch.batchId()).isNotEqualTo(readBatch.batchId());
        assertThat(artifactBatch.actions()).singleElement().satisfies(action -> {
            assertThat(action.type()).isEqualTo(ClientLocalActions.Type.CREATE_ARTIFACT);
            assertThat(action.path()).isEqualTo("账号凭证.xlsx");
            assertThat(action.content()).contains("凭证.txt");
        });

        executionService.completeLocal(owner, task.taskId(),
                new ClientLocalActions.CompleteRequest(artifactBatch.batchId(),
                        artifactBatch.actions().stream().map(this::successful).toList()));
        assertThat(taskService.detail(owner, task.taskId()).status())
                .isEqualTo(AiTaskStatus.SETTLED);
    }

    @Test
    void shouldStreamNormalResearchWithoutExposingWorkspaceProtocol() {
        final String assistantId = executionFixture.configure(
                createAdministrator(), server.getAddress().getPort());
        final UserPrincipal owner = createUser(100);
        final var session = sessionService.create(
                owner, new CreateSessionRequest(assistantId));
        final var message = messageService.send(owner, session.sessionId(),
                new SendMessageRequest("帮我调研国内中转站现状", List.of()),
                "research-message-key");
        final var task = taskService.create(owner, new CreateClientTaskRequest(
                        session.sessionId(), message.message().messageId(), true),
                "research-task-key");
        taskService.confirm(owner, task.taskId(),
                new ConfirmClientTaskRequest("10"), "research-confirm-key");

        executionService.execute(owner, task.taskId());

        assertThat(taskService.detail(owner, task.taskId())).satisfies(detail -> {
            assertThat(detail.status()).isEqualTo(AiTaskStatus.SETTLED);
            assertThat(detail.streamingText()).contains("国内中转站正在向自动化");
            assertThat(detail.streamingText()).doesNotContain("actions", "CREATE_ARTIFACT");
            assertThat(detail.steps()).singleElement().satisfies(step ->
                    assertThat(step.label()).isEqualTo("生成内容"));
        });
        assertThat(localActionMapper.findBatch(owner.userId(), task.taskId())).isNull();
    }

    @Test
    void shouldQueueWordArtifactWithoutDisplayingDocumentBodyAsChatStream() {
        final String assistantId = executionFixture.configure(
                createAdministrator(), server.getAddress().getPort());
        final UserPrincipal owner = createUser(100);
        final var session = sessionService.create(
                owner, new CreateSessionRequest(assistantId));
        final var message = messageService.send(owner, session.sessionId(),
                new SendMessageRequest("给我做一个工作报告的 Word 文档", List.of()),
                "word-message-key");
        final var task = taskService.create(owner, new CreateClientTaskRequest(
                session.sessionId(), message.message().messageId(), true),
                "word-task-key");
        taskService.confirm(owner, task.taskId(),
                new ConfirmClientTaskRequest("10"), "word-confirm-key");

        executionService.execute(owner, task.taskId());

        assertThat(taskService.detail(owner, task.taskId())).satisfies(detail -> {
            assertThat(detail.status()).isEqualTo(AiTaskStatus.WAITING_LOCAL);
            assertThat(detail.streamingText()).isBlank();
            assertThat(detail.steps()).first().satisfies(step ->
                    assertThat(step.label()).isEqualTo("编写成果文件内容"));
        });
        final ClientLocalActions.Batch batch = localActionService.batch(owner, task.taskId());
        assertThat(batch.actions())
                .singleElement().satisfies(action -> {
                    assertThat(action.type()).isEqualTo(ClientLocalActions.Type.CREATE_ARTIFACT);
                    assertThat(action.path()).isEqualTo("工作报告.docx");
                    assertThat(action.content()).contains("完整的真实报告正文");
                });
        final int providerCallsBeforeCompletion = providerRequestSequence.get();

        executionService.completeLocal(owner, task.taskId(),
                new ClientLocalActions.CompleteRequest(batch.batchId(),
                        batch.actions().stream().map(this::successful).toList()));

        assertThat(taskService.detail(owner, task.taskId())).satisfies(detail -> {
            assertThat(detail.status()).isEqualTo(AiTaskStatus.SETTLED);
            assertThat(detail.failureReason()).isNull();
        });
        assertThat(providerRequestSequence).hasValue(providerCallsBeforeCompletion);
        assertThat(localActionMapper.findBatch(owner.userId(), task.taskId()).status())
                .isEqualTo("SUCCEEDED");
    }

    private ClientLocalActions.Result successful(ClientLocalActions.Action action) {
        return new ClientLocalActions.Result(
                action.actionId(), true, 0, "真实输出", null, null);
    }

    private AdminPrincipal createAdministrator() {
        final String publicId = publicIdGenerator.generate();
        final String username = "local-task-test-" + publicId;
        assertThat(adminAccountMapper.insert(new AdminAccountCreation(
                publicId, username, "$2a$12$local.task.integration.hash",
                "本地任务测试管理员", AdminStatus.ACTIVE))).isEqualTo(1);
        final AdminAccountRecord account = adminAccountMapper.findByUsername(username);
        return new AdminPrincipal(account.id(), 0, account.publicId(), account.displayName(),
                "local-task-admin-token", OffsetDateTime.now().plusHours(1));
    }

    private UserPrincipal createUser(long points) {
        final String publicId = publicIdGenerator.generate();
        assertThat(adminUserMapper.insert(new UserCreation(
                publicId, "local-task-" + publicId + "@example.test", null,
                "$2a$12$local.task.user.hash", UserStatus.ACTIVE))).isEqualTo(1);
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

    private String completionResponse(String content) {
        final String escaped = content.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\r", "\\r")
                .replace("\n", "\\n");
        return "{\"id\":\"local-task-provider-" + providerRequestSequence.incrementAndGet()
                + "\",\"choices\":[{\"index\":0,"
                + "\"message\":{\"role\":\"assistant\",\"content\":\"" + escaped
                + "\"}}],\"usage\":{\"prompt_tokens\":23,\"completion_tokens\":7}}";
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
