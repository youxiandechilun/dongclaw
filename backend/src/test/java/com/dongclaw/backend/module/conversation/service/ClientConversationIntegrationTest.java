package com.dongclaw.backend.module.conversation.service;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.common.web.UserPrincipal;
import com.dongclaw.backend.module.ai.model.billing.PointBillingRuleRecord;
import com.dongclaw.backend.module.ai.model.route.AiSceneRouteRecord;
import com.dongclaw.backend.module.ai.service.billing.PointBillingRuleService;
import com.dongclaw.backend.module.ai.service.route.AiSceneRouteService;
import com.dongclaw.backend.module.assistant.model.request.official.OfficialAssistantCreateRequest;
import com.dongclaw.backend.module.assistant.service.official.OfficialAssistantService;
import com.dongclaw.backend.module.auth.mapper.AdminAccountMapper;
import com.dongclaw.backend.module.auth.model.enums.AdminStatus;
import com.dongclaw.backend.module.auth.model.record.AdminAccountCreation;
import com.dongclaw.backend.module.auth.model.record.AdminAccountRecord;
import com.dongclaw.backend.module.conversation.model.request.message.MessagePageQuery;
import com.dongclaw.backend.module.conversation.model.request.message.MessageContentAcknowledgementRequest;
import com.dongclaw.backend.module.conversation.model.request.message.SendMessageRequest;
import com.dongclaw.backend.module.conversation.model.request.session.CreateSessionRequest;
import com.dongclaw.backend.module.conversation.model.request.session.SessionListQuery;
import com.dongclaw.backend.module.conversation.model.request.session.SessionListScope;
import com.dongclaw.backend.module.conversation.model.request.session.SessionSearchQuery;
import com.dongclaw.backend.module.conversation.model.response.session.AssistantSessionGroupResponse;
import com.dongclaw.backend.module.conversation.mapper.ChatMessageMapper;
import com.dongclaw.backend.module.conversation.service.context.ClientSessionContextService;
import com.dongclaw.backend.module.user.model.enums.UserStatus;
import com.dongclaw.backend.module.userauth.mapper.UserAccountMapper;
import com.dongclaw.backend.module.userauth.model.account.PhoneUserCreation;
import com.dongclaw.backend.module.userauth.model.account.UserAuthenticationRecord;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@SpringBootTest
@Transactional
class ClientConversationIntegrationTest {

    @Autowired
    private ClientSessionService sessionService;
    @Autowired
    private ClientMessageService messageService;
    @Autowired
    private ChatMessageMapper messageMapper;
    @Autowired
    private OfficialAssistantService assistantService;
    @Autowired
    private AdminAccountMapper adminAccountMapper;
    @Autowired
    private UserAccountMapper userAccountMapper;
    @Autowired
    private ClientSessionContextService contextService;

    @MockitoBean
    private AiSceneRouteService routeService;
    @MockitoBean
    private PointBillingRuleService billingRuleService;

    private final PublicIdGenerator publicIdGenerator = new PublicIdGenerator();

    @Test
    void shouldManageOwnedSessionsAndIdempotentCursorMessages() {
        stubExecutionConfiguration();
        final String assistantId = createActiveAssistant();
        final UserPrincipal owner = createUser();
        final UserPrincipal anotherUser = createUser();

        final var created = sessionService.create(
                owner, new CreateSessionRequest(assistantId));
        assertThat(created.assistantName()).isEqualTo("dong会话测试");
        assertThat(created.title()).isEqualTo("dong会话测试 会话");
        assertThat(sessionService.opening(owner, created.sessionId()).greeting())
                .isEqualTo("请发送需要处理的内容。");

        final var renamed = sessionService.rename(
                owner, created.sessionId(), "季度材料整理");
        assertThat(renamed.title()).isEqualTo("季度材料整理");
        assertThat(sessionService.search(owner, new SessionSearchQuery("季度材料"))
                .sessions()).singleElement().satisfies(item ->
                assertThat(item.sessionId()).isEqualTo(created.sessionId()));
        assertThat(sessionService.search(owner, new SessionSearchQuery("会话测试")))
                .satisfies(result -> {
                    assertThat(result.assistants()).singleElement().satisfies(assistant ->
                            assertThat(assistant.assistantId()).isEqualTo(assistantId));
                    assertThat(result.sessions()).singleElement();
                });
        assertThat(sessionService.search(anotherUser, new SessionSearchQuery("季度材料"))
                .sessions()).isEmpty();
        assertThat(sessionService.pin(owner, created.sessionId(), true).pinned()).isTrue();

        final var grouped = sessionService.list(owner,
                new SessionListQuery(true, null, null, null));
        assertThat(grouped).singleElement().isInstanceOfSatisfying(
                AssistantSessionGroupResponse.class,
                group -> assertThat(group.sessions()).singleElement()
                        .satisfies(item -> assertThat(item.sessionId())
                                .isEqualTo(created.sessionId())));
        assertThat(sessionService.list(owner,
                new SessionListQuery(null, SessionListScope.RECENT, 5, null)))
                .singleElement();
        assertThat(sessionService.list(owner,
                new SessionListQuery(null, null, null, assistantId)))
                .singleElement();

        final var first = messageService.send(owner, created.sessionId(),
                new SendMessageRequest("第一条消息", List.of()), "message-key-1");
        assertThat(first.message().content()).isEqualTo("第一条消息");
        assertThat(sessionService.detail(owner, created.sessionId()).title())
                .isEqualTo("季度材料整理");
        assertThat(first.message().contentAvailable()).isTrue();
        assertThat(first.message().contentSha256()).hasSize(64);
        assertThat(first.message().contentExpiresAt()).isAfter(first.message().createdAt());
        assertThat(first.pendingTaskId()).isNull();
        assertThat(first.estimatedPoints()).isNull();
        assertThat(messageService.send(owner, created.sessionId(),
                new SendMessageRequest("第一条消息", List.of()), "message-key-1")
                .message().messageId()).isEqualTo(first.message().messageId());
        assertBusinessCode(() -> messageService.send(owner, created.sessionId(),
                        new SendMessageRequest("不同消息", List.of()), "message-key-1"),
                BusinessCode.COMMON_IDEMPOTENCY_CONFLICT);

        final var second = messageService.send(owner, created.sessionId(),
                new SendMessageRequest("第二条消息", List.of()), "message-key-2");
        final var third = messageService.send(owner, created.sessionId(),
                new SendMessageRequest("第三条消息", List.of()), "message-key-3");
        final var latestPage = messageService.page(
                owner, created.sessionId(), new MessagePageQuery(null, 2));
        assertThat(latestPage.items()).extracting(item -> item.messageId())
                .containsExactly(second.message().messageId(), third.message().messageId());
        assertThat(latestPage.hasMore()).isTrue();
        assertThat(latestPage.nextCursor()).isEqualTo(second.message().messageId());
        final var olderPage = messageService.page(owner, created.sessionId(),
                new MessagePageQuery(latestPage.nextCursor(), 2));
        assertThat(olderPage.items()).singleElement()
                .satisfies(item -> assertThat(item.messageId())
                        .isEqualTo(first.message().messageId()));
        assertThat(olderPage.hasMore()).isFalse();
        assertThat(olderPage.nextCursor()).isNull();

        final var withMaterial = messageService.send(owner, created.sessionId(),
                new SendMessageRequest("携带材料", List.of(
                        "123e4567-e89b-42d3-a456-426614174000")),
                "message-key-material");
        assertThat(withMaterial.message().content()).isEqualTo("携带材料");
        assertBusinessCode(() -> sessionService.detail(anotherUser, created.sessionId()),
                BusinessCode.SESSION_NOT_FOUND);

        final var acknowledgement = new MessageContentAcknowledgementRequest(List.of(
                new MessageContentAcknowledgementRequest.Item(
                        first.message().messageId(), first.message().contentSha256())));
        assertThat(messageService.acknowledgeContents(
                owner, created.sessionId(), acknowledgement).acknowledgedCount()).isEqualTo(1);
        assertThat(messageService.acknowledgeContents(
                owner, created.sessionId(), acknowledgement).acknowledgedCount()).isEqualTo(1);
        assertThat(messageService.page(owner, created.sessionId(),
                new MessagePageQuery(null, 20)).items())
                .filteredOn(item -> item.messageId().equals(first.message().messageId()))
                .singleElement().satisfies(item -> {
                    assertThat(item.content()).isNull();
                    assertThat(item.contentAvailable()).isFalse();
                });
        assertThat(messageMapper.clearExpiredContent(
                OffsetDateTime.now().plusHours(25))).isGreaterThanOrEqualTo(3);
        assertThat(messageService.page(owner, created.sessionId(),
                new MessagePageQuery(null, 20)).items())
                .allSatisfy(item -> assertThat(item.contentAvailable()).isFalse());

        sessionService.delete(owner, created.sessionId());
        assertBusinessCode(() -> sessionService.detail(owner, created.sessionId()),
                BusinessCode.SESSION_NOT_FOUND);
    }

    @Test
    void shouldNameNewSessionFromFirstUserMessageOnly() {
        stubExecutionConfiguration();
        final String assistantId = createActiveAssistant();
        final UserPrincipal owner = createUser();
        final var created = sessionService.create(owner, new CreateSessionRequest(assistantId));

        messageService.send(owner, created.sessionId(),
                new SendMessageRequest(
                        "  请帮我\n整理   这份😀季度项目复盘报告，并输出行动计划与负责人安排以及风险清单和下周推进建议  ",
                        List.of()), "auto-title-key-1");

        assertThat(sessionService.detail(owner, created.sessionId()).title())
                .isEqualTo("请帮我 整理 这份😀季度项目复盘报告，并输出行动计划与负责人安排以及风险清单和下");
        messageService.send(owner, created.sessionId(),
                new SendMessageRequest("第二条消息不能覆盖标题", List.of()), "auto-title-key-2");
        assertThat(sessionService.detail(owner, created.sessionId()).title())
                .isEqualTo("请帮我 整理 这份😀季度项目复盘报告，并输出行动计划与负责人安排以及风险清单和下");
    }

    @Test
    void shouldReportAndCompactRealSessionContext() {
        stubExecutionConfiguration();
        final String assistantId = createActiveAssistant();
        final UserPrincipal owner = createUser();
        final var session = sessionService.create(owner, new CreateSessionRequest(assistantId));
        for (int index = 1; index <= 8; index++) {
            messageService.send(owner, session.sessionId(),
                    new SendMessageRequest("第" + index + "条上下文消息：季度项目资料", List.of()),
                    "context-message-key-" + index);
        }

        final var before = contextService.status(owner.userId(), session.sessionId());
        assertThat(before.limitUnits()).isEqualTo(200_000);
        assertThat(before.usedUnits()).isPositive();
        assertThat(before.compactionAvailable()).isTrue();

        final var compacted = contextService.compact(owner.userId(), session.sessionId());
        assertThat(compacted.lastCompactedAt()).isNotNull();
        assertThat(compacted.remainingUnits()).isPositive();
        assertThat(contextService.prompt(owner.userId(), session.sessionId()))
                .contains("较早内容的压缩摘要", "第1条上下文消息", "第8条上下文消息");
    }

    private String createActiveAssistant() {
        final AdminPrincipal administrator = createAdministrator();
        final String code = "CONV_" + publicIdGenerator.generate();
        final var draft = assistantService.create(new OfficialAssistantCreateRequest(
                        code, "dong会话测试", "处理集成测试会话", "只处理测试请求。",
                        "请发送需要处理的内容。", "GENERAL_TEXT", "TEXT_STANDARD",
                        "https://assets.example.test/assistants/conversation.png", 1, 20),
                administrator, "127.0.0.71");
        return assistantService.publish(
                draft.assistantId(), administrator, "127.0.0.71").assistantId();
    }

    private void stubExecutionConfiguration() {
        final AiSceneRouteRecord route = mock(AiSceneRouteRecord.class);
        final PointBillingRuleRecord rule = mock(PointBillingRuleRecord.class);
        when(route.sceneCode()).thenReturn("GENERAL_TEXT");
        when(rule.sceneCode()).thenReturn("GENERAL_TEXT");
        when(routeService.requiredActiveBySceneCode("GENERAL_TEXT")).thenReturn(route);
        when(billingRuleService.requiredActiveByRuleKey("TEXT_STANDARD")).thenReturn(rule);
    }

    private AdminPrincipal createAdministrator() {
        final String publicId = publicIdGenerator.generate();
        final String username = "conversation-test-" + publicId;
        assertThat(adminAccountMapper.insert(new AdminAccountCreation(
                publicId, username, "$2a$12$conversation.integration.hash",
                "会话集成测试管理员", AdminStatus.ACTIVE))).isEqualTo(1);
        final AdminAccountRecord account = adminAccountMapper.findByUsername(username);
        return new AdminPrincipal(
                account.id(), 0, account.publicId(), account.displayName(),
                "conversation-test-admin-token", OffsetDateTime.now().plusHours(1));
    }

    private UserPrincipal createUser() {
        final String publicId = publicIdGenerator.generate();
        final String phone = "139" + String.format("%08d",
                Math.floorMod(publicId.hashCode(), 100_000_000));
        assertThat(userAccountMapper.insertPhoneUser(new PhoneUserCreation(
                publicId, phone, UserStatus.ACTIVE))).isEqualTo(1);
        final UserAuthenticationRecord user = userAccountMapper.findByPhone(phone);
        return new UserPrincipal(
                user.id(), 0, user.publicId(), publicIdGenerator.generate(),
                OffsetDateTime.now().plusHours(1));
    }

    private void assertBusinessCode(Runnable action, String expectedCode) {
        assertThatThrownBy(action::run)
                .isInstanceOfSatisfying(BusinessException.class,
                        exception -> assertThat(exception.code()).isEqualTo(expectedCode));
    }
}
