package com.dongclaw.backend.module.userauth.service;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.security.IdentityProtection;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.module.security.model.enums.SecurityEventEnums.AuthenticationMethod;
import com.dongclaw.backend.module.security.model.enums.SecurityEventEnums.LoginOutcome;
import com.dongclaw.backend.module.security.model.enums.SecurityEventEnums.PrincipalType;
import com.dongclaw.backend.module.security.service.SecurityEventService;
import com.dongclaw.backend.module.user.model.enums.UserStatus;
import com.dongclaw.backend.module.userauth.mapper.UserAccountMapper;
import com.dongclaw.backend.module.userauth.mapper.WechatLoginMapper;
import com.dongclaw.backend.module.userauth.model.account.AgreementAcceptanceCreation;
import com.dongclaw.backend.module.userauth.model.account.UserAuthenticationRecord;
import com.dongclaw.backend.module.userauth.model.configuration.UserAuthConfigurationRecord;
import com.dongclaw.backend.module.userauth.model.enums.WechatLoginStatus;
import com.dongclaw.backend.module.userauth.model.session.UserSessionIssuance;
import com.dongclaw.backend.module.userauth.model.wechat.WechatLoginModels;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.OffsetDateTime;
import java.time.ZoneId;

@Service
public class WechatLoginCompletionService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");
    private static final int POLL_INTERVAL_MILLIS = 1500;

    private final WechatLoginMapper wechatLoginMapper;
    private final UserAccountMapper userAccountMapper;
    private final UserAuthConfigurationService configurationService;
    private final UserSessionIssuanceService sessionIssuanceService;
    private final PublicIdGenerator publicIdGenerator;
    private final SecurityEventService securityEventService;

    public WechatLoginCompletionService(
            WechatLoginMapper wechatLoginMapper,
            UserAccountMapper userAccountMapper,
            UserAuthConfigurationService configurationService,
            UserSessionIssuanceService sessionIssuanceService,
            PublicIdGenerator publicIdGenerator,
            SecurityEventService securityEventService) {
        this.wechatLoginMapper = wechatLoginMapper;
        this.userAccountMapper = userAccountMapper;
        this.configurationService = configurationService;
        this.sessionIssuanceService = sessionIssuanceService;
        this.publicIdGenerator = publicIdGenerator;
        this.securityEventService = securityEventService;
    }

    @Transactional
    public WechatLoginModels.Poll poll(String qrCodeId, String ipAddress) {
        final WechatLoginModels.Session session = wechatLoginMapper.findForUpdate(qrCodeId);
        if (session == null || !matchesIp(session.clientIpHash(), ipAddress)) {
            throw new BusinessException(
                    BusinessCode.WECHAT_LOGIN_SESSION_NOT_FOUND,
                    "微信扫码登录会话不存在");
        }
        final OffsetDateTime now = OffsetDateTime.now(BUSINESS_ZONE);
        if ((session.status() == WechatLoginStatus.WAITING_SCAN
                || session.status() == WechatLoginStatus.SCANNED)
                && !session.expiresAt().isAfter(now)) {
            if (wechatLoginMapper.expire(session.id(), session.version(), now) != 1) {
                throw new BusinessException(
                        BusinessCode.COMMON_VERSION_CONFLICT,
                        "微信扫码登录状态已经变化，请重新查询");
            }
            return new WechatLoginModels.Poll(WechatLoginStatus.EXPIRED, null, null);
        }
        return switch (session.status()) {
            case WAITING_SCAN -> new WechatLoginModels.Poll(
                    WechatLoginStatus.WAITING_SCAN, null, POLL_INTERVAL_MILLIS);
            case SCANNED -> complete(session, ipAddress, now);
            case CONFIRMED -> new WechatLoginModels.Poll(
                    WechatLoginStatus.CONFIRMED, null, null);
            case EXPIRED -> new WechatLoginModels.Poll(
                    WechatLoginStatus.EXPIRED, null, null);
            case CANCELLED -> new WechatLoginModels.Poll(
                    WechatLoginStatus.CANCELLED, null, null);
        };
    }

    private WechatLoginModels.Poll complete(
            WechatLoginModels.Session session,
            String ipAddress,
            OffsetDateTime now) {
        if (session.userId() == null) {
            throw new IllegalStateException("已扫码会话缺少用户身份");
        }
        final UserAuthenticationRecord user = userAccountMapper.findById(session.userId());
        requireActive(user);
        final UserAuthConfigurationRecord configuration = configurationService
                .requiredById(session.configurationId());
        persistAcceptedAgreements(session.id(), user.id(), now);
        if (userAccountMapper.markLogin(user.id(), user.version(), now) != 1) {
            throw new BusinessException(
                    BusinessCode.COMMON_VERSION_CONFLICT,
                    "用户状态已经变化，请重新查询扫码结果");
        }
        final UserAuthenticationRecord loggedIn = userAccountMapper.findById(user.id());
        final UserSessionIssuance issuance = sessionIssuanceService.issue(
                loggedIn, configuration, ipAddress, now);
        if (wechatLoginMapper.markDelivered(
                session.id(), session.version(), issuance.sessionId(), now) != 1) {
            throw new BusinessException(
                    BusinessCode.COMMON_VERSION_CONFLICT,
                    "微信扫码登录结果已经交付");
        }
        securityEventService.recordLogin(
                PrincipalType.USER, loggedIn.publicId(),
                AuthenticationMethod.WECHAT_QR_CODE,
                LoginOutcome.SUCCESS, BusinessCode.COMMON_SUCCESS, ipAddress);
        return new WechatLoginModels.Poll(
                WechatLoginStatus.CONFIRMED,
                new WechatLoginModels.Confirmed(session.maskedNickname(), issuance.response()),
                null);
    }

    private void persistAcceptedAgreements(
            long sessionId,
            long userId,
            OffsetDateTime now) {
        for (WechatLoginModels.AgreementSnapshot agreement
                : wechatLoginMapper.agreements(sessionId)) {
            userAccountMapper.insertAgreementAcceptance(new AgreementAcceptanceCreation(
                    publicIdGenerator.generate(), userId, agreement.documentKey(),
                    agreement.documentVersion(), now));
        }
    }

    private void requireActive(UserAuthenticationRecord user) {
        if (user == null) {
            throw new BusinessException(BusinessCode.USER_NOT_FOUND, "用户不存在");
        }
        if (user.status() != UserStatus.ACTIVE) {
            throw new BusinessException(BusinessCode.AUTH_FORBIDDEN, "用户账号当前不可用");
        }
    }

    private boolean matchesIp(String expectedHash, String ipAddress) {
        return MessageDigest.isEqual(
                expectedHash.getBytes(StandardCharsets.US_ASCII),
                IdentityProtection.ipHash(ipAddress).getBytes(StandardCharsets.US_ASCII));
    }
}
