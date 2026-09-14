package com.dongclaw.backend.module.boot.service;

import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.UserPrincipal;
import com.dongclaw.backend.module.boot.model.BootSelfCheckModels;
import com.dongclaw.backend.module.user.model.enums.UserStatus;
import com.dongclaw.backend.module.userauth.mapper.UserAccountMapper;
import com.dongclaw.backend.module.userauth.model.account.PhoneUserCreation;
import com.dongclaw.backend.module.userauth.model.account.UserAuthenticationRecord;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Transactional
class BootSelfCheckIntegrationTest {

    @Autowired
    private BootSelfCheckService selfCheckService;
    @Autowired
    private UserAccountMapper userAccountMapper;
    @Autowired
    private Validator validator;

    private final PublicIdGenerator publicIdGenerator = new PublicIdGenerator();

    @Test
    void shouldMergeLocalChecksWithRealAccountDeviceAndTaskState() {
        final UserPrincipal principal = createUser();
        final List<BootSelfCheckModels.LocalResult> local = localResults();

        final BootSelfCheckModels.Report report = selfCheckService.check(
                principal, new BootSelfCheckModels.Request(null, local));

        assertThat(report.items()).hasSize(BootSelfCheckModels.LOCAL_RESULT_COUNT + 1);
        assertThat(report.items())
                .filteredOn(item -> item.key() == BootSelfCheckModels.ItemKey.DEVICE_AUTHORIZATION)
                .singleElement()
                .satisfies(item -> assertThat(item.state())
                        .isEqualTo(BootSelfCheckModels.State.FAILED));
        assertThat(report.capabilities())
                .filteredOn(capability -> capability.key().equals("DEVICE_AUTHORIZATION"))
                .singleElement()
                .satisfies(capability -> assertThat(capability.available()).isFalse());
        assertThat(report.allPassed()).isFalse();
        assertThat(report.diagnosticText()).contains("DEVICE_AUTHORIZATION=FAILED");
    }

    @Test
    void shouldAuthorizeLicenseBeforeLoginWithoutAccountItems() {
        final String fingerprint = "a".repeat(64);
        final List<BootSelfCheckModels.LocalResult> local = localResults();

        final BootSelfCheckModels.Report report = selfCheckService.check(
                null, new BootSelfCheckModels.Request(fingerprint, local));

        assertThat(report.items())
                .filteredOn(item -> item.key() == BootSelfCheckModels.ItemKey.NETWORK_SERVICE)
                .singleElement()
                .satisfies(item -> assertThat(item.state())
                        .isEqualTo(BootSelfCheckModels.State.PASSED));
        assertThat(report.items()).hasSize(BootSelfCheckModels.LOCAL_RESULT_COUNT + 1);
        assertThat(report.items()).extracting(BootSelfCheckModels.Item::label)
                .doesNotContain("本地数据库", "账号服务", "未完成任务恢复");
        assertThat(report.items()).first()
                .satisfies(item -> {
                    assertThat(item.key()).isEqualTo(BootSelfCheckModels.ItemKey.DEVICE_AUTHORIZATION);
                    assertThat(item.state()).isEqualTo(BootSelfCheckModels.State.PASSED);
                });
        assertThat(report.allPassed()).isTrue();
    }

    @Test
    void shouldAcceptAllLocalSelfCheckResults() {
        final BootSelfCheckModels.Request request =
                new BootSelfCheckModels.Request(null, localResults());

        assertThat(request.localResults())
                .hasSize(BootSelfCheckModels.LOCAL_RESULT_COUNT);
        assertThat(validator.validate(request)).isEmpty();
    }

    private BootSelfCheckModels.LocalResult local(BootSelfCheckModels.ItemKey key) {
        return new BootSelfCheckModels.LocalResult(
                key, BootSelfCheckModels.State.PASSED, "本地测试通过");
    }

    private List<BootSelfCheckModels.LocalResult> localResults() {
        return List.of(
                local(BootSelfCheckModels.ItemKey.DEVICE_AUTHORIZATION),
                local(BootSelfCheckModels.ItemKey.PORTABLE_ROOT),
                local(BootSelfCheckModels.ItemKey.WORKSPACE_WRITABLE),
                local(BootSelfCheckModels.ItemKey.RESULT_STORAGE),
                local(BootSelfCheckModels.ItemKey.FREE_SPACE),
                local(BootSelfCheckModels.ItemKey.CLIENT_COMPONENTS),
                local(BootSelfCheckModels.ItemKey.FILE_INTEGRITY),
                local(BootSelfCheckModels.ItemKey.PYTHON_RUNTIME),
                local(BootSelfCheckModels.ItemKey.RIPGREP),
                local(BootSelfCheckModels.ItemKey.OFFICE_PYTHON_PACKAGES),
                local(BootSelfCheckModels.ItemKey.MEDIA_TOOLS),
                local(BootSelfCheckModels.ItemKey.TOOL_INTEGRITY));
    }

    private UserPrincipal createUser() {
        final String publicId = publicIdGenerator.generate();
        assertThat(userAccountMapper.insertPhoneUser(new PhoneUserCreation(
                publicId, "13500113500", UserStatus.ACTIVE))).isEqualTo(1);
        final UserAuthenticationRecord user = userAccountMapper.findByPhone("13500113500");
        return new UserPrincipal(
                user.id(), 1, user.publicId(), publicIdGenerator.generate(),
                OffsetDateTime.now().plusHours(1));
    }
}
