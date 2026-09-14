package com.dongclaw.backend.module.channel.service.admin;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.module.auth.model.enums.AdminOperationEventType;
import com.dongclaw.backend.module.auth.model.enums.AdminResourceType;
import com.dongclaw.backend.module.auth.service.AdminOperationLogService;
import com.dongclaw.backend.module.channel.mapper.AdminChannelMapper;
import com.dongclaw.backend.module.channel.model.ChannelEnums;
import com.dongclaw.backend.module.channel.model.command.ChannelCommands;
import com.dongclaw.backend.module.channel.model.record.ChannelRecords;
import com.dongclaw.backend.module.channel.model.request.AdminChannelRequests;
import com.dongclaw.backend.module.channel.model.response.ChannelResponses;
import com.dongclaw.backend.module.channel.provider.ChatChannelGatewayClient;
import com.dongclaw.backend.module.channel.provider.ChatChannelGatewayException;
import com.dongclaw.backend.module.channel.provider.model.ChannelGatewayRequests;
import com.dongclaw.backend.module.channel.provider.model.ChannelGatewayResponses;
import com.dongclaw.backend.module.security.model.enums.SecurityCredentialPurpose;
import com.dongclaw.backend.module.security.service.SecurityCredentialService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class AdminChannelService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    private final AdminChannelMapper channelMapper;
    private final AdminChannelQueryService queryService;
    private final SecurityCredentialService credentialService;
    private final ChatChannelGatewayClient gatewayClient;
    private final AdminOperationLogService operationLogService;
    private final PublicIdGenerator publicIdGenerator;

    public AdminChannelService(
            AdminChannelMapper channelMapper,
            AdminChannelQueryService queryService,
            SecurityCredentialService credentialService,
            ChatChannelGatewayClient gatewayClient,
            AdminOperationLogService operationLogService,
            PublicIdGenerator publicIdGenerator) {
        this.channelMapper = channelMapper;
        this.queryService = queryService;
        this.credentialService = credentialService;
        this.gatewayClient = gatewayClient;
        this.operationLogService = operationLogService;
        this.publicIdGenerator = publicIdGenerator;
    }

    @Transactional
    public ChannelResponses.AdminDetail create(
            AdminChannelRequests.Save request, AdminPrincipal principal, String ipAddress) {
        validateRequest(request);
        ChannelRecords.Identity channel = channelMapper.findChannelByPlatform(request.platformKey());
        if (channel == null) {
            final String channelId = publicIdGenerator.generate();
            if (channelMapper.insertChannel(new ChannelCommands.CreateChannel(
                    channelId, request.platformKey(), principal.administratorId())) != 1) {
                throw new IllegalStateException("手机聊天逻辑渠道写入异常");
            }
            channel = channelMapper.findChannel(channelId);
        }
        if (channel == null) {
            throw new IllegalStateException("手机聊天逻辑渠道无法读取");
        }
        final long credentialId = requiredCredential(request.credentialId());
        final String configurationId = publicIdGenerator.generate();
        final ChannelCommands.CreateVersion creation = new ChannelCommands.CreateVersion(
                configurationId, channel.id(), channelMapper.maximumVersion(channel.id()) + 1,
                request.name().strip(), request.environment(), normalized(request.iconUrl()),
                request.externalIdentifier().strip(), credentialId,
                normalizeBaseUrl(request.gatewayBaseUrl()), request.callbackPath().strip(),
                request.allowPrivateChat(), request.allowGroupChat(),
                request.rateLimitPerMinute(), principal.administratorId());
        if (channelMapper.insertVersion(creation) != 1) {
            throw new IllegalStateException("手机聊天渠道配置版本写入异常");
        }
        insertPermissions(configurationId, request.permissions());
        record(principal, AdminOperationEventType.CHAT_CHANNEL_CREATED,
                configurationId, ipAddress);
        return queryService.detail(configurationId);
    }

    @Transactional
    public ChannelResponses.AdminDetail update(
            String configurationId, AdminChannelRequests.Save request,
            AdminPrincipal principal, String ipAddress) {
        validateRequest(request);
        final ChannelRecords.Configuration current = queryService.requiredVersion(configurationId);
        if (current.platformKey() != request.platformKey()) {
            throw invalid("渠道平台不能在配置版本中变更");
        }
        if (current.status() != ChannelEnums.ConfigurationStatus.DRAFT
                && current.status() != ChannelEnums.ConfigurationStatus.ERROR) {
            throw invalid("只有草稿或校验失败的配置可以修改");
        }
        final ChannelCommands.UpdateVersion update = new ChannelCommands.UpdateVersion(
                current.id(), request.name().strip(), request.environment(),
                normalized(request.iconUrl()), request.externalIdentifier().strip(),
                requiredCredential(request.credentialId()), normalizeBaseUrl(request.gatewayBaseUrl()),
                request.callbackPath().strip(), request.allowPrivateChat(),
                request.allowGroupChat(), request.rateLimitPerMinute(), current.version());
        if (channelMapper.updateVersion(update) != 1) {
            throw versionConflict();
        }
        channelMapper.deletePermissions(current.id());
        insertPermissions(current.id(), request.permissions());
        record(principal, AdminOperationEventType.CHAT_CHANNEL_UPDATED,
                configurationId, ipAddress);
        return queryService.detail(configurationId);
    }

    @Transactional(noRollbackFor = BusinessException.class)
    public ChannelResponses.AdminDetail validate(
            String configurationId, AdminPrincipal principal, String ipAddress) {
        final ChannelRecords.Configuration current = queryService.requiredVersion(configurationId);
        if (current.status() != ChannelEnums.ConfigurationStatus.DRAFT
                && current.status() != ChannelEnums.ConfigurationStatus.ERROR) {
            throw invalid("只有草稿或校验失败的配置可以校验");
        }
        final char[] secret = credentialService.resolveActive(
                current.credentialPublicId(), SecurityCredentialPurpose.CHAT_CHANNEL_SECRET);
        try {
            if (channelMapper.startValidation(current.id(), current.version()) != 1) {
                throw versionConflict();
            }
            final ChannelGatewayResponses.Validation result = gatewayClient.validate(
                    current.gatewayBaseUrl(), secret,
                    new ChannelGatewayRequests.Validation(
                            current.platformKey(), current.externalIdentifier(),
                            queryService.callbackUrl(current), current.allowPrivateChat(),
                            current.allowGroupChat(), current.rateLimitPerMinute(),
                            queryService.permissionKeys(current.id())));
            if (!result.passed()) {
                finishValidation(current.id(), false, safeCode(result.resultCode()));
                throw invalid("渠道接入服务真实校验未全部通过");
            }
        } catch (ChatChannelGatewayException exception) {
            finishValidation(current.id(), false, "GATEWAY_UNAVAILABLE");
            throw new BusinessException(
                    BusinessCode.CHAT_CHANNEL_UNAVAILABLE, "渠道接入服务不可用，无法完成真实校验");
        } finally {
            Arrays.fill(secret, '\0');
        }
        finishValidation(current.id(), true, null);
        record(principal, AdminOperationEventType.CHAT_CHANNEL_VALIDATED,
                configurationId, ipAddress);
        return queryService.detail(configurationId);
    }

    @Transactional
    public ChannelResponses.AdminDetail publish(
            String configurationId, AdminPrincipal principal, String ipAddress) {
        final ChannelRecords.Configuration current = queryService.requiredVersion(configurationId);
        if (current.status() != ChannelEnums.ConfigurationStatus.READY_TO_PUBLISH
                || current.validationStatus() != ChannelEnums.ValidationStatus.PASSED) {
            throw invalid("渠道配置通过真实校验后才能发布");
        }
        channelMapper.archiveActive(current.channelId());
        if (channelMapper.publish(
                current.id(), current.version(), OffsetDateTime.now(BUSINESS_ZONE)) != 1) {
            throw versionConflict();
        }
        record(principal, AdminOperationEventType.CHAT_CHANNEL_PUBLISHED,
                configurationId, ipAddress);
        return queryService.detail(configurationId);
    }

    @Transactional
    public ChannelResponses.AdminDetail disable(
            String configurationId, AdminPrincipal principal, String ipAddress) {
        final ChannelRecords.Configuration current = queryService.requiredVersion(configurationId);
        if (current.status() != ChannelEnums.ConfigurationStatus.ACTIVE) {
            throw invalid("只有已发布渠道可以停用");
        }
        if (channelMapper.disable(
                current.id(), current.version(), OffsetDateTime.now(BUSINESS_ZONE)) != 1) {
            throw versionConflict();
        }
        record(principal, AdminOperationEventType.CHAT_CHANNEL_DISABLED,
                configurationId, ipAddress);
        return queryService.detail(configurationId);
    }

    public ChannelResponses.TestMessage testMessage(
            String configurationId, AdminChannelRequests.TestMessage request,
            AdminPrincipal principal, String ipAddress) {
        final ChannelRecords.Configuration current = queryService.requiredVersion(configurationId);
        if (current.status() != ChannelEnums.ConfigurationStatus.ACTIVE) {
            throw invalid("只有已发布渠道可以发送测试消息");
        }
        final char[] secret = credentialService.resolveActive(
                current.credentialPublicId(), SecurityCredentialPurpose.CHAT_CHANNEL_SECRET);
        try {
            final ChannelGatewayResponses.TestMessage result = gatewayClient.testMessage(
                    current.gatewayBaseUrl(), secret,
                    new ChannelGatewayRequests.TestMessage(
                            current.platformKey(), current.externalIdentifier(),
                            request.registeredConversationId().strip(), request.content().strip()));
            if (!result.accepted()) {
                throw new BusinessException(
                        BusinessCode.CHAT_CHANNEL_UNAVAILABLE, "渠道接入服务未接受测试消息");
            }
            record(principal, AdminOperationEventType.CHAT_CHANNEL_TEST_SENT,
                    configurationId, ipAddress);
            return new ChannelResponses.TestMessage(
                    true, result.providerMessageId(), safeCode(result.resultCode()));
        } catch (ChatChannelGatewayException exception) {
            throw new BusinessException(
                    BusinessCode.CHAT_CHANNEL_UNAVAILABLE, "渠道接入服务不可用，测试消息未发送");
        } finally {
            Arrays.fill(secret, '\0');
        }
    }

    private void validateRequest(AdminChannelRequests.Save request) {
        if (!request.allowPrivateChat() && !request.allowGroupChat()) {
            throw invalid("私聊和群聊至少启用一项");
        }
        final Set<String> keys = new HashSet<>();
        for (AdminChannelRequests.Permission permission : request.permissions()) {
            if (!keys.add(permission.key())) {
                throw invalid("消息权限键不能重复");
            }
        }
        normalizeBaseUrl(request.gatewayBaseUrl());
    }

    private String normalizeBaseUrl(String value) {
        final String normalized = value.strip();
        final URI uri;
        try {
            uri = URI.create(normalized);
        } catch (IllegalArgumentException exception) {
            throw invalid("渠道接入服务地址格式无效");
        }
        if (!uri.isAbsolute() || !"https".equalsIgnoreCase(uri.getScheme())
                || uri.getHost() == null || uri.getQuery() != null || uri.getFragment() != null) {
            throw invalid("渠道接入服务必须使用不含查询参数的绝对 HTTPS 地址");
        }
        return normalized.endsWith("/")
                ? normalized.substring(0, normalized.length() - 1)
                : normalized;
    }

    private long requiredCredential(String credentialId) {
        final Long id = channelMapper.findCredentialId(credentialId);
        if (id == null) {
            throw invalid("渠道凭据不存在、未生效或用途不是 CHAT_CHANNEL_SECRET");
        }
        return id;
    }

    private void insertPermissions(
            String configurationId, List<AdminChannelRequests.Permission> permissions) {
        final Long versionId = channelMapper.findVersionId(configurationId);
        if (versionId == null) {
            throw new IllegalStateException("手机聊天渠道配置版本无法读取");
        }
        insertPermissions(versionId, permissions);
    }

    private void insertPermissions(
            long versionId, List<AdminChannelRequests.Permission> permissions) {
        for (AdminChannelRequests.Permission permission : permissions) {
            if (channelMapper.insertPermission(
                    versionId, permission.key(), permission.label().strip()) != 1) {
                throw new IllegalStateException("手机聊天渠道权限写入异常");
            }
        }
    }

    private void finishValidation(long id, boolean passed, String code) {
        if (channelMapper.finishValidation(
                id, passed, code, OffsetDateTime.now(BUSINESS_ZONE)) != 1) {
            throw new IllegalStateException("手机聊天渠道校验结果写入异常");
        }
    }

    private String safeCode(String code) {
        return code == null || code.isBlank() ? "UNKNOWN" : code.strip();
    }

    private String normalized(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private void record(
            AdminPrincipal principal, AdminOperationEventType event,
            String resourceId, String ipAddress) {
        operationLogService.recordSuccess(
                principal.administratorId(), event, AdminResourceType.CHAT_CHANNEL,
                resourceId, ipAddress);
    }

    private BusinessException invalid(String message) {
        return new BusinessException(BusinessCode.CHAT_CHANNEL_CONFIG_INVALID, message);
    }

    private BusinessException versionConflict() {
        return new BusinessException(
                BusinessCode.COMMON_VERSION_CONFLICT, "渠道配置已发生变化，请刷新后重试");
    }
}
