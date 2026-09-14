package com.dongclaw.backend.module.user.service;

import com.dongclaw.backend.common.security.TokenGenerator;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.UserPrincipal;
import com.dongclaw.backend.module.user.mapper.DeviceBindingMapper;
import com.dongclaw.backend.module.user.model.enums.DeviceStatus;
import com.dongclaw.backend.module.user.model.enums.UserStatus;
import com.dongclaw.backend.module.user.model.record.UsbDeviceCreation;
import com.dongclaw.backend.module.user.model.request.ClientDeviceRequests;
import com.dongclaw.backend.module.user.model.response.ClientDeviceResponses;
import com.dongclaw.backend.module.userauth.mapper.UserAccountMapper;
import com.dongclaw.backend.module.userauth.model.account.PhoneUserCreation;
import com.dongclaw.backend.module.userauth.model.account.UserAuthenticationRecord;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Transactional
class ClientDeviceBindingIntegrationTest {

    @Autowired
    private UserAccountMapper userAccountMapper;
    @Autowired
    private DeviceBindingMapper bindingMapper;
    @Autowired
    private ClientDeviceBindingService bindingService;
    @Autowired
    private TokenGenerator tokenGenerator;

    private final PublicIdGenerator publicIdGenerator = new PublicIdGenerator();

    @Test
    void shouldBindVerifyConflictUnbindAndRebindRegisteredDevices() {
        final UserPrincipal user = createUser();
        final String firstFingerprint = "dongclaw-device-fingerprint-first-"
                + publicIdGenerator.generate();
        final String secondFingerprint = "dongclaw-device-fingerprint-second-"
                + publicIdGenerator.generate();
        registerDevice(firstFingerprint, "FIRST");
        registerDevice(secondFingerprint, "SECOND");

        final ClientDeviceRequests.Bind firstRequest = new ClientDeviceRequests.Bind(
                firstFingerprint, false);
        final var first = bindingService.bind(user, firstRequest, "device-bind-first");
        assertThat(first.status()).isEqualTo(ClientDeviceResponses.BindingStatus.ACTIVE);
        assertThat(first.device().verified()).isTrue();
        assertThat(first.device().capacityBytes()).isNull();
        assertThat(first.device().freeBytes()).isNull();
        assertThat(bindingService.bind(user, firstRequest, "device-bind-first"))
                .isEqualTo(first);

        assertThat(bindingService.authorizationCheck(user, firstFingerprint))
                .satisfies(check -> {
                    assertThat(check.authorized()).isTrue();
                    assertThat(check.status())
                            .isEqualTo(ClientDeviceResponses.BindingStatus.ACTIVE);
                });
        assertThat(bindingService.loginDevices(user)).singleElement().satisfies(record -> {
            assertThat(record.bindingId()).isEqualTo(first.bindingId());
            assertThat(record.current()).isTrue();
        });

        final var conflictBinding = bindingService.bind(user,
                new ClientDeviceRequests.Bind(secondFingerprint, false),
                "device-bind-conflict");
        assertThat(conflictBinding.status())
                .isEqualTo(ClientDeviceResponses.BindingStatus.CONFLICT);
        assertThat(bindingService.conflict(user)).satisfies(conflict -> {
            assertThat(conflict.currentDevice().maskedSerialNumber()).contains("***");
            assertThat(conflict.boundDevice().maskedSerialNumber()).contains("***");
        });

        final ClientDeviceRequests.Unbind unbind = new ClientDeviceRequests.Unbind(
                first.bindingId(), "用户更换 U 盘");
        bindingService.unbind(user, unbind, "device-unbind-first");
        bindingService.unbind(user, unbind, "device-unbind-first");
        assertThat(bindingService.current(user).status())
                .isEqualTo(ClientDeviceResponses.BindingStatus.UNBOUND);

        final var second = bindingService.bind(user,
                new ClientDeviceRequests.Bind(secondFingerprint, false),
                "device-bind-second");
        assertThat(second.status()).isEqualTo(ClientDeviceResponses.BindingStatus.ACTIVE);
        assertThat(second.bindingId()).isNotEqualTo(first.bindingId());
    }

    private UserPrincipal createUser() {
        final String publicId = publicIdGenerator.generate();
        final String phone = "18" + publicId.substring(0, 24);
        assertThat(userAccountMapper.insertPhoneUser(new PhoneUserCreation(
                publicId, phone, UserStatus.ACTIVE))).isEqualTo(1);
        final UserAuthenticationRecord user = userAccountMapper.findByPhone(phone);
        return new UserPrincipal(
                user.id(), 0, user.publicId(), publicIdGenerator.generate(),
                OffsetDateTime.now().plusHours(1));
    }

    private void registerDevice(String fingerprint, String batch) {
        final String publicId = publicIdGenerator.generate();
        assertThat(bindingMapper.insertDevice(new UsbDeviceCreation(
                publicId, "FACTORY-" + batch + "-" + publicId,
                tokenGenerator.hash(fingerprint), "TEST-" + batch,
                DeviceStatus.PENDING_ACTIVATION))).isEqualTo(1);
    }
}
