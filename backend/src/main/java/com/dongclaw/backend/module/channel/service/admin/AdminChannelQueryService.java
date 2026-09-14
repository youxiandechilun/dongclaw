package com.dongclaw.backend.module.channel.service.admin;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.module.channel.mapper.AdminChannelMapper;
import com.dongclaw.backend.module.channel.model.record.ChannelRecords;
import com.dongclaw.backend.module.channel.model.response.ChannelResponses;
import org.springframework.stereotype.Service;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;

@Service
public class AdminChannelQueryService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    private final AdminChannelMapper channelMapper;

    public AdminChannelQueryService(AdminChannelMapper channelMapper) {
        this.channelMapper = channelMapper;
    }

    public PageResult<ChannelResponses.AdminListItem> page(PageQuery query) {
        final long total = channelMapper.count(query);
        if (total == 0) {
            return PageResult.empty(query.pageNo(), query.pageSize());
        }
        final OffsetDateTime now = OffsetDateTime.now(BUSINESS_ZONE);
        final List<ChannelResponses.AdminListItem> items = channelMapper.page(query)
                .stream()
                .map(item -> listItem(item, now))
                .toList();
        return PageResult.of(items, query.pageNo(), query.pageSize(), total);
    }

    public ChannelResponses.AdminDetail detail(String configurationId) {
        return detail(requiredVersion(configurationId));
    }

    public ChannelRecords.Configuration requiredVersion(String configurationId) {
        final ChannelRecords.Configuration configuration = channelMapper.findVersion(configurationId);
        if (configuration == null) {
            throw new BusinessException(BusinessCode.CHAT_CHANNEL_NOT_FOUND, "手机聊天渠道配置不存在");
        }
        return configuration;
    }

    public ChannelResponses.AdminDetail detail(ChannelRecords.Configuration configuration) {
        return new ChannelResponses.AdminDetail(
                configuration.channelPublicId(), configuration.publicId(), configuration.name(),
                configuration.platformKey(), configuration.environment(), configuration.status(),
                configuration.iconUrl(), configuration.externalIdentifier(),
                configuration.credentialPublicId(), configuration.credentialMaskedSummary(),
                configuration.gatewayBaseUrl(), callbackUrl(configuration),
                configuration.allowPrivateChat(), configuration.allowGroupChat(),
                configuration.rateLimitPerMinute(), permissionKeys(configuration.id()),
                configuration.validationStatus(), configuration.validationErrorCode(),
                configuration.lastValidatedAt(), configuration.publishedAt(),
                Long.toString(configuration.version()), configuration.createdAt(),
                configuration.updatedAt());
    }

    public List<String> permissionKeys(long versionId) {
        return channelMapper.listPermissions(versionId).stream()
                .map(ChannelRecords.Permission::key)
                .toList();
    }

    public String callbackUrl(ChannelRecords.Configuration configuration) {
        final String base = configuration.gatewayBaseUrl().endsWith("/")
                ? configuration.gatewayBaseUrl().substring(0, configuration.gatewayBaseUrl().length() - 1)
                : configuration.gatewayBaseUrl();
        return base + configuration.callbackPath();
    }

    private ChannelResponses.AdminListItem listItem(
            ChannelRecords.Configuration configuration, OffsetDateTime now) {
        final ChannelRecords.Activity activity = channelMapper.activity(configuration.channelId());
        return new ChannelResponses.AdminListItem(
                configuration.publicId(), configuration.name(), configuration.platformKey(),
                configuration.environment(), configuration.status(),
                configuration.validationStatus(), permissionKeys(configuration.id()),
                configuration.lastValidatedAt(),
                activity == null ? null : activity.lastReceivedAt(),
                activity == null ? null : activity.lastSentAt(),
                channelMapper.countOnlineClients(configuration.channelId(), now),
                Long.toString(configuration.version()));
    }
}
