package com.dongclaw.backend.module.settings.service;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.UserPrincipal;
import com.dongclaw.backend.module.settings.mapper.ClientSettingsMapper;
import com.dongclaw.backend.module.settings.model.SettingsModels;
import com.dongclaw.backend.module.supportrequest.mapper.UserServiceRequestMapper;
import com.dongclaw.backend.module.supportrequest.model.ServiceRequestEnums;
import com.dongclaw.backend.module.user.model.enums.UserStatus;
import com.dongclaw.backend.module.userauth.mapper.UserAccountMapper;
import com.dongclaw.backend.module.userauth.model.account.PhoneUserCreation;
import com.dongclaw.backend.module.userauth.model.account.UserAuthenticationRecord;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class ClientSettingsIntegrationTest {

    @Autowired
    private ClientSettingsService settingsService;
    @Autowired
    private ClientSettingsMapper settingsMapper;
    @Autowired
    private UserAccountMapper userAccountMapper;
    @Autowired
    private UserServiceRequestMapper requestMapper;

    private final PublicIdGenerator publicIdGenerator = new PublicIdGenerator();

    @Test
    void shouldPersistPreferencesExposeAccountPrivacyNotificationsAndSafeExit() {
        final UserPrincipal principal = createUser();

        final SettingsModels.Preferences initial = settingsService.preferences(principal);
        assertThat(initial.language()).isEqualTo("zh-CN");
        assertThat(initial.interfaceScale()).isEqualTo(SettingsModels.InterfaceScale.MEDIUM);
        assertThat(initial.notificationsEnabled()).isTrue();

        final SettingsModels.Preferences updated = settingsService.updatePreferences(
                principal,
                new SettingsModels.UpdatePreferences(
                        "zh-CN", false, true, false, "PDF",
                        SettingsModels.InterfaceScale.LARGE, false, initial.version()));
        assertThat(updated.autoDetectDeviceOnStartup()).isFalse();
        assertThat(updated.launchOnSystemStartup()).isTrue();
        assertThat(updated.defaultDeliveryFormat()).isEqualTo("PDF");
        assertThat(updated.interfaceScale()).isEqualTo(SettingsModels.InterfaceScale.LARGE);
        assertThat(Long.parseLong(updated.version())).isEqualTo(1);

        final SettingsModels.AccountSecurity security = settingsService.accountSecurity(principal);
        assertThat(security.nickname()).isEmpty();
        assertThat(security.maskedPhoneNumber()).isEqualTo("136****3600");
        assertThat(security.wechatBound()).isFalse();
        assertThat(security.cancellationRequestId()).isNull();

        final SettingsModels.PrivacyOptions privacy = settingsService.privacy(principal);
        assertThat(privacy.personalDataExportAvailable()).isTrue();
        assertThat(privacy.accountCancellationAvailable()).isTrue();
        assertThat(privacy.cancellationBlockedReason()).isNull();
        assertThat(privacy.boundaryNotes()).hasSize(2);

        final String notificationId = publicIdGenerator.generate();
        assertThat(settingsMapper.insertNotification(new SettingsModels.NotificationCreation(
                notificationId, principal.userId(), SettingsModels.NotificationCategory.ACCOUNT,
                "账号提醒", "账号安全信息已更新", null, null))).isEqualTo(1);
        assertThat(settingsService.notifications(principal, null))
                .singleElement()
                .satisfies(item -> {
                    assertThat(item.notificationId()).isEqualTo(notificationId);
                    assertThat(item.read()).isFalse();
                });
        settingsService.markAllNotificationsRead(principal);
        assertThat(settingsService.notifications(
                principal, SettingsModels.NotificationCategory.ACCOUNT))
                .singleElement()
                .satisfies(item -> assertThat(item.read()).isTrue());

        final SettingsModels.SafeExitPrecheck safeExit = settingsService.safeExit(principal);
        assertThat(safeExit.canExitSafely()).isTrue();
        assertThat(safeExit.runningTaskCount()).isZero();
        assertThat(safeExit.pendingWriteCount()).isZero();

        settingsService.requestPersonalDataExport(principal, "personal-export-key");
        settingsService.requestPersonalDataExport(principal, "personal-export-key");
        assertThat(requestMapper.page(20, 0))
                .filteredOn(request -> request.userId() == principal.userId())
                .singleElement()
                .satisfies(request -> assertThat(request.requestType())
                        .isEqualTo(ServiceRequestEnums.Type.PERSONAL_DATA_ACCESS));

        assertThatThrownBy(settingsService::temporaryStorage)
                .isInstanceOfSatisfying(BusinessException.class,
                        exception -> assertThat(exception.code())
                                .isEqualTo(BusinessCode.SYSTEM_DEPENDENCY_UNAVAILABLE));
    }

    @Test
    void shouldRejectStalePreferenceVersion() {
        final UserPrincipal principal = createUser();
        final SettingsModels.Preferences initial = settingsService.preferences(principal);
        settingsService.updatePreferences(
                principal,
                new SettingsModels.UpdatePreferences(
                        "zh-CN", true, false, true, "ORIGINAL",
                        SettingsModels.InterfaceScale.MEDIUM, true, initial.version()));

        assertThatThrownBy(() -> settingsService.updatePreferences(
                principal,
                new SettingsModels.UpdatePreferences(
                        "zh-CN", true, false, true, "ORIGINAL",
                        SettingsModels.InterfaceScale.MEDIUM, true, initial.version())))
                .isInstanceOfSatisfying(BusinessException.class,
                        exception -> assertThat(exception.code())
                                .isEqualTo(BusinessCode.COMMON_VERSION_CONFLICT));
    }

    private UserPrincipal createUser() {
        final String publicId = publicIdGenerator.generate();
        assertThat(userAccountMapper.insertPhoneUser(new PhoneUserCreation(
                publicId, "13600113600", UserStatus.ACTIVE))).isEqualTo(1);
        final UserAuthenticationRecord user = userAccountMapper.findByPhone("13600113600");
        return new UserPrincipal(
                user.id(), 1, user.publicId(), publicIdGenerator.generate(),
                OffsetDateTime.now().plusHours(1));
    }
}
