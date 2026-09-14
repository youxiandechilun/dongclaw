package com.dongclaw.backend.module.settings.service;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.security.IdentityProtection;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.UserPrincipal;
import com.dongclaw.backend.module.content.model.ContentResponses;
import com.dongclaw.backend.module.content.service.LegalDocumentService;
import com.dongclaw.backend.module.avatar.mapper.AvatarResourceMapper;
import com.dongclaw.backend.module.message.model.enums.VerificationPurpose;
import com.dongclaw.backend.module.message.service.VerificationCodeService;
import com.dongclaw.backend.module.settings.mapper.ClientSettingsMapper;
import com.dongclaw.backend.module.settings.model.SettingsModels;
import com.dongclaw.backend.module.supportrequest.model.ServiceRequestResponses;
import com.dongclaw.backend.module.supportrequest.service.UserServiceRequestService;
import com.dongclaw.backend.module.userauth.mapper.UserAccountMapper;
import com.dongclaw.backend.module.userauth.model.account.UserAuthenticationRecord;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;

@Service
public class ClientSettingsService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    private final ClientSettingsMapper settingsMapper;
    private final LegalDocumentService legalDocumentService;
    private final UserServiceRequestService requestService;
    private final PublicIdGenerator publicIdGenerator;
    private final AvatarResourceMapper avatarResourceMapper;
    private final UserAccountMapper userAccountMapper;
    private final VerificationCodeService verificationCodeService;

    public ClientSettingsService(
            ClientSettingsMapper settingsMapper,
            LegalDocumentService legalDocumentService,
            UserServiceRequestService requestService,
            PublicIdGenerator publicIdGenerator,
            AvatarResourceMapper avatarResourceMapper,
            UserAccountMapper userAccountMapper,
            VerificationCodeService verificationCodeService) {
        this.settingsMapper = settingsMapper;
        this.legalDocumentService = legalDocumentService;
        this.requestService = requestService;
        this.publicIdGenerator = publicIdGenerator;
        this.avatarResourceMapper = avatarResourceMapper;
        this.userAccountMapper = userAccountMapper;
        this.verificationCodeService = verificationCodeService;
    }

    @Transactional
    public SettingsModels.Preferences preferences(UserPrincipal principal) {
        settingsMapper.ensurePreferences(publicIdGenerator.generate(), principal.userId());
        return preferenceResponse(requiredPreferences(principal.userId()));
    }

    @Transactional
    public SettingsModels.Preferences updatePreferences(
            UserPrincipal principal,
            SettingsModels.UpdatePreferences request) {
        settingsMapper.ensurePreferences(publicIdGenerator.generate(), principal.userId());
        if (settingsMapper.updatePreferences(
                principal.userId(), parseVersion(request.version()), request) != 1) {
            throw new BusinessException(
                    BusinessCode.COMMON_VERSION_CONFLICT,
                    "用户偏好已经变化，请刷新后重试");
        }
        return preferenceResponse(requiredPreferences(principal.userId()));
    }

    public SettingsModels.PrivacyOptions privacy(UserPrincipal principal) {
        final List<SettingsModels.DocumentLink> documents = legalDocumentService
                .requiredAgreements(principal).stream()
                .map(this::documentLink)
                .toList();
        final ServiceRequestResponses.CancellationAvailability cancellation =
                requestService.cancellationAvailability(principal);
        return new SettingsModels.PrivacyOptions(
                true, cancellation.available(), cancellation.blockedReason(), documents,
                List.of(
                        new SettingsModels.BoundaryNote(
                                "云端数据",
                                List.of("账号、积分、支付与任务元数据保存在云端。")),
                        new SettingsModels.BoundaryNote(
                                "本地数据",
                                List.of("会话正文、办公资料与成果默认保存在用户 U 盘中。"))));
    }

    public SettingsModels.AccountSecurity accountSecurity(UserPrincipal principal) {
        final SettingsModels.AccountSecurityRecord record = settingsMapper
                .accountSecurity(principal.userId());
        if (record == null) {
            throw new BusinessException(BusinessCode.USER_NOT_FOUND, "用户不存在");
        }
        final String avatarUrl = record.avatarResourcePublicId() == null ? null
                : "/api/public/v1/avatar-resources/"
                + record.avatarResourcePublicId() + "/content";
        return new SettingsModels.AccountSecurity(
                record.nickname() == null ? "" : record.nickname(), avatarUrl,
                record.phone() == null ? null : IdentityProtection.maskPhone(record.phone()),
                record.wechatBound(), record.wechatMaskedNickname(),
                record.cancellationRequestId());
    }

    @Transactional
    public SettingsModels.AccountSecurity updateAvatar(
            UserPrincipal principal,
            SettingsModels.UpdateAvatar request) {
        if (avatarResourceMapper.findPlatformLibraryId(request.avatarResourceId()) == null) {
            throw new BusinessException(
                    BusinessCode.AVATAR_RESOURCE_NOT_FOUND,
                    "请选择管理员头像库中当前可用的头像");
        }
        if (settingsMapper.updateAvatar(principal.userId(), request.avatarResourceId()) != 1) {
            throw new BusinessException(BusinessCode.USER_NOT_FOUND, "用户不存在或不可用");
        }
        return accountSecurity(principal);
    }

    @Transactional(noRollbackFor = BusinessException.class)
    public SettingsModels.AccountSecurity updatePhone(
            UserPrincipal principal,
            SettingsModels.UpdatePhone request) {
        final UserAuthenticationRecord current = userAccountMapper.findById(principal.userId());
        if (current == null) throw new BusinessException(BusinessCode.USER_NOT_FOUND, "用户不存在");
        final UserAuthenticationRecord existing = userAccountMapper.findByPhone(request.phoneNumber());
        if (existing != null && existing.id() != principal.userId()) {
            throw new BusinessException(BusinessCode.COMMON_VALIDATION_FAILED, "该手机号已绑定其他账号");
        }
        final VerificationPurpose purpose = current.phone() == null
                ? VerificationPurpose.BIND_PHONE : VerificationPurpose.CHANGE_PHONE;
        verificationCodeService.verifyAndConsume(
                request.phoneNumber(), purpose, request.verificationCode());
        if (settingsMapper.updatePhone(principal.userId(), request.phoneNumber()) != 1) {
            throw new BusinessException(BusinessCode.USER_NOT_FOUND, "用户不存在或不可用");
        }
        return accountSecurity(principal);
    }

    public List<SettingsModels.Notification> notifications(
            UserPrincipal principal,
            SettingsModels.NotificationCategory category) {
        return settingsMapper.notifications(principal.userId(), category).stream()
                .map(item -> new SettingsModels.Notification(
                        item.publicId(), item.category(), item.title(), item.body(),
                        item.readAt() != null, item.createdAt(),
                        item.targetSessionPublicId(), item.targetTaskPublicId()))
                .toList();
    }

    @Transactional
    public void markAllNotificationsRead(UserPrincipal principal) {
        settingsMapper.markAllNotificationsRead(
                principal.userId(), OffsetDateTime.now(BUSINESS_ZONE));
    }

    public SettingsModels.SafeExitPrecheck safeExit(UserPrincipal principal) {
        final SettingsModels.SafeExitCounts counts = settingsMapper
                .safeExitCounts(principal.userId());
        final boolean blocked = counts.pendingWriteCount() > 0 || counts.runningTaskCount() > 0;
        final String reason = blocked
                ? "仍有 " + counts.runningTaskCount() + " 个运行中任务和 "
                + counts.pendingWriteCount() + " 个待写入成果"
                : null;
        return new SettingsModels.SafeExitPrecheck(
                counts.pendingWriteCount() > 0,
                Math.toIntExact(counts.pendingWriteCount()),
                Math.toIntExact(counts.runningTaskCount()),
                !blocked, reason);
    }

    public void requestPersonalDataExport(UserPrincipal principal, String idempotencyKey) {
        requestService.requestPersonalDataAccess(principal, idempotencyKey);
    }

    public SettingsModels.TemporaryStorageUsage temporaryStorage() {
        throw localOnly();
    }

    public SettingsModels.ClearTemporaryFilesResult clearTemporaryStorage() {
        throw localOnly();
    }

    private SettingsModels.PreferenceRecord requiredPreferences(long userId) {
        final SettingsModels.PreferenceRecord record = settingsMapper.preferences(userId);
        if (record == null) {
            throw new IllegalStateException("用户偏好初始化后无法读取");
        }
        return record;
    }

    private SettingsModels.Preferences preferenceResponse(SettingsModels.PreferenceRecord record) {
        return new SettingsModels.Preferences(
                record.language(), record.autoDetectDeviceOnStartup(),
                record.launchOnSystemStartup(), record.notificationsEnabled(),
                record.defaultDeliveryFormat(), record.interfaceScale(),
                record.assistantTreeAccordion(), Long.toString(record.version()));
    }

    private SettingsModels.DocumentLink documentLink(ContentResponses.AgreementSummary document) {
        return new SettingsModels.DocumentLink(
                document.documentKey(), document.title(),
                "/api/client/v1/agreements/" + document.documentKey());
    }

    private long parseVersion(String value) {
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException exception) {
            throw new BusinessException(
                    BusinessCode.COMMON_VALIDATION_FAILED,
                    "用户偏好版本号无效");
        }
    }

    private BusinessException localOnly() {
        return new BusinessException(
                BusinessCode.SYSTEM_DEPENDENCY_UNAVAILABLE,
                "U 盘临时目录由 Windows 客户端本地管理，云端服务无法读取或清理");
    }
}
