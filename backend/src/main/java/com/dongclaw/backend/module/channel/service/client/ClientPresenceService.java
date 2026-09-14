package com.dongclaw.backend.module.channel.service.client;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.UserPrincipal;
import com.dongclaw.backend.module.channel.mapper.ClientChannelMapper;
import com.dongclaw.backend.module.channel.model.command.ChannelCommands;
import com.dongclaw.backend.module.channel.model.record.ChannelRecords;
import com.dongclaw.backend.module.channel.model.request.ClientChannelRequests;
import com.dongclaw.backend.module.channel.model.response.ChannelResponses;
import com.dongclaw.backend.module.channel.support.ChannelTokenService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneId;

@Service
public class ClientPresenceService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");
    private static final int PRESENCE_SECONDS = 90;

    private final ClientChannelMapper channelMapper;
    private final ChannelTokenService tokenService;
    private final PublicIdGenerator publicIdGenerator;

    public ClientPresenceService(
            ClientChannelMapper channelMapper,
            ChannelTokenService tokenService,
            PublicIdGenerator publicIdGenerator) {
        this.channelMapper = channelMapper;
        this.tokenService = tokenService;
        this.publicIdGenerator = publicIdGenerator;
    }

    @Transactional
    public ChannelResponses.Presence connect(
            UserPrincipal principal, ClientChannelRequests.Presence request) {
        final Long deviceId = channelMapper.findActiveDeviceId(
                principal.userId(), request.deviceId());
        if (deviceId == null) {
            throw new BusinessException(
                    BusinessCode.DEVICE_BINDING_NOT_FOUND, "当前用户没有该 U 盘的有效授权");
        }
        final OffsetDateTime now = OffsetDateTime.now(BUSINESS_ZONE);
        channelMapper.disconnectOnline(principal.userId(), now);
        final String sessionId = publicIdGenerator.generate();
        final String token = tokenService.randomToken();
        final OffsetDateTime expiresAt = now.plusSeconds(PRESENCE_SECONDS);
        final ChannelCommands.CreatePresence creation = new ChannelCommands.CreatePresence(
                sessionId, principal.userId(), deviceId, tokenService.sha256(token),
                request.clientVersion().strip(), request.selfCheckPassed(), now, expiresAt);
        if (channelMapper.insertPresence(creation) != 1) {
            throw new IllegalStateException("客户端在线会话写入异常");
        }
        return new ChannelResponses.Presence(sessionId, token, expiresAt);
    }

    @Transactional
    public ChannelResponses.Presence heartbeat(
            UserPrincipal principal, String sessionId, String connectionToken,
            ClientChannelRequests.PresenceHeartbeat request) {
        final ChannelRecords.Presence presence = required(principal.userId(), sessionId);
        final String tokenHash = tokenService.sha256(connectionToken);
        final OffsetDateTime now = OffsetDateTime.now(BUSINESS_ZONE);
        final OffsetDateTime expiresAt = now.plusSeconds(PRESENCE_SECONDS);
        if (channelMapper.heartbeat(
                presence.id(), presence.version(), tokenHash,
                request.selfCheckPassed(), now, expiresAt) != 1) {
            throw new BusinessException(BusinessCode.AUTH_INVALID_CREDENTIALS, "客户端连接令牌无效或会话已断开");
        }
        return new ChannelResponses.Presence(sessionId, connectionToken, expiresAt);
    }

    @Transactional
    public void disconnect(
            UserPrincipal principal, String sessionId, String connectionToken) {
        final ChannelRecords.Presence presence = required(principal.userId(), sessionId);
        if (channelMapper.disconnectPresence(
                presence.id(), presence.version(), tokenService.sha256(connectionToken),
                OffsetDateTime.now(BUSINESS_ZONE)) != 1) {
            throw new BusinessException(BusinessCode.AUTH_INVALID_CREDENTIALS, "客户端连接令牌无效或会话已断开");
        }
    }

    @Scheduled(fixedDelayString = "PT1M")
    @Transactional
    public void expire() {
        channelMapper.expirePresences(OffsetDateTime.now(BUSINESS_ZONE));
    }

    private ChannelRecords.Presence required(long userId, String sessionId) {
        final ChannelRecords.Presence presence = channelMapper.findPresence(userId, sessionId);
        if (presence == null) {
            throw new BusinessException(BusinessCode.COMMON_RESOURCE_NOT_FOUND, "客户端在线会话不存在");
        }
        return presence;
    }
}
