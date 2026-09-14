package com.dongclaw.backend.module.channel.service;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.common.web.UserPrincipal;
import com.dongclaw.backend.module.auth.mapper.AdminAccountMapper;
import com.dongclaw.backend.module.auth.model.enums.AdminStatus;
import com.dongclaw.backend.module.auth.model.record.AdminAccountCreation;
import com.dongclaw.backend.module.auth.model.record.AdminAccountRecord;
import com.dongclaw.backend.module.channel.model.ChannelEnums;
import com.dongclaw.backend.module.channel.model.request.AdminChannelRequests;
import com.dongclaw.backend.module.channel.model.request.ClientChannelRequests;
import com.dongclaw.backend.module.channel.provider.ChatChannelGatewayClient;
import com.dongclaw.backend.module.channel.provider.model.ChannelGatewayResponses;
import com.dongclaw.backend.module.channel.service.admin.AdminChannelQueryService;
import com.dongclaw.backend.module.channel.service.admin.AdminChannelBindingService;
import com.dongclaw.backend.module.channel.service.admin.AdminChannelService;
import com.dongclaw.backend.module.channel.service.callback.ChannelBindingCallbackService;
import com.dongclaw.backend.module.channel.service.client.ClientChannelBindingService;
import com.dongclaw.backend.module.channel.service.client.ClientPresenceService;
import com.dongclaw.backend.module.channel.service.task.ChannelTaskService;
import com.dongclaw.backend.module.channel.support.ChannelTokenService;
import com.dongclaw.backend.module.security.model.enums.SecurityCredentialPurpose;
import com.dongclaw.backend.module.security.model.request.SecurityCredentialCreateRequest;
import com.dongclaw.backend.module.security.service.SecurityCredentialService;
import com.dongclaw.backend.module.user.mapper.DeviceBindingMapper;
import com.dongclaw.backend.module.user.model.enums.DeviceBindingStatus;
import com.dongclaw.backend.module.user.model.enums.DeviceStatus;
import com.dongclaw.backend.module.user.model.enums.UserStatus;
import com.dongclaw.backend.module.user.model.record.DeviceBindingCreation;
import com.dongclaw.backend.module.user.model.record.UsbDeviceCreation;
import com.dongclaw.backend.module.userauth.mapper.UserAccountMapper;
import com.dongclaw.backend.module.userauth.model.account.PhoneUserCreation;
import com.dongclaw.backend.module.userauth.model.account.UserAuthenticationRecord;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.HexFormat;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

@SpringBootTest(properties =
        "DONGCLAW_CREDENTIAL_MASTER_KEY=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=")
@Transactional
class ChatChannelIntegrationTest {

    private static final String CHANNEL_SECRET = "channel-integration-secret";

    @Autowired private AdminChannelService adminService;
    @Autowired private AdminChannelQueryService adminQueryService;
    @Autowired private AdminChannelBindingService adminBindingService;
    @Autowired private ClientChannelBindingService bindingService;
    @Autowired private ClientPresenceService presenceService;
    @Autowired private ChannelBindingCallbackService callbackService;
    @Autowired private ChannelTaskService taskService;
    @Autowired private ChannelTokenService tokenService;
    @Autowired private SecurityCredentialService credentialService;
    @Autowired private AdminAccountMapper adminAccountMapper;
    @Autowired private UserAccountMapper userAccountMapper;
    @Autowired private DeviceBindingMapper deviceBindingMapper;

    @MockitoBean private ChatChannelGatewayClient gatewayClient;

    private final PublicIdGenerator publicIdGenerator = new PublicIdGenerator();

    @Test
    void shouldValidatePublishBindAndMaintainClientPresence() throws Exception {
        final AdminPrincipal administrator = createAdministrator();
        final String credentialId = credentialService.create(
                new SecurityCredentialCreateRequest(
                        SecurityCredentialPurpose.CHAT_CHANNEL_SECRET,
                        CHANNEL_SECRET, OffsetDateTime.now().plusDays(30)),
                administrator, "127.0.0.81").credentialId();
        final AdminChannelRequests.Save save = new AdminChannelRequests.Save(
                ChannelEnums.PlatformKey.FEISHU, "飞书", ChannelEnums.Environment.SANDBOX,
                "https://assets.example.test/feishu.png", "cli_app_id", credentialId,
                "https://gateway.example.test", "/callbacks/feishu",
                true, false, 120,
                List.of(new AdminChannelRequests.Permission(
                        "DIRECT_MESSAGE", "收发私聊消息")));
        final var draft = adminService.create(save, administrator, "127.0.0.81");
        assertThat(draft.status()).isEqualTo(ChannelEnums.ConfigurationStatus.DRAFT);
        assertThat(adminService.update(
                draft.configurationId(), save, administrator, "127.0.0.81").version())
                .isEqualTo("1");
        when(gatewayClient.validate(anyString(), any(char[].class), any()))
                .thenReturn(new ChannelGatewayResponses.Validation(
                        true, true, true, true, "OK"));
        final var validated = adminService.validate(
                draft.configurationId(), administrator, "127.0.0.81");
        assertThat(validated.status()).isEqualTo(ChannelEnums.ConfigurationStatus.READY_TO_PUBLISH);
        final var active = adminService.publish(
                draft.configurationId(), administrator, "127.0.0.81");
        assertThat(active.status()).isEqualTo(ChannelEnums.ConfigurationStatus.ACTIVE);
        assertThat(adminQueryService.page(new PageQuery(1, 20, null, null)).items())
                .singleElement().satisfies(item -> {
                    assertThat(item.platform()).isEqualTo(ChannelEnums.PlatformKey.FEISHU);
                    assertThat(item.messagePermissions()).containsExactly("DIRECT_MESSAGE");
                });

        final UserPrincipal user = createUser();
        final String deviceId = createActiveDeviceBinding(user);
        final var presence = presenceService.connect(user,
                new ClientChannelRequests.Presence(deviceId, "0.1.0", true));
        assertThat(bindingService.overview(user).clientOnline()).isTrue();

        final String idempotencyKey = "channel-binding-key";
        final var qr = bindingService.create(user,
                new ClientChannelRequests.CreateBinding(active.channelId()), idempotencyKey);
        assertThat(bindingService.create(user,
                new ClientChannelRequests.CreateBinding(active.channelId()), idempotencyKey)
                .bindingSessionId()).isEqualTo(qr.bindingSessionId());
        final String bindingToken = tokenService.bindingToken(
                user.userId(), qr.bindingSessionId(), idempotencyKey);
        final String timestamp = Long.toString(System.currentTimeMillis() / 1000);
        final ClientChannelRequests.BindingScanCallback callback =
                new ClientChannelRequests.BindingScanCallback(
                        active.channelId(), "event-001", bindingToken,
                        "platform-user-raw-value", "测试用户", "99887766", null,
                        OffsetDateTime.now());
        final String signature = sign(timestamp, callback);
        assertThat(callbackService.scanned(callback, timestamp, signature))
                .satisfies(result -> {
                    assertThat(result.accepted()).isTrue();
                    assertThat(result.duplicate()).isFalse();
                });
        assertThat(callbackService.scanned(callback, timestamp, signature).duplicate()).isTrue();
        assertThat(bindingService.poll(user, qr.bindingSessionId()))
                .satisfies(poll -> {
                    assertThat(poll.state()).isEqualTo(
                            ChannelEnums.BindingStatus.WAITING_CONFIRMATION);
                    assertThat(poll.payload().maskedNickname()).doesNotContain("测试用户");
                    assertThat(poll.payload().maskedAccountTail()).endsWith("7766");
                });
        bindingService.confirm(user, qr.bindingSessionId(),
                new ClientChannelRequests.ConfirmBinding(qr.bindingSessionId(), true));
        assertThat(bindingService.overview(user).channels())
                .singleElement().satisfies(channel -> {
                    assertThat(channel.bound()).isTrue();
                    assertThat(channel.maskedIdentity()).doesNotContain("测试用户");
                });
        assertThat(adminBindingService.page(new PageQuery(1, 20, null, null)).items())
                .singleElement().satisfies(binding -> {
                    assertThat(binding.userId()).isEqualTo(user.userPublicId());
                    assertThat(binding.platform()).isEqualTo(ChannelEnums.PlatformKey.FEISHU);
                });

        final String taskTimestamp = Long.toString(System.currentTimeMillis() / 1000);
        final ClientChannelRequests.TaskPreflight taskRequest =
                new ClientChannelRequests.TaskPreflight(
                        active.channelId(), "task-event-001", "platform-user-raw-value",
                        ChannelEnums.TaskSourceType.TEXT, "a".repeat(64), null,
                        OffsetDateTime.now());
        final String taskSignature = sign(taskTimestamp, String.join("\n",
                taskRequest.channelId(), taskRequest.platformEventId(),
                taskRequest.platformUserId(), taskRequest.sourceType().name(),
                taskRequest.contentSha256(), "", taskRequest.occurredAt().toString()));
        final var dispatch = taskService.preflight(
                taskRequest, taskTimestamp, taskSignature);
        assertThat(dispatch.presenceSessionId()).isEqualTo(presence.presenceSessionId());
        assertThat(taskService.preflight(taskRequest, taskTimestamp, taskSignature).duplicate())
                .isTrue();
        assertThat(taskService.update(user, dispatch.taskId(),
                new ClientChannelRequests.TaskUpdate(
                        ChannelEnums.TaskStatus.ACCEPTED, null, 2L, null, null, null)).status())
                .isEqualTo(ChannelEnums.TaskStatus.ACCEPTED);
        assertThat(taskService.update(user, dispatch.taskId(),
                new ClientChannelRequests.TaskUpdate(
                        ChannelEnums.TaskStatus.RUNNING, null, 2L, null, null, null)).status())
                .isEqualTo(ChannelEnums.TaskStatus.RUNNING);
        assertThat(taskService.update(user, dispatch.taskId(),
                new ClientChannelRequests.TaskUpdate(
                        ChannelEnums.TaskStatus.SUCCEEDED, null, 2L, 2L, 1500L, null)))
                .satisfies(task -> {
                    assertThat(task.status()).isEqualTo(ChannelEnums.TaskStatus.SUCCEEDED);
                    assertThat(task.settledPoints()).isEqualTo("2");
                    assertThat(task.contentSha256()).isEqualTo("a".repeat(64));
                });
        assertThat(taskService.page(new PageQuery(1, 20, null, null)).items())
                .singleElement();
        final var heartbeat = presenceService.heartbeat(
                user, presence.presenceSessionId(), presence.connectionToken(),
                new ClientChannelRequests.PresenceHeartbeat(true));
        assertThat(heartbeat.expiresAt()).isAfter(presence.expiresAt());
        presenceService.disconnect(
                user, presence.presenceSessionId(), presence.connectionToken());
        assertThat(bindingService.overview(user).clientOnline()).isFalse();
        final ClientChannelRequests.TaskPreflight offlineRequest =
                new ClientChannelRequests.TaskPreflight(
                        active.channelId(), "task-event-offline", "platform-user-raw-value",
                        ChannelEnums.TaskSourceType.TEXT, "b".repeat(64), null,
                        OffsetDateTime.now());
        final String offlineTimestamp = Long.toString(System.currentTimeMillis() / 1000);
        final String offlineSignature = sign(offlineTimestamp, String.join("\n",
                offlineRequest.channelId(), offlineRequest.platformEventId(),
                offlineRequest.platformUserId(), offlineRequest.sourceType().name(),
                offlineRequest.contentSha256(), "", offlineRequest.occurredAt().toString()));
        assertThatThrownBy(() -> taskService.preflight(
                offlineRequest, offlineTimestamp, offlineSignature))
                .isInstanceOfSatisfying(BusinessException.class,
                        exception -> assertThat(exception.code())
                                .isEqualTo(BusinessCode.CHAT_CLIENT_OFFLINE));
        bindingService.unbind(user, active.channelId());
        assertThat(bindingService.overview(user).channels())
                .singleElement().satisfies(channel -> assertThat(channel.bound()).isFalse());
    }

    private AdminPrincipal createAdministrator() {
        final String publicId = publicIdGenerator.generate();
        final String username = "channel-test-" + publicId;
        assertThat(adminAccountMapper.insert(new AdminAccountCreation(
                publicId, username, "$2a$12$channel.integration.hash",
                "渠道集成测试管理员", AdminStatus.ACTIVE))).isEqualTo(1);
        final AdminAccountRecord account = adminAccountMapper.findByUsername(username);
        return new AdminPrincipal(
                account.id(), 0, account.publicId(), account.displayName(),
                "channel-admin-token", OffsetDateTime.now().plusHours(1));
    }

    private UserPrincipal createUser() {
        final String publicId = publicIdGenerator.generate();
        final String phone = "14" + publicId.substring(0, 24);
        assertThat(userAccountMapper.insertPhoneUser(new PhoneUserCreation(
                publicId, phone, UserStatus.ACTIVE))).isEqualTo(1);
        final UserAuthenticationRecord user = userAccountMapper.findByPhone(phone);
        return new UserPrincipal(
                user.id(), 0, user.publicId(), publicIdGenerator.generate(),
                OffsetDateTime.now().plusHours(1));
    }

    private String createActiveDeviceBinding(UserPrincipal user) {
        final String devicePublicId = publicIdGenerator.generate();
        assertThat(deviceBindingMapper.insertDevice(new UsbDeviceCreation(
                devicePublicId, "CHANNEL-DEVICE-001",
                tokenService.sha256("channel-device-hardware"),
                "CHANNEL-TEST", DeviceStatus.ACTIVE))).isEqualTo(1);
        final Long deviceId = deviceBindingMapper.findDeviceIdByPublicId(devicePublicId);
        assertThat(deviceId).isNotNull();
        assertThat(deviceBindingMapper.insertBinding(new DeviceBindingCreation(
                publicIdGenerator.generate(), user.userId(), deviceId,
                DeviceBindingStatus.ACTIVE))).isEqualTo(1);
        return devicePublicId;
    }

    private String sign(
            String timestamp, ClientChannelRequests.BindingScanCallback request) throws Exception {
        final String canonical = String.join("\n",
                request.channelId(), request.platformEventId(), request.bindingToken(),
                request.platformUserId(), request.nickname(), request.accountTail(), "",
                request.occurredAt().toString());
        return sign(timestamp, canonical);
    }

    private String sign(String timestamp, String canonical) throws Exception {
        final Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(
                CHANNEL_SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return HexFormat.of().formatHex(mac.doFinal(
                (timestamp + "\n" + canonical).getBytes(StandardCharsets.UTF_8)));
    }
}
