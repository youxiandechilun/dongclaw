package com.dongclaw.backend.module.assistant.service.custom;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.common.web.UserPrincipal;
import com.dongclaw.backend.module.assistant.mapper.AssistantWizardMapper;
import com.dongclaw.backend.module.assistant.model.custom.AssistantWizardCommands;
import com.dongclaw.backend.module.assistant.model.custom.AssistantWizardSessionRecord;
import com.dongclaw.backend.module.assistant.model.custom.RoleUpdatedBy;
import com.dongclaw.backend.module.assistant.model.request.custom.CreateCustomAssistantRequest;
import com.dongclaw.backend.module.assistant.model.request.custom.DeleteCustomAssistantRequest;
import com.dongclaw.backend.module.assistant.model.request.custom.UpdateRoleInstructionRequest;
import com.dongclaw.backend.module.assistant.service.custom.metrics.CustomAssistantMetricsService;
import com.dongclaw.backend.module.auth.mapper.AdminAccountMapper;
import com.dongclaw.backend.module.auth.model.enums.AdminStatus;
import com.dongclaw.backend.module.auth.model.record.AdminAccountCreation;
import com.dongclaw.backend.module.auth.model.record.AdminAccountRecord;
import com.dongclaw.backend.module.avatar.model.request.admin.AvatarGroupBatchUpdateRequest;
import com.dongclaw.backend.module.avatar.model.request.admin.AvatarSettingsUpdateRequest;
import com.dongclaw.backend.module.avatar.service.AvatarGroupService;
import com.dongclaw.backend.module.avatar.service.AvatarResourceAdminService;
import com.dongclaw.backend.module.avatar.service.AvatarSettingsService;
import com.dongclaw.backend.module.user.model.enums.UserStatus;
import com.dongclaw.backend.module.userauth.mapper.UserAccountMapper;
import com.dongclaw.backend.module.userauth.model.account.PhoneUserCreation;
import com.dongclaw.backend.module.userauth.model.account.UserAuthenticationRecord;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.annotation.Transactional;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.OffsetDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class CustomAssistantIntegrationTest {

    @Autowired
    private CustomAssistantService assistantService;
    @Autowired
    private AssistantNameService nameService;
    @Autowired
    private AssistantWizardMapper wizardMapper;
    @Autowired
    private CustomAssistantMetricsService metricsService;
    @Autowired
    private AvatarSettingsService avatarSettingsService;
    @Autowired
    private AvatarGroupService avatarGroupService;
    @Autowired
    private AvatarResourceAdminService avatarResourceService;
    @Autowired
    private AdminAccountMapper adminAccountMapper;
    @Autowired
    private UserAccountMapper userAccountMapper;

    private final PublicIdGenerator ids = new PublicIdGenerator();
    private AdminPrincipal administrator;
    private UserPrincipal user;
    private String avatarId;

    @BeforeEach
    void setUp() {
        administrator = createAdministrator();
        user = createUser();
        avatarId = createAvatar();
    }

    @Test
    void shouldCreateReplayVersionRoleAndDeleteWithConfirmation() {
        final String wizardId = completedWizard(user, "dong法务通");
        final CreateCustomAssistantRequest request = new CreateCustomAssistantRequest(
                wizardId, "dong法务通", avatarId);

        final var created = assistantService.create(user, request, "custom-create-key");
        final var replay = assistantService.create(user, request, "custom-create-key");
        assertThat(replay.assistantId()).isEqualTo(created.assistantId());
        assertThat(created.name()).isEqualTo("dong法务通");
        assertThat(created.roleSummary()).isEqualTo("企业合同审阅助手");
        assertThat(created.installedSkillCount()).isZero();
        assertThat(assistantService.list(user)).singleElement()
                .satisfies(item -> assertThat(item.assistantId())
                        .isEqualTo(created.assistantId()));
        assertThat(nameService.check(user.userId(), "dong法务通").valid()).isFalse();
        assertBusinessCode(
                () -> assistantService.create(
                        user,
                        new CreateCustomAssistantRequest(
                                wizardId, "dong另一个", avatarId),
                        "custom-create-key"),
                BusinessCode.COMMON_IDEMPOTENCY_CONFLICT);

        final var initialRole = assistantService.role(user, created.assistantId());
        assertThat(initialRole.version()).isEqualTo("1");
        assertThat(initialRole.lastUpdatedBy()).isEqualTo(RoleUpdatedBy.AI_WIZARD);
        assertThat(initialRole.roleInstruction()).isEqualTo("谨慎审阅合同并标注风险。");
        assertThat(initialRole.capableTasks()).containsExactly("识别合同风险");
        assertThat(initialRole.examples()).singleElement().satisfies(example -> {
            assertThat(example.userMessage()).isEqualTo("请检查违约条款");
            assertThat(example.assistantReply()).isEqualTo("请提供合同正文和业务背景");
        });
        assertThat(metricsService.metrics()).singleElement().satisfies(metric -> {
            assertThat(Long.parseLong(metric.value())).isPositive();
            assertThat(metric.avatarCost()).isNull();
        });
        final var updatedRole = assistantService.updateRole(
                user, created.assistantId(), new UpdateRoleInstructionRequest(
                        "审阅合同，逐条说明风险和修改建议。",
                        "MARKDOWN",
                        List.of(new UpdateRoleInstructionRequest.Example(
                                "请审阅这份采购合同。", "请提供合同正文，我会逐条标注。")),
                        initialRole.version()));
        assertThat(updatedRole.version()).isEqualTo("2");
        assertThat(updatedRole.lastUpdatedBy()).isEqualTo(RoleUpdatedBy.USER_EDIT);
        assertThat(updatedRole.examples()).singleElement()
                .satisfies(example -> {
                    assertThat(example.userMessage()).isEqualTo("请审阅这份采购合同。");
                    assertThat(example.assistantReply())
                            .isEqualTo("请提供合同正文，我会逐条标注。");
                });
        assertBusinessCode(
                () -> assistantService.updateRole(
                        user, created.assistantId(), new UpdateRoleInstructionRequest(
                                "过期版本", "TEXT", List.of(), "1")),
                BusinessCode.COMMON_VERSION_CONFLICT);

        assertBusinessCode(
                () -> assistantService.delete(
                        user, created.assistantId(),
                        new DeleteCustomAssistantRequest(
                                created.assistantId(), "dong错误名称")),
                BusinessCode.COMMON_VALIDATION_FAILED);
        assistantService.delete(
                user, created.assistantId(),
                new DeleteCustomAssistantRequest(
                        created.assistantId(), "dong法务通"));
        assertThat(assistantService.list(user)).isEmpty();
        assertBusinessCode(
                () -> assistantService.detail(user, created.assistantId()),
                BusinessCode.CUSTOM_ASSISTANT_NOT_FOUND);
    }

    @Test
    void shouldEnforceNameRulesWizardOwnershipAndAvatarAvailability() {
        assertThat(nameService.check(user.userId(), "小秘书").valid()).isFalse();
        assertThat(nameService.check(user.userId(), "dong官方客服").valid()).isFalse();
        assertThat(nameService.check(user.userId(), "dong学习搭子").valid()).isTrue();

        final UserPrincipal otherUser = createUser();
        final String otherWizard = completedWizard(otherUser, "dong学习搭子");
        assertBusinessCode(
                () -> assistantService.create(
                        user,
                        new CreateCustomAssistantRequest(
                                otherWizard, "dong学习搭子", avatarId),
                        "foreign-wizard-key"),
                BusinessCode.ASSISTANT_WIZARD_NOT_FOUND);
        final String ownWizard = completedWizard(user, "dong学习搭子");
        assertBusinessCode(
                () -> assistantService.create(
                        user,
                        new CreateCustomAssistantRequest(
                                ownWizard, "dong学习搭子", ids.generate()),
                        "missing-avatar-key"),
                BusinessCode.AVATAR_RESOURCE_NOT_FOUND);
    }

    private String completedWizard(UserPrincipal principal, String name) {
        final String publicId = ids.generate();
        assertThat(wizardMapper.insert(new AssistantWizardCommands.CreateSession(
                publicId, principal.userId(), 20, 1,
                OffsetDateTime.now().plusHours(2)))).isEqualTo(1);
        final AssistantWizardSessionRecord session =
                wizardMapper.findOwnedForUpdate(principal.userId(), publicId);
        assertThat(wizardMapper.insertRoleItem(new AssistantWizardCommands.RoleItem(
                session.id(), "CAPABLE_TASK", 0, "识别合同风险"))).isEqualTo(1);
        assertThat(wizardMapper.insertRoleExample(new AssistantWizardCommands.RoleExample(
                session.id(), "请检查违约条款", "请提供合同正文和业务背景", 0)))
                .isEqualTo(1);
        assertThat(wizardMapper.complete(new AssistantWizardCommands.CompleteSession(
                session.id(), session.version(), name,
                "谨慎审阅合同并标注风险。", "企业合同审阅助手",
                "专业、克制", "DOCX", "先询问背景再审阅",
                OffsetDateTime.now()))).isEqualTo(1);
        return publicId;
    }

    private String createAvatar() {
        avatarSettingsService.update(new AvatarSettingsUpdateRequest(
                        List.of("image/png"), "1048576",
                        16, 64, 16, 64, 5, null, null),
                administrator, "127.0.0.81");
        final String groupId = avatarGroupService.update(
                        new AvatarGroupBatchUpdateRequest(List.of(
                                new AvatarGroupBatchUpdateRequest.Item(
                                        null, "自定义助手头像", 1, true, null))),
                        administrator, "127.0.0.81")
                .getFirst().groupId();
        return avatarResourceService.upload(
                "自定义助手头像", 1,
                pngFile(), administrator, "127.0.0.81").avatarId();
    }

    private AdminPrincipal createAdministrator() {
        final String publicId = ids.generate();
        final String username = "custom-assistant-test-" + publicId;
        assertThat(adminAccountMapper.insert(new AdminAccountCreation(
                publicId, username, "$2a$12$custom.assistant.integration.hash",
                "自定义助手集成测试管理员", AdminStatus.ACTIVE))).isEqualTo(1);
        final AdminAccountRecord account = adminAccountMapper.findByUsername(username);
        return new AdminPrincipal(
                account.id(), 0, account.publicId(), account.displayName(),
                "custom-assistant-integration-token",
                OffsetDateTime.now().plusHours(1));
    }

    private UserPrincipal createUser() {
        final String publicId = ids.generate();
        final String phone = "13" + publicId.substring(0, 24);
        assertThat(userAccountMapper.insertPhoneUser(new PhoneUserCreation(
                publicId, phone, UserStatus.ACTIVE))).isEqualTo(1);
        final UserAuthenticationRecord account = userAccountMapper.findByPhone(phone);
        return new UserPrincipal(
                account.id(), 0, account.publicId(), ids.generate(),
                OffsetDateTime.now().plusHours(1));
    }

    private MockMultipartFile pngFile() {
        final BufferedImage image = new BufferedImage(
                32, 32, BufferedImage.TYPE_INT_ARGB);
        for (int x = 0; x < image.getWidth(); x++) {
            for (int y = 0; y < image.getHeight(); y++) {
                image.setRGB(x, y, Color.ORANGE.getRGB());
            }
        }
        try (ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            ImageIO.write(image, "png", output);
            return new MockMultipartFile(
                    "file", "avatar.dat", "application/octet-stream",
                    output.toByteArray());
        } catch (IOException exception) {
            throw new IllegalStateException("测试 PNG 构造失败", exception);
        }
    }

    private void assertBusinessCode(Runnable action, String code) {
        assertThatThrownBy(action::run)
                .isInstanceOfSatisfying(BusinessException.class,
                        exception -> assertThat(exception.code()).isEqualTo(code));
    }
}
