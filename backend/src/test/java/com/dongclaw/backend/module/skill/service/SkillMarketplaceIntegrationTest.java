package com.dongclaw.backend.module.skill.service;

import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.common.web.UserPrincipal;
import com.dongclaw.backend.module.ai.model.billing.PointBillingRuleRecord;
import com.dongclaw.backend.module.ai.model.route.AiSceneRouteRecord;
import com.dongclaw.backend.module.ai.service.billing.PointBillingRuleService;
import com.dongclaw.backend.module.ai.service.route.AiSceneRouteService;
import com.dongclaw.backend.module.ai.service.task.client.CustomClientAiTaskFixture;
import com.dongclaw.backend.module.assistant.service.custom.CustomAssistantService;
import com.dongclaw.backend.module.assistant.model.request.official.OfficialAssistantCreateRequest;
import com.dongclaw.backend.module.assistant.service.official.OfficialAssistantService;
import com.dongclaw.backend.module.auth.mapper.AdminAccountMapper;
import com.dongclaw.backend.module.auth.model.enums.AdminStatus;
import com.dongclaw.backend.module.auth.model.record.AdminAccountCreation;
import com.dongclaw.backend.module.auth.model.record.AdminAccountRecord;
import com.dongclaw.backend.module.skill.model.enums.SkillPermissionLevel;
import com.dongclaw.backend.module.skill.model.enums.SkillStatus;
import com.dongclaw.backend.module.skill.model.query.ClientSkillQuery;
import com.dongclaw.backend.module.skill.model.request.admin.SkillCategoryCreateRequest;
import com.dongclaw.backend.module.skill.model.request.admin.SkillCreateRequest;
import com.dongclaw.backend.module.skill.model.request.admin.SkillVersionCreateRequest;
import com.dongclaw.backend.module.skill.model.request.client.SkillInstallRequests;
import com.dongclaw.backend.module.skill.service.admin.SkillAdminService;
import com.dongclaw.backend.module.skill.service.admin.SkillInstallationAdminQueryService;
import com.dongclaw.backend.module.skill.service.admin.SkillVersionAdminService;
import com.dongclaw.backend.module.skill.service.client.SkillCatalogService;
import com.dongclaw.backend.module.skill.service.client.SkillInstallationQueryService;
import com.dongclaw.backend.module.skill.service.client.SkillInstallationService;
import com.dongclaw.backend.module.user.model.enums.UserStatus;
import com.dongclaw.backend.module.userauth.mapper.UserAccountMapper;
import com.dongclaw.backend.module.userauth.model.account.PhoneUserCreation;
import com.dongclaw.backend.module.userauth.model.account.UserAuthenticationRecord;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.time.OffsetDateTime;
import java.util.Base64;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@SpringBootTest
@Transactional
class SkillMarketplaceIntegrationTest {

    @Autowired private SkillAdminService adminService;
    @Autowired private SkillVersionAdminService versionAdminService;
    @Autowired private SkillInstallationAdminQueryService adminInstallationQueryService;
    @Autowired private SkillCatalogService catalogService;
    @Autowired private SkillInstallationQueryService installationQueryService;
    @Autowired private SkillInstallationService installationService;
    @Autowired private CustomAssistantService customAssistantService;
    @Autowired private OfficialAssistantService officialAssistantService;
    @Autowired private CustomClientAiTaskFixture customAssistantFixture;
    @Autowired private AdminAccountMapper adminAccountMapper;
    @Autowired private UserAccountMapper userAccountMapper;

    @MockitoBean private AiSceneRouteService routeService;
    @MockitoBean private PointBillingRuleService billingRuleService;

    private final PublicIdGenerator publicIdGenerator = new PublicIdGenerator();

    @Test
    void shouldPublishSignedPackageAndInstallToOwnedAssistants() {
        final long skillTotalBefore = Long.parseLong(adminService.page(
                new com.dongclaw.backend.common.api.PageQuery(
                        1, 100, null, null)).total());
        final AdminPrincipal administrator = createAdministrator();
        final UserPrincipal user = createUser();
        stubOfficialAssistantExecutionConfiguration();
        final String assistantId = customAssistantFixture.create(
                administrator, user, "SKILL_TEST_SCENE", "SKILL_TEST_RULE");
        final String officialAssistantId = officialAssistantService.publish(
                officialAssistantService.create(new OfficialAssistantCreateRequest(
                                "OFFICIAL_SKILL_TEST", "dong官方多技能",
                                "验证官方助手多 Skill", "只处理已启用 Skill。",
                                "请发送任务。", "SKILL_TEST_SCENE", "SKILL_TEST_RULE",
                                "https://assets.example.test/official-skill.png", 1, 1),
                        administrator, "127.0.0.91").assistantId(),
                administrator, "127.0.0.91").assistantId();
        final var category = adminService.createCategory(
                new SkillCategoryCreateRequest("DOCUMENT_TOOLS", "文档工具", 1),
                administrator, "127.0.0.91");
        final var skill = adminService.create(new SkillCreateRequest(
                        "CONTRACT_REVIEW", category.categoryId(), "合同审阅",
                        "检查合同风险", "读取合同并输出结构化风险说明。", null,
                        "dongclaw", true, SkillPermissionLevel.MEDIUM),
                administrator, "127.0.0.91");
        final SignedPackage signedPackage = signedPackage();
        final var version = versionAdminService.register(
                skill.skillId(), versionRequest(signedPackage),
                new MockMultipartFile(
                        "file", "contract-review.zip", "application/zip",
                        signedPackage.content()),
                administrator, "127.0.0.91");
        assertThat(version.signatureStatus()).isEqualTo("VERIFIED");
        assertThat(versionAdminService.publish(
                skill.skillId(), version.versionId(), administrator, "127.0.0.91")
                .semanticVersion()).isEqualTo("1.0.0");

        final var assistantProfile = adminService.create(new SkillCreateRequest(
                        "OFFICIAL_ASSISTANT_PROFILE", category.categoryId(),
                        "dong官方多技能", "错误的官方助手大厅记录",
                        "官方助手不能作为 Skill 出现在大厅。", null,
                        "dongclaw", true, SkillPermissionLevel.MEDIUM),
                administrator, "127.0.0.91");
        final var assistantProfileVersion = versionAdminService.register(
                assistantProfile.skillId(), versionRequest(signedPackage),
                new MockMultipartFile(
                        "file", "assistant-profile.zip", "application/zip",
                        signedPackage.content()),
                administrator, "127.0.0.91");
        versionAdminService.publish(
                assistantProfile.skillId(), assistantProfileVersion.versionId(),
                administrator, "127.0.0.91");

        assertThat(adminService.page(new com.dongclaw.backend.common.api.PageQuery(
                1, 100, null, null)))
                .satisfies(page -> {
                    assertThat(page.total()).isEqualTo(
                            Long.toString(skillTotalBefore + 2));
                    assertThat(page.items()).filteredOn(
                            item -> item.skillId().equals(skill.skillId()))
                            .singleElement().satisfies(item -> assertThat(item.status())
                            .isEqualTo(SkillStatus.PUBLISHED));
                });
        assertThat(catalogService.categories(user.userId()).categories())
                .filteredOn(item -> item.categoryId().equals(category.categoryId()))
                .singleElement().satisfies(item -> assertThat(item.count()).isEqualTo(1));
        assertThat(catalogService.page(new ClientSkillQuery(
                user.userId(), 1, 20, "合同", category.categoryId(),
                "ALL", true)).items()).singleElement();
        assertThat(catalogService.page(new ClientSkillQuery(
                user.userId(), 1, 20, "dong官方多技能", category.categoryId(),
                "ALL", false)).items()).isEmpty();
        assertThat(catalogService.detail(user.userId(), skill.skillId()))
                .satisfies(detail -> {
                    assertThat(detail.signatureVerified()).isTrue();
                    assertThat(detail.tags()).containsExactly("合同", "审阅");
                    assertThat(detail.permissions()).singleElement();
                });
        assertThat(installationQueryService.targets(user.userId(), skill.skillId()))
                .extracting(target -> target.assistantId() + ':' + target.assistantType())
                .containsExactly(assistantId + ":CUSTOM");
        assertThatThrownBy(() -> installationQueryService.check(
                user.userId(), new SkillInstallRequests.Targets(
                        skill.skillId(), List.of(officialAssistantId))))
                .hasMessageContaining("Skill 只能安装到");

        final SkillInstallRequests.Targets installRequest =
                new SkillInstallRequests.Targets(
                        skill.skillId(), List.of(assistantId));
        assertThat(installationQueryService.check(user.userId(), installRequest).installable())
                .isTrue();
        final var installation = installationService.install(
                user.userId(), installRequest, "skill-install-key");
        assertThat(installationService.install(
                user.userId(), installRequest, "skill-install-key").installationId())
                .isEqualTo(installation.installationId());
        assertThat(installationQueryService.progress(
                user.userId(), installation.installationId()))
                .satisfies(progress -> {
                    assertThat(progress.state()).isEqualTo("RUNNING");
                    assertThat(progress.payload().steps()).hasSize(4);
                });
        assertThat(installationQueryService.packageContent(
                user.userId(), installation.installationId()).content())
                .isEqualTo(signedPackage.content());
        installationService.complete(
                user.userId(), installation.installationId(),
                new SkillInstallRequests.Complete(
                        version.packageDigest(), version.semanticVersion()));
        final var installedGroups = installationQueryService.installed(user.userId());
        assertThat(installedGroups).hasSize(1)
                .allSatisfy(group -> assertThat(group.skills()).singleElement()
                        .satisfies(installed -> {
                            assertThat(installed.skillId()).isEqualTo(skill.skillId());
                            assertThat(installed.enabled()).isTrue();
                        }));
        final var customGroup = installedGroups.stream()
                .filter(group -> group.assistantId().equals(assistantId)).findFirst().orElseThrow();
        final String installedId = customGroup.skills().getFirst().installationId();
        assertThat(customAssistantService.detail(user, assistantId).installedSkillCount())
                .isEqualTo(1);
        installationService.toggle(user.userId(), installedId, false);
        assertThat(installationQueryService.installed(user.userId()).getFirst()
                .skills().getFirst().enabled()).isFalse();
        installationService.toggle(user.userId(), installedId, true);
        installationService.uninstall(user.userId(), installedId);
        assertThat(installationQueryService.installed(user.userId())).isEmpty();
        assertThat(customAssistantService.detail(user, assistantId).installedSkillCount())
                .isZero();

        assertThat(adminService.pause(skill.skillId(), administrator, "127.0.0.91").status())
                .isEqualTo(SkillStatus.PAUSED);
        assertThat(adminService.remove(skill.skillId(), administrator, "127.0.0.91").status())
                .isEqualTo(SkillStatus.REMOVED);
    }

    private void stubOfficialAssistantExecutionConfiguration() {
        final AiSceneRouteRecord route = mock(AiSceneRouteRecord.class);
        final PointBillingRuleRecord rule = mock(PointBillingRuleRecord.class);
        when(route.sceneCode()).thenReturn("SKILL_TEST_SCENE");
        when(rule.sceneCode()).thenReturn("SKILL_TEST_SCENE");
        when(routeService.requiredActiveBySceneCode("SKILL_TEST_SCENE")).thenReturn(route);
        when(billingRuleService.requiredActiveByRuleKey("SKILL_TEST_RULE")).thenReturn(rule);
    }

    @Test
    void shouldUpdateCancelRestoreAndReplayBatchUpdates() {
        final AdminPrincipal administrator = createAdministrator();
        final UserPrincipal user = createUser();
        final String assistantId = customAssistantFixture.create(
                administrator, user, "SKILL_UPDATE_SCENE", "SKILL_UPDATE_RULE");
        final var category = adminService.createCategory(
                new SkillCategoryCreateRequest("UPDATE_TOOLS", "更新工具", 2),
                administrator, "127.0.0.92");
        final var skill = adminService.create(new SkillCreateRequest(
                        "UPDATABLE_REVIEW", category.categoryId(), "可更新审阅",
                        "验证 Skill 更新", "验证版本更新和取消恢复。", null,
                        "dongclaw", true, SkillPermissionLevel.MEDIUM),
                administrator, "127.0.0.92");

        final SignedPackage firstPackage = signedPackage("第一版");
        final var firstVersion = versionAdminService.register(
                skill.skillId(), versionRequest(firstPackage, "1.0.0", "第一版"),
                multipart(firstPackage, "review-1.0.0.zip"),
                administrator, "127.0.0.92");
        versionAdminService.publish(
                skill.skillId(), firstVersion.versionId(), administrator, "127.0.0.92");
        final var initialBatch = installationService.install(
                user.userId(), new SkillInstallRequests.Targets(
                        skill.skillId(), List.of(assistantId)), "update-install-key");
        installationService.complete(
                user.userId(), initialBatch.installationId(),
                new SkillInstallRequests.Complete(
                        firstVersion.packageDigest(), firstVersion.semanticVersion()));
        final String installedId = installationQueryService.installed(user.userId())
                .getFirst().skills().getFirst().installationId();
        installationService.toggle(user.userId(), installedId, false);

        final SignedPackage secondPackage = signedPackage("第二版");
        final var secondVersion = versionAdminService.register(
                skill.skillId(), versionRequest(secondPackage, "1.1.0", "第二版"),
                multipart(secondPackage, "review-1.1.0.zip"),
                administrator, "127.0.0.92");
        versionAdminService.publish(
                skill.skillId(), secondVersion.versionId(), administrator, "127.0.0.92");
        assertThat(installationQueryService.updateCheck(user.userId()).updatableCount())
                .isEqualTo(1);

        final String cancelledBatchId = installationService.update(
                user.userId(), installedId, "cancelled-update-key")
                .installationIds().getFirst();
        assertThat(installationQueryService.packageContent(
                user.userId(), cancelledBatchId).content()).isEqualTo(secondPackage.content());
        installationService.cancel(user.userId(), cancelledBatchId);
        assertThat(installationQueryService.installed(user.userId()).getFirst()
                .skills().getFirst()).satisfies(installed -> {
                    assertThat(installed.version()).isEqualTo("1.0.0");
                    assertThat(installed.latestVersion()).isEqualTo("1.1.0");
                    assertThat(installed.enabled()).isFalse();
                });

        final String secondBatchId = installationService.update(
                user.userId(), installedId, "completed-update-key")
                .installationIds().getFirst();
        installationService.complete(
                user.userId(), secondBatchId,
                new SkillInstallRequests.Complete(
                        secondVersion.packageDigest(), secondVersion.semanticVersion()));
        assertThat(installationQueryService.installed(user.userId()).getFirst()
                .skills().getFirst()).satisfies(installed -> {
                    assertThat(installed.version()).isEqualTo("1.1.0");
                    assertThat(installed.enabled()).isFalse();
                });

        final SignedPackage thirdPackage = signedPackage("第三版");
        final var thirdVersion = versionAdminService.register(
                skill.skillId(), versionRequest(thirdPackage, "1.2.0", "第三版"),
                multipart(thirdPackage, "review-1.2.0.zip"),
                administrator, "127.0.0.92");
        versionAdminService.publish(
                skill.skillId(), thirdVersion.versionId(), administrator, "127.0.0.92");
        final var updateAll = installationService.updateAll(
                user.userId(), "update-all-key");
        assertThat(updateAll.installationIds()).singleElement();
        assertThat(installationService.updateAll(user.userId(), "update-all-key")
                .installationIds()).isEqualTo(updateAll.installationIds());
        final String thirdBatchId = updateAll.installationIds().getFirst();
        assertThat(installationQueryService.progress(user.userId(), thirdBatchId).state())
                .isEqualTo("RUNNING");
        installationService.complete(
                user.userId(), thirdBatchId,
                new SkillInstallRequests.Complete(
                        thirdVersion.packageDigest(), thirdVersion.semanticVersion()));
        assertThat(installationQueryService.installed(user.userId()).getFirst()
                .skills().getFirst().version()).isEqualTo("1.2.0");
        assertThat(installationQueryService.updateCheck(user.userId()).updatableCount())
                .isZero();
        assertThat(customAssistantService.detail(user, assistantId).installedSkillCount())
                .isEqualTo(1);
        assertThat(adminInstallationQueryService.pageByUser(
                user.userPublicId(), new com.dongclaw.backend.common.api.PageQuery(
                        1, 20, null, null))).satisfies(page -> {
                            assertThat(page.total()).isEqualTo("1");
                            assertThat(page.items()).singleElement().satisfies(item -> {
                                assertThat(item.installationId()).isEqualTo(installedId);
                                assertThat(item.version()).isEqualTo("1.2.0");
                                assertThat(item.assistantId()).isEqualTo(assistantId);
                                assertThat(item.installedPackageSha256())
                                        .isEqualTo(thirdVersion.packageDigest());
                            });
                        });
    }

    private SkillVersionCreateRequest versionRequest(SignedPackage signedPackage) {
        return versionRequest(signedPackage, "1.0.0", "首个正式版本");
    }

    private SkillVersionCreateRequest versionRequest(
            SignedPackage signedPackage, String semanticVersion, String changelog) {
        return new SkillVersionCreateRequest(
                semanticVersion, "0.1.0", "Ed25519", signedPackage.publicKey(),
                signedPackage.signature(), "仅访问用户明确选择的本地合同。",
                false, true, false, false, null, null, changelog,
                List.of("合同", "审阅"), List.of("采购合同风险审阅"),
                List.of(new SkillVersionCreateRequest.Example(
                        "检查违约责任", "标出违约责任不对等的条款。")),
                List.of(new SkillVersionCreateRequest.Permission(
                        "READ_SELECTED_FILES", "读取所选文件",
                        "只读取用户本次明确选择的合同文件。")),
                List.of(), List.of("DOCX", "PDF"), List.of("MARKDOWN"),
                List.of(), List.of());
    }

    private SignedPackage signedPackage() {
        return signedPackage("合同审阅");
    }

    private SignedPackage signedPackage(String manifestTitle) {
        try {
            final byte[] content = zipContent(manifestTitle);
            final var keyPair = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
            final Signature signer = Signature.getInstance("Ed25519");
            signer.initSign(keyPair.getPrivate());
            signer.update(content);
            return new SignedPackage(
                    content,
                    Base64.getEncoder().encodeToString(keyPair.getPublic().getEncoded()),
                    Base64.getEncoder().encodeToString(signer.sign()));
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("测试签名生成失败", exception);
        }
    }

    private byte[] zipContent() {
        return zipContent("合同审阅");
    }

    private byte[] zipContent(String manifestTitle) {
        try (ByteArrayOutputStream output = new ByteArrayOutputStream();
             ZipOutputStream zip = new ZipOutputStream(output)) {
            zip.putNextEntry(new ZipEntry("SKILL.md"));
            zip.write(("# " + manifestTitle + "\n\n只处理用户选择的合同。\n")
                    .getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
            zip.finish();
            return output.toByteArray();
        } catch (IOException exception) {
            throw new IllegalStateException("测试 Skill 包生成失败", exception);
        }
    }

    private MockMultipartFile multipart(SignedPackage signedPackage, String filename) {
        return new MockMultipartFile(
                "file", filename, "application/zip", signedPackage.content());
    }

    private AdminPrincipal createAdministrator() {
        final String publicId = publicIdGenerator.generate();
        final String username = "skill-test-" + publicId;
        assertThat(adminAccountMapper.insert(new AdminAccountCreation(
                publicId, username, "$2a$12$skill.integration.hash",
                "Skill 集成测试管理员", AdminStatus.ACTIVE))).isEqualTo(1);
        final AdminAccountRecord account = adminAccountMapper.findByUsername(username);
        return new AdminPrincipal(
                account.id(), 0, account.publicId(), account.displayName(),
                "skill-admin-token", OffsetDateTime.now().plusHours(1));
    }

    private UserPrincipal createUser() {
        final String publicId = publicIdGenerator.generate();
        final String phone = "15" + publicId.substring(0, 24);
        assertThat(userAccountMapper.insertPhoneUser(new PhoneUserCreation(
                publicId, phone, UserStatus.ACTIVE))).isEqualTo(1);
        final UserAuthenticationRecord user = userAccountMapper.findByPhone(phone);
        return new UserPrincipal(
                user.id(), 0, user.publicId(), publicIdGenerator.generate(),
                OffsetDateTime.now().plusHours(1));
    }

    private record SignedPackage(byte[] content, String publicKey, String signature) {
    }
}
