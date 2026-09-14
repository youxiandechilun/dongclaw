package com.dongclaw.backend.module.userauth.service;

import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.module.point.mapper.PointAccountMapper;
import com.dongclaw.backend.module.point.model.record.PointAccountCreation;
import com.dongclaw.backend.module.user.model.enums.UserStatus;
import com.dongclaw.backend.module.userauth.mapper.UserAccountMapper;
import com.dongclaw.backend.module.userauth.model.account.DevelopmentUserCreation;
import com.dongclaw.backend.module.userauth.model.account.UserAuthenticationRecord;
import com.dongclaw.backend.module.userauth.model.response.UserSessionResponse;
import com.dongclaw.backend.module.userauth.model.session.UserSessionIssuance;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneId;

@Service
public class DevelopmentUserLoginService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");
    private static final String DEVELOPMENT_PHONE = "13900000001";
    private static final String DEVELOPMENT_NICKNAME = "dongclaw 开发示例用户";
    private static final long DEVELOPMENT_POINTS = 100_000L;
    private static final int MAX_ACTIVE_SESSIONS = 3;
    private static final long ACCESS_TOKEN_SECONDS = 3_600L;
    private static final long REFRESH_TOKEN_SECONDS = 86_400L;
    private static final long INACTIVE_SESSION_SECONDS = 604_800L;

    private final UserAccountMapper userAccountMapper;
    private final PointAccountMapper pointAccountMapper;
    private final UserSessionIssuanceService sessionIssuanceService;
    private final PublicIdGenerator publicIdGenerator;

    public DevelopmentUserLoginService(
            UserAccountMapper userAccountMapper,
            PointAccountMapper pointAccountMapper,
            UserSessionIssuanceService sessionIssuanceService,
            PublicIdGenerator publicIdGenerator) {
        this.userAccountMapper = userAccountMapper;
        this.pointAccountMapper = pointAccountMapper;
        this.sessionIssuanceService = sessionIssuanceService;
        this.publicIdGenerator = publicIdGenerator;
    }

    @Transactional
    public UserSessionResponse login(String ipAddress) {
        userAccountMapper.upsertDevelopmentUser(new DevelopmentUserCreation(
                publicIdGenerator.generate(), DEVELOPMENT_PHONE,
                DEVELOPMENT_NICKNAME, UserStatus.ACTIVE));
        UserAuthenticationRecord user = requiredDevelopmentUser();
        pointAccountMapper.ensureDevelopmentAccount(new PointAccountCreation(
                user.id(), DEVELOPMENT_POINTS, 0));

        final OffsetDateTime now = OffsetDateTime.now(BUSINESS_ZONE);
        if (userAccountMapper.markLogin(user.id(), user.version(), now) != 1) {
            throw new IllegalStateException("开发示例用户登录状态更新异常");
        }
        user = requiredDevelopmentUser();
        final UserSessionIssuance issuance = sessionIssuanceService.issue(
                user, MAX_ACTIVE_SESSIONS, ACCESS_TOKEN_SECONDS,
                REFRESH_TOKEN_SECONDS, INACTIVE_SESSION_SECONDS,
                ipAddress, now);
        return issuance.response();
    }

    private UserAuthenticationRecord requiredDevelopmentUser() {
        final UserAuthenticationRecord user = userAccountMapper.findByPhone(DEVELOPMENT_PHONE);
        if (user == null) {
            throw new IllegalStateException("开发示例用户写入后无法读取");
        }
        return user;
    }
}
