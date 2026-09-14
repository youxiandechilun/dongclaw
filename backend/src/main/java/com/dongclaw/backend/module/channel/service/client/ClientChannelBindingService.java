package com.dongclaw.backend.module.channel.service.client;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.media.QrCodeDataUriService;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.UserPrincipal;
import com.dongclaw.backend.module.channel.mapper.ClientChannelMapper;
import com.dongclaw.backend.module.channel.model.ChannelEnums;
import com.dongclaw.backend.module.channel.model.command.ChannelCommands;
import com.dongclaw.backend.module.channel.model.record.ChannelRecords;
import com.dongclaw.backend.module.channel.model.request.ClientChannelRequests;
import com.dongclaw.backend.module.channel.model.response.ChannelResponses;
import com.dongclaw.backend.module.channel.support.ChannelTokenService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;

@Service
public class ClientChannelBindingService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");
    private static final int BINDING_MINUTES = 5;
    private static final int POLL_INTERVAL_MS = 1_500;

    private final ClientChannelMapper channelMapper;
    private final ChannelTokenService tokenService;
    private final QrCodeDataUriService qrCodeService;
    private final PublicIdGenerator publicIdGenerator;

    public ClientChannelBindingService(
            ClientChannelMapper channelMapper,
            ChannelTokenService tokenService,
            QrCodeDataUriService qrCodeService,
            PublicIdGenerator publicIdGenerator) {
        this.channelMapper = channelMapper;
        this.tokenService = tokenService;
        this.qrCodeService = qrCodeService;
        this.publicIdGenerator = publicIdGenerator;
    }

    public ChannelResponses.Overview overview(UserPrincipal principal) {
        final OffsetDateTime now = OffsetDateTime.now(BUSINESS_ZONE);
        final boolean online = channelMapper.countOnline(principal.userId(), now) > 0;
        final List<ChannelResponses.ClientChannel> channels = channelMapper.listActive(principal.userId())
                .stream()
                .map(this::channelResponse)
                .toList();
        return new ChannelResponses.Overview(
                channels, online,
                online ? "云端已收到 Windows 客户端在线心跳"
                        : "尚未建立客户端在线状态上报；这不影响当前 U 盘的 license.key 授权");
    }

    @Transactional
    public ChannelResponses.BindingQr create(
            UserPrincipal principal, ClientChannelRequests.CreateBinding request,
            String idempotencyKey) {
        final ChannelRecords.Configuration channel = channelMapper.findActive(request.channelId());
        if (channel == null) {
            throw new BusinessException(BusinessCode.CHAT_CHANNEL_NOT_FOUND, "可绑定的手机聊天渠道不存在");
        }
        final String keyHash = tokenService.sha256(principal.userId() + "\n" + idempotencyKey);
        final String fingerprint = tokenService.sha256(request.channelId());
        final ChannelRecords.BindingSession existing = channelMapper.findBindingSessionByHash(
                principal.userId(), keyHash);
        if (existing != null) {
            if (!existing.requestFingerprint().equals(fingerprint)) {
                throw new BusinessException(
                        BusinessCode.COMMON_IDEMPOTENCY_CONFLICT, "同一幂等键不能用于不同渠道");
            }
            return bindingQr(channel, existing,
                    tokenService.bindingToken(principal.userId(), existing.publicId(), idempotencyKey));
        }
        final OffsetDateTime now = OffsetDateTime.now(BUSINESS_ZONE);
        final String sessionId = publicIdGenerator.generate();
        final String rawToken = tokenService.bindingToken(
                principal.userId(), sessionId, idempotencyKey);
        final ChannelCommands.CreateBindingSession creation = new ChannelCommands.CreateBindingSession(
                sessionId, principal.userId(), channel.channelId(), channel.id(),
                tokenService.sha256(rawToken), keyHash, fingerprint, now.plusMinutes(BINDING_MINUTES));
        if (channelMapper.insertBindingSession(creation) != 1) {
            final ChannelRecords.BindingSession concurrent = channelMapper.findBindingSessionByHash(
                    principal.userId(), keyHash);
            if (concurrent == null || !concurrent.requestFingerprint().equals(fingerprint)) {
                throw new BusinessException(
                        BusinessCode.COMMON_IDEMPOTENCY_CONFLICT, "绑定二维码幂等请求发生冲突");
            }
            return bindingQr(channel, concurrent,
                    tokenService.bindingToken(principal.userId(), concurrent.publicId(), idempotencyKey));
        }
        return bindingQr(channel,
                channelMapper.findBindingSession(principal.userId(), sessionId), rawToken);
    }

    @Transactional
    public ChannelResponses.BindingPoll poll(UserPrincipal principal, String sessionId) {
        ChannelRecords.BindingSession session = requiredSession(principal.userId(), sessionId);
        final OffsetDateTime now = OffsetDateTime.now(BUSINESS_ZONE);
        if (active(session.status()) && !session.expiresAt().isAfter(now)) {
            channelMapper.expireBindingSession(session.id(), session.version(), now);
            session = requiredSession(principal.userId(), sessionId);
        }
        final ChannelResponses.BindingIdentity identity =
                session.status() == ChannelEnums.BindingStatus.WAITING_CONFIRMATION
                        || session.status() == ChannelEnums.BindingStatus.BOUND
                        ? new ChannelResponses.BindingIdentity(
                                session.maskedNickname(), session.maskedAccountTail(),
                                session.platformAvatarUrl())
                        : null;
        return new ChannelResponses.BindingPoll(
                session.status(), identity, active(session.status()) ? POLL_INTERVAL_MS : null);
    }

    @Transactional
    public void confirm(
            UserPrincipal principal, String sessionId,
            ClientChannelRequests.ConfirmBinding request) {
        if (!sessionId.equals(request.bindingSessionId())) {
            throw new BusinessException(
                    BusinessCode.COMMON_VALIDATION_FAILED, "路径绑定会话编号与请求体不一致");
        }
        final ChannelRecords.BindingSession session = channelMapper.findBindingSessionForUpdate(
                principal.userId(), sessionId);
        if (session == null) {
            throw new BusinessException(
                    BusinessCode.CHAT_BINDING_SESSION_NOT_FOUND, "绑定会话不存在");
        }
        final OffsetDateTime now = OffsetDateTime.now(BUSINESS_ZONE);
        if (!session.expiresAt().isAfter(now)) {
            channelMapper.expireBindingSession(session.id(), session.version(), now);
            throw new BusinessException(BusinessCode.CHAT_BINDING_QR_EXPIRED, "绑定二维码已过期");
        }
        if (!request.confirmed()) {
            if (channelMapper.cancelBindingSession(
                    session.id(), session.version(), now) != 1) {
                throw alreadyUsed();
            }
            return;
        }
        if (session.status() != ChannelEnums.BindingStatus.WAITING_CONFIRMATION
                || session.platformIdentityHash() == null) {
            throw new BusinessException(
                    BusinessCode.CHAT_BINDING_CONFIRMATION_REQUIRED, "平台扫码完成后才能确认绑定");
        }
        if (channelMapper.countActiveIdentity(
                session.channelId(), session.platformIdentityHash()) > 0) {
            throw new BusinessException(
                    BusinessCode.CHAT_BINDING_PLATFORM_ID_CONFLICT, "该平台身份已绑定其他账号");
        }
        if (channelMapper.countActiveUserBinding(session.channelId(), principal.userId()) > 0) {
            throw new BusinessException(
                    BusinessCode.CHAT_BINDING_PLATFORM_ID_CONFLICT, "当前账号已绑定该平台");
        }
        final String maskedIdentity = session.maskedNickname() + "（" + session.maskedAccountTail() + "）";
        if (channelMapper.insertBinding(new ChannelCommands.CreateBinding(
                publicIdGenerator.generate(), principal.userId(), session.channelId(),
                session.id(), session.platformIdentityHash(), maskedIdentity)) != 1) {
            throw new BusinessException(
                    BusinessCode.CHAT_BINDING_PLATFORM_ID_CONFLICT, "平台身份绑定发生冲突");
        }
        if (channelMapper.completeBindingSession(
                session.id(), session.version(), now) != 1) {
            throw alreadyUsed();
        }
    }

    @Transactional
    public void unbind(UserPrincipal principal, String channelId) {
        if (channelMapper.unbind(
                principal.userId(), channelId, OffsetDateTime.now(BUSINESS_ZONE)) != 1) {
            throw new BusinessException(BusinessCode.CHAT_BINDING_NOT_FOUND, "当前渠道没有有效绑定");
        }
    }

    private ChannelResponses.ClientChannel channelResponse(ChannelRecords.OverviewItem item) {
        return new ChannelResponses.ClientChannel(
                item.channelPublicId(), item.platformKey().name(), platformLabel(item.platformKey()),
                item.iconUrl(), item.bindingPublicId() != null, item.maskedIdentity(), item.boundAt(),
                true, null);
    }

    private ChannelResponses.BindingQr bindingQr(
            ChannelRecords.Configuration channel,
            ChannelRecords.BindingSession session,
            String rawToken) {
        final String scanUrl = channel.gatewayBaseUrl() + "/v1/bindings/scan?token="
                + URLEncoder.encode(rawToken, StandardCharsets.UTF_8);
        return new ChannelResponses.BindingQr(
                session.publicId(), channel.channelPublicId(), platformLabel(channel.platformKey()),
                qrCodeService.render(scanUrl), session.expiresAt(),
                List.of("使用对应手机平台扫描二维码", "在手机端完成身份授权", "回到本机确认脱敏身份"),
                "二维码仅含一次性令牌，过期或使用后立即失效");
    }

    private ChannelRecords.BindingSession requiredSession(long userId, String sessionId) {
        final ChannelRecords.BindingSession session = channelMapper.findBindingSession(userId, sessionId);
        if (session == null) {
            throw new BusinessException(
                    BusinessCode.CHAT_BINDING_SESSION_NOT_FOUND, "绑定会话不存在");
        }
        return session;
    }

    private boolean active(ChannelEnums.BindingStatus status) {
        return status == ChannelEnums.BindingStatus.WAITING_SCAN
                || status == ChannelEnums.BindingStatus.SCANNED
                || status == ChannelEnums.BindingStatus.WAITING_CONFIRMATION;
    }

    private String platformLabel(ChannelEnums.PlatformKey platform) {
        return switch (platform) {
            case FEISHU -> "飞书";
            case DINGTALK -> "钉钉";
            case QQ -> "QQ";
            case WECHAT_OFFICIAL -> "微信公众号/服务号";
            case WECOM -> "企业微信";
        };
    }

    private BusinessException alreadyUsed() {
        return new BusinessException(BusinessCode.CHAT_BINDING_QR_ALREADY_USED, "绑定二维码已经使用或取消");
    }
}
