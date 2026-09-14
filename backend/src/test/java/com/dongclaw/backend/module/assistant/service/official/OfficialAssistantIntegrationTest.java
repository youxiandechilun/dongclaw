package com.dongclaw.backend.module.assistant.service.official;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.api.SortDirection;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.module.ai.model.billing.PointBillingRuleRecord;
import com.dongclaw.backend.module.ai.model.route.AiSceneRouteRecord;
import com.dongclaw.backend.module.ai.service.billing.PointBillingRuleService;
import com.dongclaw.backend.module.ai.service.route.AiSceneRouteService;
import com.dongclaw.backend.module.assistant.model.official.OfficialAssistantStatus;
import com.dongclaw.backend.module.assistant.model.request.official.OfficialAssistantCreateRequest;
import com.dongclaw.backend.module.assistant.model.request.official.OfficialAssistantOrderUpdateRequest;
import com.dongclaw.backend.module.assistant.model.request.official.OfficialAssistantUpdateRequest;
import com.dongclaw.backend.module.assistant.mapper.OfficialAssistantManifestMapper;
import com.dongclaw.backend.module.assistant.service.manifest.OfficialAssistantManifestService;
import com.dongclaw.backend.module.auth.mapper.AdminAccountMapper;
import com.dongclaw.backend.module.auth.model.enums.AdminStatus;
import com.dongclaw.backend.module.auth.model.record.AdminAccountCreation;
import com.dongclaw.backend.module.auth.model.record.AdminAccountRecord;
import com.dongclaw.backend.module.avatar.model.request.admin.AvatarGroupBatchUpdateRequest;
import com.dongclaw.backend.module.avatar.model.request.admin.AvatarSettingsUpdateRequest;
import com.dongclaw.backend.module.avatar.service.AvatarGroupService;
import com.dongclaw.backend.module.avatar.service.AvatarSettingsService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@SpringBootTest
@Transactional
class OfficialAssistantIntegrationTest {

    @Autowired
    private OfficialAssistantService assistantService;
    @Autowired
    private OfficialAssistantImportService importService;
    @Autowired
    private AdminAccountMapper adminAccountMapper;
    @Autowired
    private OfficialAssistantManifestService manifestService;
    @Autowired
    private OfficialAssistantManifestMapper manifestMapper;
    @Autowired
    private AvatarSettingsService avatarSettingsService;
    @Autowired
    private AvatarGroupService avatarGroupService;

    @MockitoBean
    private AiSceneRouteService routeService;
    @MockitoBean
    private PointBillingRuleService billingRuleService;

    private final PublicIdGenerator publicIdGenerator = new PublicIdGenerator();

    @Test
    void shouldCreatePublishAndVersionOfficialAssistant() {
        final AdminPrincipal principal = createAdministrator();
        final long initialManifestVersion = manifestMapper.maxVersionForUpdate();
        stubExecutionConfiguration();
        final var created = assistantService.create(new OfficialAssistantCreateRequest(
                        "OFFICIAL_WRITER", "dong写作", "协助正式写作", "只处理写作任务。",
                        "请告诉我需要写什么。", "GENERAL_TEXT", "TEXT_STANDARD",
                        "https://assets.example.test/assistants/writer.png", 1, 10),
                principal, "127.0.0.61");

        assertThat(created.status()).isEqualTo(OfficialAssistantStatus.DRAFT);
        final var first = assistantService.publish(
                created.assistantId(), principal, "127.0.0.61");
        assertThat(first.status()).isEqualTo(OfficialAssistantStatus.ACTIVE);
        assertThat(first.configurationVersion()).isEqualTo("1");
        final var firstManifest = manifestService.publish(
                "manifest-publish-v1", principal, "127.0.0.61");
        assertThat(firstManifest.manifestVersion())
                .isEqualTo(Long.toString(initialManifestVersion + 1));
        assertThat(manifestService.publish(
                "manifest-publish-v1", principal, "127.0.0.61").manifestId())
                .isEqualTo(firstManifest.manifestId());

        final var secondDraft = assistantService.update(
                created.assistantId(), new OfficialAssistantUpdateRequest(
                        "dong写作", "协助正式写作与润色", "只处理写作和润色任务。",
                        "请告诉我需要写什么。", "GENERAL_TEXT", "TEXT_STANDARD",
                        "https://assets.example.test/assistants/writer-v2.png", 2, 10,
                        Long.parseLong(first.version())),
                principal, "127.0.0.61");
        assertThat(secondDraft.status()).isEqualTo(OfficialAssistantStatus.DRAFT);
        assertThat(secondDraft.configurationVersion()).isEqualTo("2");

        final var second = assistantService.publish(
                created.assistantId(), principal, "127.0.0.61");
        assertThat(second.status()).isEqualTo(OfficialAssistantStatus.ACTIVE);
        assertThat(second.roleSummary()).isEqualTo("协助正式写作与润色");
        assertThat(manifestService.publish(
                "manifest-publish-v2", principal, "127.0.0.61").manifestVersion())
                .isEqualTo(Long.toString(initialManifestVersion + 2));
        assertThat(manifestService.catalog().assistants())
                .filteredOn(item -> item.assistantId().equals(created.assistantId()))
                .singleElement()
                .satisfies(item -> assertThat(item.roleSummary()).isEqualTo("协助正式写作与润色"));
        assertThat(manifestService.rollback(
                "manifest-rollback-v1", principal, "127.0.0.61").manifestVersion())
                .isEqualTo(Long.toString(initialManifestVersion + 3));
        assertThat(manifestService.catalog().assistants())
                .filteredOn(item -> item.assistantId().equals(created.assistantId()))
                .singleElement()
                .satisfies(item -> assertThat(item.roleSummary()).isEqualTo("协助正式写作"));
        assertThat(assistantService.page(new PageQuery(
                1, 20, "sortOrder", SortDirection.ASC)).items())
                .filteredOn(item -> item.assistantId().equals(created.assistantId()))
                .singleElement()
                .satisfies(item -> assertThat(item.configurationVersion()).isEqualTo("2"));
    }

    @Test
    void shouldUploadRealAvatarAndUpdateOrderAtomically() {
        final AdminPrincipal principal = createAdministrator();
        stubExecutionConfiguration();
        configureAvatarUpload(principal);
        final var firstDraft = assistantService.create(assistantRequest(
                "OFFICIAL_IMAGE", "dong图片", 10), principal, "127.0.0.62");
        final var firstActive = assistantService.publish(
                firstDraft.assistantId(), principal, "127.0.0.62");

        final var avatarDraft = assistantService.uploadAvatar(
                firstActive.assistantId(),
                Long.parseLong(firstActive.version()), pngFile(),
                principal, "127.0.0.62");
        assertThat(avatarDraft.status()).isEqualTo(OfficialAssistantStatus.DRAFT);
        assertThat(avatarDraft.configurationVersion()).isEqualTo("2");
        assertThat(avatarDraft.avatarUrl()).matches(
                "/api/public/v1/avatar-resources/[0-9A-HJKMNP-TV-Z]{26}/content");

        final var second = assistantService.create(assistantRequest(
                "OFFICIAL_TABLE", "dong表格", 20), principal, "127.0.0.62");
        final var ordered = assistantService.updateOrder(
                new OfficialAssistantOrderUpdateRequest(List.of(
                        new OfficialAssistantOrderUpdateRequest.Item(
                                firstActive.assistantId(), 2,
                                Long.parseLong(avatarDraft.version())),
                        new OfficialAssistantOrderUpdateRequest.Item(
                                second.assistantId(), 1,
                                Long.parseLong(second.version())))),
                principal, "127.0.0.62");

        assertThat(ordered).extracting(item -> item.sortOrder())
                .containsExactly(2, 1);
    }

    @Test
    void shouldImportAndPersistMultipleBuiltInSkills() {
        final AdminPrincipal principal = createAdministrator();
        configureAvatarUpload(principal);
        stubExecutionConfiguration();

        final var imported = importService.importDraft(
                "GENERAL_TEXT", "TEXT_STANDARD", 3,
                List.of(
                        skillFile("OFFICIAL_WRITING", "dong写作", "负责写作", "你好，请告诉我写作要求。", "执行正式写作任务。"),
                        skillFile("网页研究", "检索公开资料", null, "检索并交叉验证公开来源。")),
                pngFile(), principal, "127.0.0.63");

        assertThat(imported.code()).isEqualTo("OFFICIAL_WRITING");
        assertThat(imported.builtInSkillCount()).isEqualTo(2);
        assertThat(imported.roleInstruction())
                .contains("执行正式写作任务。")
                .contains("## 内置 Skill：网页研究")
                .contains("检索并交叉验证公开来源。");

        final var active = assistantService.publish(
                imported.assistantId(), principal, "127.0.0.63");
        final var edited = assistantService.update(
                imported.assistantId(), new OfficialAssistantUpdateRequest(
                        active.name(), active.roleSummary(), active.roleInstruction(),
                        active.greeting(), active.sceneCode(), active.billingRuleKey(),
                        active.avatarUrl(), Long.parseLong(active.avatarResourceVersion()),
                        active.sortOrder(), Long.parseLong(active.version())),
                principal, "127.0.0.63");
        assertThat(edited.builtInSkills()).extracting(item -> item.name())
                .containsExactly("dong写作", "网页研究");

        final var replaced = importService.replaceSkills(
                imported.assistantId(), Long.parseLong(edited.version()),
                List.of(skillFile("内容校验", "核对内容", null, "检查关键事实。")),
                principal, "127.0.0.63");
        assertThat(replaced.builtInSkillCount()).isEqualTo(1);
        assertThat(replaced.builtInSkills()).extracting(item -> item.name())
                .containsExactly("内容校验");
        assertThat(replaced.roleInstruction()).isEqualTo("检查关键事实。");
    }

    private OfficialAssistantCreateRequest assistantRequest(
            String code, String name, int sortOrder) {
        return new OfficialAssistantCreateRequest(
                code, name, "协助处理任务", "只处理明确授权的任务。",
                "请告诉我需要处理什么。", "GENERAL_TEXT", "TEXT_STANDARD",
                "https://assets.example.test/assistants/default.png", 1, sortOrder);
    }

    private MockMultipartFile pngFile() {
        final BufferedImage image = new BufferedImage(
                32, 32, BufferedImage.TYPE_INT_ARGB);
        for (int x = 0; x < image.getWidth(); x++) {
            for (int y = 0; y < image.getHeight(); y++) {
                image.setRGB(x, y, Color.BLUE.getRGB());
            }
        }
        try (ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            ImageIO.write(image, "png", output);
            return new MockMultipartFile(
                    "file", "official.png", "image/png", output.toByteArray());
        } catch (IOException exception) {
            throw new IllegalStateException("测试 PNG 构造失败", exception);
        }
    }

    private MockMultipartFile skillFile(
            String name, String description, String greeting, String instruction) {
        return skillFile(null, name, description, greeting, instruction);
    }

    private MockMultipartFile skillFile(
            String code, String name, String description, String greeting, String instruction) {
        final String codeLine = code == null ? "" : "code: " + code + "\n";
        final String greetingLine = greeting == null ? "" : "greeting: " + greeting + "\n";
        final String markdown = "---\n" + codeLine + "name: " + name + "\ndescription: " + description
                + "\n" + greetingLine + "---\n" + instruction + "\n";
        return new MockMultipartFile(
                "skillFiles", "SKILL.md", "text/markdown",
                markdown.getBytes(StandardCharsets.UTF_8));
    }

    private void configureAvatarUpload(AdminPrincipal principal) {
        avatarSettingsService.update(new AvatarSettingsUpdateRequest(
                        List.of("image/png"), "1048576", 16, 64,
                        16, 64, 5, null, null),
                principal, "127.0.0.62");
        avatarGroupService.update(
                new AvatarGroupBatchUpdateRequest(List.of(
                        new AvatarGroupBatchUpdateRequest.Item(
                                null, "官方 dong虾", 1, true, null))),
                principal, "127.0.0.62");
    }

    private void stubExecutionConfiguration() {
        final AiSceneRouteRecord route = mock(AiSceneRouteRecord.class);
        final PointBillingRuleRecord rule = mock(PointBillingRuleRecord.class);
        when(route.sceneCode()).thenReturn("GENERAL_TEXT");
        when(rule.sceneCode()).thenReturn("GENERAL_TEXT");
        when(routeService.requiredActiveBySceneCode("GENERAL_TEXT")).thenReturn(route);
        when(billingRuleService.requiredActiveByRuleKey("TEXT_STANDARD")).thenReturn(rule);
    }

    private AdminPrincipal createAdministrator() {
        final String publicId = publicIdGenerator.generate();
        final String username = "assistant-test-" + publicId;
        assertThat(adminAccountMapper.insert(new AdminAccountCreation(
                publicId, username, "$2a$12$assistant.integration.hash",
                "助手集成测试管理员", AdminStatus.ACTIVE))).isEqualTo(1);
        final AdminAccountRecord account = adminAccountMapper.findByUsername(username);
        return new AdminPrincipal(
                account.id(), 0, account.publicId(), account.displayName(),
                "assistant-integration-token", OffsetDateTime.now().plusHours(1));
    }
}
