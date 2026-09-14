package com.dongclaw.backend.module.skill.service.admin;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.module.avatar.model.response.AdminAvatarResponses;
import com.dongclaw.backend.module.avatar.service.AvatarResourceAdminService;
import com.dongclaw.backend.module.skill.model.request.admin.SkillCreateRequest;
import com.dongclaw.backend.module.skill.model.request.admin.SkillVersionCreateRequest;
import com.dongclaw.backend.module.skill.model.response.AdminSkillResponses;
import com.dongclaw.backend.module.skill.model.value.SkillMarkdownMetadata;
import com.dongclaw.backend.module.skill.support.InMemoryMultipartFile;
import com.dongclaw.backend.module.skill.support.SkillMarkdownParser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.util.Base64;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

@Service
public class SkillMarkdownImportService {

    private final SkillMarkdownParser markdownParser;
    private final SkillAdminService skillAdminService;
    private final SkillVersionAdminService versionAdminService;
    private final AvatarResourceAdminService avatarResourceService;

    public SkillMarkdownImportService(
            SkillMarkdownParser markdownParser,
            SkillAdminService skillAdminService,
            SkillVersionAdminService versionAdminService,
            AvatarResourceAdminService avatarResourceService) {
        this.markdownParser = markdownParser;
        this.skillAdminService = skillAdminService;
        this.versionAdminService = versionAdminService;
        this.avatarResourceService = avatarResourceService;
    }

    @Transactional
    public AdminSkillResponses.Detail importAndPublish(
            String categoryId,
            MultipartFile skillFile,
            MultipartFile icon,
            AdminPrincipal principal,
            String ipAddress) {
        final SkillMarkdownMetadata metadata = markdownParser.parse(skillFile);
        final AdminAvatarResponses.Resource iconResource = avatarResourceService.upload(
                metadata.name() + " Skill 图标", 0, icon, principal, ipAddress);
        final String iconUrl = "/api/public/v1/avatar-resources/"
                + iconResource.avatarId() + "/content";
        final AdminSkillResponses.Detail skill = skillAdminService.create(
                new SkillCreateRequest(
                        metadata.skillKey(), categoryId, metadata.name(), metadata.summary(),
                        metadata.description(), iconUrl, metadata.publisher(), true,
                        metadata.permissionLevel()),
                principal, ipAddress);
        final SignedPackage signedPackage = signedPackage(skillFile);
        final SkillVersionCreateRequest versionRequest = new SkillVersionCreateRequest(
                metadata.semanticVersion(), "1.0.0", "Ed25519",
                signedPackage.publicKey(), signedPackage.signature(),
                "平台根据管理员上传的 SKILL.md 自动封装并签名。",
                false, false, false, false, null, null,
                "管理员上传 SKILL.md 创建首个版本",
                List.of(), List.of(), List.of(), List.of(), List.of(), List.of(),
                List.of(), List.of(), List.of());
        final AdminSkillResponses.Version version = versionAdminService.register(
                skill.skillId(), versionRequest,
                new InMemoryMultipartFile("file", "skill.zip", "application/zip",
                        signedPackage.archive()),
                principal, ipAddress);
        versionAdminService.publish(
                skill.skillId(), version.versionId(), principal, ipAddress);
        return skillAdminService.detail(skill.skillId());
    }

    private SignedPackage signedPackage(MultipartFile skillFile) {
        try {
            final byte[] archive = archive(skillFile.getBytes());
            final KeyPair keyPair = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
            final Signature signer = Signature.getInstance("Ed25519");
            signer.initSign(keyPair.getPrivate());
            signer.update(archive);
            return new SignedPackage(
                    archive,
                    Base64.getEncoder().encodeToString(keyPair.getPublic().getEncoded()),
                    Base64.getEncoder().encodeToString(signer.sign()));
        } catch (IOException exception) {
            throw invalid("SKILL.md 读取失败");
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("运行环境缺少 Ed25519 签名能力", exception);
        }
    }

    private byte[] archive(byte[] markdown) throws IOException {
        final ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(output)) {
            zip.putNextEntry(new ZipEntry("SKILL.md"));
            zip.write(markdown);
            zip.closeEntry();
        }
        return output.toByteArray();
    }

    private BusinessException invalid(String message) {
        return new BusinessException(BusinessCode.COMMON_VALIDATION_FAILED, message);
    }

    private record SignedPackage(byte[] archive, String publicKey, String signature) {
        private SignedPackage {
            archive = archive.clone();
        }

        @Override public byte[] archive() { return archive.clone(); }
    }
}
