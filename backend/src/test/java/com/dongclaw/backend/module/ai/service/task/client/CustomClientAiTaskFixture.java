package com.dongclaw.backend.module.ai.service.task.client;

import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.common.web.UserPrincipal;
import com.dongclaw.backend.module.assistant.mapper.AssistantWizardMapper;
import com.dongclaw.backend.module.assistant.model.custom.AssistantWizardCommands;
import com.dongclaw.backend.module.assistant.model.custom.AssistantWizardSessionRecord;
import com.dongclaw.backend.module.assistant.model.request.custom.CreateCustomAssistantRequest;
import com.dongclaw.backend.module.assistant.service.custom.CustomAssistantService;
import com.dongclaw.backend.module.avatar.model.request.admin.AvatarGroupBatchUpdateRequest;
import com.dongclaw.backend.module.avatar.model.request.admin.AvatarSettingsUpdateRequest;
import com.dongclaw.backend.module.avatar.service.AvatarGroupService;
import com.dongclaw.backend.module.avatar.service.AvatarResourceAdminService;
import com.dongclaw.backend.module.avatar.service.AvatarSettingsService;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.stereotype.Component;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@Component
public class CustomClientAiTaskFixture {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");
    private static final String TEST_IP = "127.0.0.82";

    private final AssistantWizardMapper wizardMapper;
    private final CustomAssistantService assistantService;
    private final AvatarSettingsService avatarSettingsService;
    private final AvatarGroupService avatarGroupService;
    private final AvatarResourceAdminService avatarResourceService;
    private final PublicIdGenerator publicIdGenerator;

    CustomClientAiTaskFixture(
            AssistantWizardMapper wizardMapper,
            CustomAssistantService assistantService,
            AvatarSettingsService avatarSettingsService,
            AvatarGroupService avatarGroupService,
            AvatarResourceAdminService avatarResourceService,
            PublicIdGenerator publicIdGenerator) {
        this.wizardMapper = wizardMapper;
        this.assistantService = assistantService;
        this.avatarSettingsService = avatarSettingsService;
        this.avatarGroupService = avatarGroupService;
        this.avatarResourceService = avatarResourceService;
        this.publicIdGenerator = publicIdGenerator;
    }

    public String create(
            AdminPrincipal administrator,
            UserPrincipal user,
            String sceneCode,
            String billingRuleKey) {
        final String avatarId = createAvatar(administrator);
        final String wizardPublicId = publicIdGenerator.generate();
        final OffsetDateTime now = OffsetDateTime.now(BUSINESS_ZONE);
        assertThat(wizardMapper.insert(new AssistantWizardCommands.CreateSession(
                wizardPublicId, user.userId(), 0, 1,
                null, null, 5, 2_048, 120,
                sceneCode, billingRuleKey, now.plusHours(2)))).isEqualTo(1);
        AssistantWizardSessionRecord wizard =
                wizardMapper.findOwnedForUpdate(user.userId(), wizardPublicId);
        assertThat(wizardMapper.claimReply(
                wizard.id(), wizard.version(), 5, now)).isEqualTo(1);
        wizard = wizardMapper.findOwnedForUpdate(user.userId(), wizardPublicId);
        assertThat(wizardMapper.insertRoleItem(new AssistantWizardCommands.RoleItem(
                wizard.id(), "CAPABLE_TASK", 0, "处理自定义任务"))).isEqualTo(1);
        assertThat(wizardMapper.finishReply(new AssistantWizardCommands.FinishReply(
                wizard.id(), wizard.version(), "NAME",
                "只处理当前用户的自定义任务。", "请发送自定义任务。",
                "用户自定义任务助手", "专业、简洁", "TEXT", "直接处理")))
                .isEqualTo(1);
        return assistantService.create(
                user,
                new CreateCustomAssistantRequest(
                        wizardPublicId, "dong自定义任务", avatarId),
                "custom-task-assistant-key").assistantId();
    }

    private String createAvatar(AdminPrincipal administrator) {
        avatarSettingsService.update(new AvatarSettingsUpdateRequest(
                        List.of("image/png"), "1048576",
                        16, 64, 16, 64, 5, null, null),
                administrator, TEST_IP);
        final String groupId = avatarGroupService.update(
                        new AvatarGroupBatchUpdateRequest(List.of(
                                new AvatarGroupBatchUpdateRequest.Item(
                                        null, "任务测试头像", 1, true, null))),
                        administrator, TEST_IP)
                .getFirst().groupId();
        return avatarResourceService.upload(
                "任务测试头像", 1, pngFile(),
                administrator, TEST_IP).avatarId();
    }

    private MockMultipartFile pngFile() {
        final BufferedImage image = new BufferedImage(
                32, 32, BufferedImage.TYPE_INT_ARGB);
        for (int x = 0; x < image.getWidth(); x++) {
            for (int y = 0; y < image.getHeight(); y++) {
                image.setRGB(x, y, Color.CYAN.getRGB());
            }
        }
        try (ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            ImageIO.write(image, "png", output);
            return new MockMultipartFile(
                    "file", "custom-task.png", "image/png", output.toByteArray());
        } catch (IOException exception) {
            throw new IllegalStateException("测试 PNG 构造失败", exception);
        }
    }
}
