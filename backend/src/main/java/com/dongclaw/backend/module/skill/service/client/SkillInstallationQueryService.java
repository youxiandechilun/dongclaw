package com.dongclaw.backend.module.skill.service.client;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.module.skill.mapper.SkillInstallationMapper;
import com.dongclaw.backend.module.skill.mapper.SkillVersionMapper;
import com.dongclaw.backend.module.skill.model.enums.SkillInstallationStatus;
import com.dongclaw.backend.module.skill.model.enums.SkillStatus;
import com.dongclaw.backend.module.skill.model.record.SkillInstallationRecords;
import com.dongclaw.backend.module.skill.model.record.SkillRecords;
import com.dongclaw.backend.module.skill.model.request.client.SkillInstallRequests;
import com.dongclaw.backend.module.skill.model.response.ClientSkillResponses;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class SkillInstallationQueryService {

    private final SkillInstallationMapper installationMapper;
    private final SkillVersionMapper versionMapper;
    private final SkillCatalogService catalogService;

    public SkillInstallationQueryService(
            SkillInstallationMapper installationMapper,
            SkillVersionMapper versionMapper,
            SkillCatalogService catalogService) {
        this.installationMapper = installationMapper;
        this.versionMapper = versionMapper;
        this.catalogService = catalogService;
    }

    @Transactional(readOnly = true)
    public List<ClientSkillResponses.InstallTarget> targets(long userId, String skillId) {
        final SkillRecords.Skill skill = catalogService.requiredPublished(skillId);
        final SkillRecords.Version version = catalogService.requiredCurrent(skill);
        return installationMapper.listTargets(userId).stream()
                .map(target -> new ClientSkillResponses.InstallTarget(
                        target.publicId(), target.assistantType(), target.name(),
                        target.roleSummary(), target.avatarUrl(), target.installedSkillCount(),
                        installState(target, skill.id(), version.id()),
                        target.createdAt(), target.updatedAt()))
                .toList();
    }

    @Transactional(readOnly = true)
    public ClientSkillResponses.InstallCheckResult check(
            long userId, SkillInstallRequests.Targets request) {
        final SkillRecords.Skill skill = catalogService.requiredPublished(request.skillId());
        final SkillRecords.Version version = catalogService.requiredCurrent(skill);
        final List<SkillInstallationRecords.Target> targets =
                requiredTargets(userId, request.assistantIds());
        boolean dependenciesPassed = true;
        SkillInstallationRecords.Conflict conflict = null;
        String conflictReason = null;
        for (SkillInstallationRecords.Target target : targets) {
            dependenciesPassed &= installationMapper.countMissingDependencies(
                    version.id(), target.assistantTargetKey()) == 0;
            if (conflict == null) {
                conflict = installationMapper.findConflict(
                        version.id(), skill.id(), target.assistantTargetKey());
            }
            if (conflictReason == null && installationMapper.countActiveInstallation(
                    target.assistantTargetKey(), skill.id()) > 0) {
                conflictReason = target.name() + " 已安装该 Skill";
            }
        }
        if (conflict != null) {
            conflictReason = "与已安装的 " + conflict.skillName() + " 冲突";
        }
        final boolean permissionPassed = skill.status() == SkillStatus.PUBLISHED
                && version.signatureVerified();
        final boolean conflictPassed = conflictReason == null;
        return new ClientSkillResponses.InstallCheckResult(
                permissionPassed && dependenciesPassed && conflictPassed,
                List.of(
                        new ClientSkillResponses.InstallCheckItem(
                                "PERMISSION", "发布与权限声明", permissionPassed,
                                permissionPassed ? null : "Skill 已暂停或签名无效",
                                null, null, null),
                        new ClientSkillResponses.InstallCheckItem(
                                "DEPENDENCY", "依赖 Skill", dependenciesPassed,
                                dependenciesPassed ? null : "目标助手缺少启用中的依赖 Skill",
                                null, null, null),
                        new ClientSkillResponses.InstallCheckItem(
                                "CONFLICT", "冲突 Skill", conflictPassed,
                                conflictReason,
                                conflict == null ? null : conflict.skillPublicId(),
                                conflict == null ? null : conflict.skillName(),
                                conflict == null ? null : conflict.overlappingCapability())));
    }

    @Transactional(readOnly = true)
    public ClientSkillResponses.InstallPoll progress(long userId, String installationId) {
        final SkillInstallationRecords.Batch batch = requiredBatch(userId, installationId);
        final ClientSkillResponses.InstallProgress progress =
                new ClientSkillResponses.InstallProgress(
                        batch.publicId(), batch.skillPublicId(), batch.skillName(),
                        batch.targetAssistantName(), Long.toString(batch.packageSizeBytes()),
                        installationMapper.listBatchSteps(batch.id()).stream()
                                .map(step -> new ClientSkillResponses.InstallStep(
                                        step.stepCode(), stepLabel(step.stepCode()),
                                        step.status().name(), step.progressPercent()))
                                .toList(),
                        batch.failureReason());
        return new ClientSkillResponses.InstallPoll(
                batch.status(), progress,
                "RUNNING".equals(batch.status()) ? 1_500 : null);
    }

    @Transactional(readOnly = true)
    public List<ClientSkillResponses.InstalledGroup> installed(long userId) {
        final List<ClientSkillResponses.InstalledGroup> groups = new ArrayList<>();
        String assistantId = null;
        String assistantType = null;
        String assistantName = null;
        String avatarUrl = null;
        List<ClientSkillResponses.InstalledSkill> skills = new ArrayList<>();
        for (SkillInstallationRecords.Installation installation :
                installationMapper.listInstalled(userId)) {
            if (assistantId != null
                    && !assistantId.equals(installation.assistantPublicId())) {
                groups.add(new ClientSkillResponses.InstalledGroup(
                        assistantId, assistantType, assistantName, avatarUrl,
                        List.copyOf(skills)));
                skills = new ArrayList<>();
            }
            assistantId = installation.assistantPublicId();
            assistantType = installation.assistantType();
            assistantName = installation.assistantName();
            avatarUrl = installation.assistantAvatarUrl();
            skills.add(installedSkill(installation));
        }
        if (assistantId != null) {
            groups.add(new ClientSkillResponses.InstalledGroup(
                    assistantId, assistantType, assistantName, avatarUrl,
                    List.copyOf(skills)));
        }
        return List.copyOf(groups);
    }

    @Transactional(readOnly = true)
    public ClientSkillResponses.UpdateCheck updateCheck(long userId) {
        return new ClientSkillResponses.UpdateCheck(
                installationMapper.countUpdatable(userId));
    }

    @Transactional(readOnly = true)
    public ClientSkillResponses.PackageContent packageContent(
            long userId, String installationId) {
        final SkillInstallationRecords.Batch batch = requiredBatch(userId, installationId);
        if (!"RUNNING".equals(batch.status()) && !"SUCCEEDED".equals(batch.status())) {
            throw statusConflict("当前安装状态不能下载 Skill 包");
        }
        final SkillRecords.Version version = versionMapper.findById(batch.skillVersionId());
        if (version == null || !version.signatureVerified()) {
            throw new BusinessException(BusinessCode.SKILL_SIGNATURE_INVALID,
                    "Skill 包签名无效");
        }
        return new ClientSkillResponses.PackageContent(
                version.packageContent(), version.packageMediaType(),
                version.skillName() + '-' + version.semanticVersion() + ".zip",
                version.packageSha256());
    }

    public SkillInstallationRecords.Batch requiredBatch(long userId, String publicId) {
        final SkillInstallationRecords.Batch batch =
                installationMapper.findBatch(userId, publicId);
        if (batch == null) {
            throw notFound();
        }
        return batch;
    }

    public SkillInstallationRecords.Installation requiredInstallation(
            long userId, String publicId) {
        final SkillInstallationRecords.Installation installation =
                installationMapper.findInstallation(userId, publicId);
        if (installation == null) {
            throw notFound();
        }
        return installation;
    }

    public List<SkillInstallationRecords.Target> requiredTargets(
            long userId, List<String> assistantIds) {
        if (assistantIds.size() != 1 || new HashSet<>(assistantIds).size() != 1) {
            throw new BusinessException(BusinessCode.COMMON_VALIDATION_FAILED,
                    "每次必须选择一只自定义 dong虾作为安装目标");
        }
        final List<SkillInstallationRecords.Target> targets = new ArrayList<>();
        for (String assistantId : assistantIds) {
            final SkillInstallationRecords.Target target =
                    installationMapper.findTarget(userId, assistantId);
            if (target == null || !"CUSTOM".equals(target.assistantType())) {
                throw new BusinessException(BusinessCode.SKILL_TARGET_INVALID,
                        "Skill 只能安装到当前用户已启用的自定义 dong虾");
            }
            targets.add(target);
        }
        return List.copyOf(targets);
    }

    private ClientSkillResponses.InstalledSkill installedSkill(
            SkillInstallationRecords.Installation installation) {
        final boolean dependencyMissing = installationMapper.countMissingDependencies(
                installation.skillVersionId(), installation.assistantTargetKey()) > 0;
        final SkillInstallationRecords.Conflict conflict = installationMapper.findConflict(
                installation.skillVersionId(), installation.skillId(),
                installation.assistantTargetKey());
        final String conflictReason = dependencyMissing ? "依赖 Skill 未启用"
                : conflict == null ? null : "与 " + conflict.skillName() + " 冲突";
        return new ClientSkillResponses.InstalledSkill(
                installation.publicId(), installation.skillPublicId(),
                installation.skillName(), installation.skillIconUrl(),
                installation.semanticVersion(),
                installation.latestVersion() == null
                        || installation.latestVersion().equals(installation.semanticVersion())
                        ? null : installation.latestVersion(),
                installation.skillName(), installation.enabled(),
                conflictReason != null, conflictReason, installation.completedAt());
    }

    private String installState(
            SkillInstallationRecords.Target target, long skillId, long currentVersionId) {
        final Long installedVersionId = installationMapper.findInstalledVersionId(
                target.assistantTargetKey(), skillId);
        if (installedVersionId == null) {
            return "NOT_INSTALLED";
        }
        return installedVersionId == currentVersionId ? "INSTALLED" : "UPDATABLE";
    }

    private String stepLabel(String code) {
        return switch (code) {
            case "DOWNLOAD" -> "下载 Skill 包";
            case "VERIFY_SIGNATURE" -> "验证包签名";
            case "WRITE_DEVICE" -> "写入本地设备";
            case "UPDATE_CAPABILITY" -> "更新助手能力";
            default -> "处理安装";
        };
    }

    private BusinessException notFound() {
        return new BusinessException(BusinessCode.SKILL_INSTALLATION_NOT_FOUND,
                "Skill 安装记录不存在");
    }

    private BusinessException statusConflict(String message) {
        return new BusinessException(BusinessCode.SKILL_INSTALLATION_STATUS_CONFLICT,
                message);
    }
}
