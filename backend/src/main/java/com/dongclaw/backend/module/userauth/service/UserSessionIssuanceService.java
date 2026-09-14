package com.dongclaw.backend.module.userauth.service;

import com.dongclaw.backend.common.security.IdentityProtection;
import com.dongclaw.backend.common.security.TokenGenerator;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.module.userauth.mapper.UserSessionMapper;
import com.dongclaw.backend.module.userauth.model.account.UserAuthenticationRecord;
import com.dongclaw.backend.module.userauth.model.configuration.UserAuthConfigurationRecord;
import com.dongclaw.backend.module.userauth.model.response.UserProfileResponse;
import com.dongclaw.backend.module.userauth.model.response.UserSessionResponse;
import com.dongclaw.backend.module.userauth.model.session.UserSessionCreation;
import com.dongclaw.backend.module.userauth.model.session.UserSessionIssuance;
import com.dongclaw.backend.module.userauth.model.session.UserSessionRecord;
import com.dongclaw.backend.module.userauth.model.session.UserSessionTokens;
import org.springframework.stereotype.Service;

import java.time.OffsetDateTime;
import java.util.List;

@Service
public class UserSessionIssuanceService {

    private final UserSessionMapper sessionMapper;
    private final TokenGenerator tokenGenerator;
    private final PublicIdGenerator publicIdGenerator;

    public UserSessionIssuanceService(
            UserSessionMapper sessionMapper,
            TokenGenerator tokenGenerator,
            PublicIdGenerator publicIdGenerator) {
        this.sessionMapper = sessionMapper;
        this.tokenGenerator = tokenGenerator;
        this.publicIdGenerator = publicIdGenerator;
    }

    public UserSessionIssuance issue(
            UserAuthenticationRecord user,
            UserAuthConfigurationRecord configuration,
            String ipAddress,
            OffsetDateTime now) {
        return issue(
                user,
                configuration.maxActiveSessions(),
                configuration.accessTokenSeconds(),
                configuration.refreshTokenSeconds(),
                configuration.inactiveSessionSeconds(),
                ipAddress,
                now);
    }

    public UserSessionIssuance issue(
            UserAuthenticationRecord user,
            int maxActiveSessions,
            long accessTokenSeconds,
            long refreshTokenSeconds,
            long inactiveSessionSeconds,
            String ipAddress,
            OffsetDateTime now) {
        enforceSessionLimit(user.id(), maxActiveSessions, now);
        final UserSessionTokens tokens = tokens(
                accessTokenSeconds, refreshTokenSeconds, now);
        final String accessTokenHash = tokenGenerator.hash(tokens.accessToken());
        final UserSessionCreation creation = new UserSessionCreation(
                publicIdGenerator.generate(), user.id(), accessTokenHash,
                tokenGenerator.hash(tokens.refreshToken()), tokens.accessExpiresAt(),
                tokens.refreshExpiresAt(), now.plusSeconds(inactiveSessionSeconds),
                IdentityProtection.ipHash(ipAddress), now);
        if (sessionMapper.insert(creation) != 1) {
            throw new IllegalStateException("用户登录会话写入异常");
        }
        final UserSessionRecord created = sessionMapper.findByAccessTokenHash(accessTokenHash);
        if (created == null) {
            throw new IllegalStateException("用户登录会话写入后无法读取");
        }
        return new UserSessionIssuance(created.sessionId(), response(user, tokens));
    }

    public UserSessionTokens tokens(
            UserAuthConfigurationRecord configuration,
            OffsetDateTime now) {
        return tokens(
                configuration.accessTokenSeconds(),
                configuration.refreshTokenSeconds(),
                now);
    }

    private UserSessionTokens tokens(
            long accessTokenSeconds,
            long refreshTokenSeconds,
            OffsetDateTime now) {
        return new UserSessionTokens(
                tokenGenerator.generate(),
                tokenGenerator.generate(),
                now.plusSeconds(accessTokenSeconds),
                now.plusSeconds(refreshTokenSeconds));
    }

    public UserSessionResponse response(
            UserAuthenticationRecord user,
            UserSessionTokens tokens) {
        return new UserSessionResponse(
                tokens.accessToken(), tokens.refreshToken(), tokens.accessExpiresAt(), profile(user));
    }

    public UserProfileResponse profile(UserAuthenticationRecord user) {
        return new UserProfileResponse(
                user.publicId(),
                user.nickname() == null ? "" : user.nickname(),
                user.phone() == null ? null : IdentityProtection.maskPhone(user.phone()),
                user.avatarResourcePublicId() == null ? null
                        : "/api/public/v1/avatar-resources/"
                        + user.avatarResourcePublicId() + "/content",
                user.status(),
                user.profileCompleted(),
                false);
    }

    private void enforceSessionLimit(long userId, int maximum, OffsetDateTime now) {
        final List<Long> activeIds = sessionMapper.findActiveIds(userId, now);
        final int revokeCount = Math.max(0, activeIds.size() - maximum + 1);
        for (int index = 0; index < revokeCount; index++) {
            sessionMapper.revoke(activeIds.get(index), now);
        }
    }
}
