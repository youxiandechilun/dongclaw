package com.dongclaw.backend.module.channel.service.callback;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.module.channel.mapper.ChannelCallbackMapper;
import com.dongclaw.backend.module.channel.model.ChannelEnums;
import com.dongclaw.backend.module.channel.model.command.ChannelCommands;
import com.dongclaw.backend.module.channel.model.record.ChannelRecords;
import com.dongclaw.backend.module.channel.model.request.ClientChannelRequests;
import com.dongclaw.backend.module.channel.model.response.ChannelResponses;
import com.dongclaw.backend.module.channel.support.ChannelTokenService;
import com.dongclaw.backend.module.channel.support.ChannelGatewaySecurityService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneId;

@Service
public class ChannelBindingCallbackService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");
    private final ChannelCallbackMapper callbackMapper;
    private final ChannelGatewaySecurityService gatewaySecurityService;
    private final ChannelTokenService tokenService;
    private final PublicIdGenerator publicIdGenerator;

    public ChannelBindingCallbackService(
            ChannelCallbackMapper callbackMapper,
            ChannelGatewaySecurityService gatewaySecurityService,
            ChannelTokenService tokenService,
            PublicIdGenerator publicIdGenerator) {
        this.callbackMapper = callbackMapper;
        this.gatewaySecurityService = gatewaySecurityService;
        this.tokenService = tokenService;
        this.publicIdGenerator = publicIdGenerator;
    }

    @Transactional
    public ChannelResponses.CallbackAcknowledgement scanned(
            ClientChannelRequests.BindingScanCallback request,
            String timestamp, String signature) {
        final ChannelRecords.Configuration channel = callbackMapper.findActiveChannel(request.channelId());
        if (channel == null) {
            throw new BusinessException(BusinessCode.CHAT_CHANNEL_NOT_FOUND, "回调对应的生效渠道不存在");
        }
        gatewaySecurityService.verify(channel, timestamp, signature, canonical(request));
        final String eventHash = tokenService.sha256(
                channel.channelId() + "\n" + request.platformEventId());
        if (callbackMapper.insertEvent(new ChannelCommands.CreateEvent(
                publicIdGenerator.generate(), channel.channelId(), eventHash,
                "BINDING_SCANNED", request.occurredAt())) != 1) {
            return new ChannelResponses.CallbackAcknowledgement(true, true, "DUPLICATE_EVENT");
        }
        final OffsetDateTime now = OffsetDateTime.now(BUSINESS_ZONE);
        final ChannelRecords.BindingSession session = callbackMapper.findSessionForUpdate(
                channel.channelId(), tokenService.sha256(request.bindingToken()));
        if (session == null) {
            return failed(channel.channelId(), eventHash, "BINDING_SESSION_NOT_FOUND", now);
        }
        if (!session.expiresAt().isAfter(now)) {
            callbackMapper.expireSession(session.id(), now);
            return failed(channel.channelId(), eventHash, BusinessCode.CHAT_BINDING_QR_EXPIRED, now);
        }
        if (session.status() != ChannelEnums.BindingStatus.WAITING_SCAN) {
            return failed(channel.channelId(), eventHash,
                    BusinessCode.CHAT_BINDING_QR_ALREADY_USED, now);
        }
        final String identityHash = gatewaySecurityService.identityHash(
                channel, request.platformUserId());
        if (callbackMapper.markWaitingConfirmation(
                session.id(), session.version(), identityHash,
                maskNickname(request.nickname()), maskTail(request.accountTail()),
                normalized(request.avatarUrl()), now) != 1) {
            return failed(channel.channelId(), eventHash,
                    BusinessCode.CHAT_BINDING_QR_ALREADY_USED, now);
        }
        completeEvent(channel.channelId(), eventHash, "SUCCEEDED", "WAITING_CONFIRMATION", now);
        return new ChannelResponses.CallbackAcknowledgement(true, false, "WAITING_CONFIRMATION");
    }

    private String canonical(ClientChannelRequests.BindingScanCallback request) {
        return String.join("\n",
                request.channelId(), request.platformEventId(), request.bindingToken(),
                request.platformUserId(), request.nickname(), request.accountTail(),
                request.avatarUrl() == null ? "" : request.avatarUrl(),
                request.occurredAt().toString());
    }

    private ChannelResponses.CallbackAcknowledgement failed(
            long channelId, String eventHash, String resultCode, OffsetDateTime now) {
        completeEvent(channelId, eventHash, "FAILED", resultCode, now);
        return new ChannelResponses.CallbackAcknowledgement(false, false, resultCode);
    }

    private void completeEvent(
            long channelId, String eventHash, String status,
            String resultCode, OffsetDateTime now) {
        if (callbackMapper.completeEvent(
                channelId, eventHash, status, resultCode, now) != 1) {
            throw new IllegalStateException("渠道回调事件结果写入异常");
        }
    }

    private String maskNickname(String nickname) {
        final String value = nickname.strip();
        return value.length() <= 1 ? "*" : value.substring(0, 1) + "***";
    }

    private String maskTail(String accountTail) {
        final String value = accountTail.strip();
        return value.length() <= 4 ? "****" : "***" + value.substring(value.length() - 4);
    }

    private String normalized(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
