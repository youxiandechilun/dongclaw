package com.dongclaw.backend.module.skill.service.client;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.security.TokenGenerator;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.module.skill.mapper.SkillInstallationMapper;
import com.dongclaw.backend.module.skill.model.command.SkillInstallationCommands;
import com.dongclaw.backend.module.skill.model.enums.SkillInstallationStatus;
import com.dongclaw.backend.module.skill.model.enums.SkillStatus;
import com.dongclaw.backend.module.skill.model.record.SkillInstallationRecords;
import com.dongclaw.backend.module.skill.model.record.SkillRecords;
import com.dongclaw.backend.module.skill.model.request.client.SkillInstallRequests;
import com.dongclaw.backend.module.skill.model.response.ClientSkillResponses;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Service
public class SkillInstallationService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");
    private static final List<String> STEP_CODES = List.of(
            "DOWNLOAD", "VERIFY_SIGNATURE", "WRITE_DEVICE", "UPDATE_CAPABILITY");

    private final SkillInstallationMapper installationMapper;
    private final SkillCatalogService catalogService;
    private final SkillInstallationQueryService queryService;
    private final PublicIdGenerator publicIdGenerator;
    private final TokenGenerator tokenGenerator;

    public SkillInstallationService(
            SkillInstallationMapper installationMapper,
            SkillCatalogService catalogService,
            SkillInstallationQueryService queryService,
            PublicIdGenerator publicIdGenerator,
            TokenGenerator tokenGenerator) {
        this.installationMapper = installationMapper;
        this.catalogService = catalogService;
        this.queryService = queryService;
        this.publicIdGenerator = publicIdGenerator;
        this.tokenGenerator = tokenGenerator;
    }

    @Transactional
    public ClientSkillResponses.InstallationCreated install(
            long userId,
            SkillInstallRequests.Targets request,
            String idempotencyKey) {
        validateKey(idempotencyKey, 128);
        final String fingerprint = fingerprint(request.skillId(), request.assistantIds());
        final String keyHash = tokenGenerator.hash("skill-install:" + idempotencyKey);
        final SkillInstallationRecords.Batch replay =
                installationMapper.findBatchByHash(userId, keyHash);
        if (replay != null) {
            return replay(replay, fingerprint);
        }
        final ClientSkillResponses.InstallCheckResult check =
                queryService.check(userId, request);
        if (!check.installable()) {
            throw statusConflict("Skill 安装目标未通过依赖、冲突或发布状态检查");
        }
        final SkillRecords.Skill skill = catalogService.requiredPublished(request.skillId());
        if (skill.status() != SkillStatus.PUBLISHED) {
            throw statusConflict("已暂停的 Skill 不能新安装");
        }
        final SkillRecords.Version version = catalogService.requiredCurrent(skill);
        final List<SkillInstallationRecords.Target> targets =
                queryService.requiredTargets(userId, request.assistantIds());
        final SkillInstallationRecords.Batch batch = createBatch(
                userId, skill, version, keyHash, fingerprint);
        for (SkillInstallationRecords.Target target : targets) {
            final String installationPublicId = publicIdGenerator.generate();
            if (installationMapper.insertInstallation(
                    new SkillInstallationCommands.CreateInstallation(
                            installationPublicId, batch.id(), userId,
                            "CUSTOM", null, target.id(),
                            skill.id(), version.id())) != 1) {
                throw statusConflict(target.name() + " 已存在该 Skill 的活动安装");
            }
            final long installationId = requiredInstallationId(installationPublicId);
            createBatchItem(batch.id(), installationId);
            createSteps(batch.id(), installationId);
        }
        return new ClientSkillResponses.InstallationCreated(batch.publicId());
    }

    @Transactional
    public void complete(
            long userId,
            String installationId,
            SkillInstallRequests.Complete request) {
        final SkillInstallationRecords.Batch batch =
                installationMapper.findBatchForUpdate(userId, installationId);
        if (batch == null) {
            throw notFound();
        }
        if (!"RUNNING".equals(batch.status())) {
            throw statusConflict("当前安装批次不能确认完成");
        }
        if (!batch.packageSha256().equals(request.packageSha256())
                || !batch.semanticVersion().equals(request.installedVersion())) {
            throw new BusinessException(BusinessCode.SKILL_SIGNATURE_INVALID,
                    "客户端写入的 Skill 包摘要或版本与已签名版本不一致");
        }
        final OffsetDateTime now = OffsetDateTime.now(BUSINESS_ZONE);
        if (installationMapper.completeInstallations(
                batch.id(), request.packageSha256(), now) != batch.targetCount()
                || installationMapper.completeSteps(batch.id())
                != batch.targetCount() * STEP_CODES.size()
                || installationMapper.completeBatch(
                        batch.id(), batch.version(), now) != 1) {
            throw statusConflict("安装状态已经变化，请重新获取安装进度");
        }
        refreshCounts(batch.id());
    }

    @Transactional
    public void cancel(long userId, String installationId) {
        final SkillInstallationRecords.Batch batch =
                installationMapper.findBatchForUpdate(userId, installationId);
        if (batch == null) {
            throw notFound();
        }
        if (!"RUNNING".equals(batch.status())) {
            throw statusConflict("当前安装批次不能取消");
        }
        final OffsetDateTime now = OffsetDateTime.now(BUSINESS_ZONE);
        if (installationMapper.cancelInstallations(batch.id()) != batch.targetCount()
                || installationMapper.failPendingSteps(batch.id()) < batch.targetCount()
                || installationMapper.cancelBatch(
                        batch.id(), batch.version(), now) != 1) {
            throw statusConflict("安装状态已经变化，请重新获取安装进度");
        }
        refreshCounts(batch.id());
    }

    @Transactional
    public void toggle(long userId, String installationId, boolean enabled) {
        final SkillInstallationRecords.Installation installation =
                queryService.requiredInstallation(userId, installationId);
        if (enabled) {
            requireRuntimeCompatibility(installation);
        }
        if (installationMapper.toggle(
                installation.id(), userId, installation.version(), enabled) != 1) {
            throw statusConflict("已安装 Skill 状态已经变化，请刷新后重试");
        }
        refreshCount(installation.customAssistantId());
    }

    @Transactional
    public void uninstall(long userId, String installationId) {
        final SkillInstallationRecords.Installation installation =
                queryService.requiredInstallation(userId, installationId);
        if (installationMapper.uninstall(
                installation.id(), userId, installation.version(),
                OffsetDateTime.now(BUSINESS_ZONE)) != 1) {
            throw statusConflict("已安装 Skill 状态已经变化，请刷新后重试");
        }
        refreshCount(installation.customAssistantId());
    }

    @Transactional
    public ClientSkillResponses.UpdateStarted update(
            long userId, String installationId, String idempotencyKey) {
        validateKey(idempotencyKey, 128);
        final SkillInstallationRecords.Installation installation =
                queryService.requiredInstallation(userId, installationId);
        final String batchId = startUpdate(userId, installation, idempotencyKey);
        return new ClientSkillResponses.UpdateStarted(
                batchId == null ? List.of() : List.of(batchId));
    }

    @Transactional
    public ClientSkillResponses.UpdateStarted updateAll(
            long userId, String idempotencyKey) {
        validateKey(idempotencyKey, 64);
        final List<SkillInstallationRecords.Installation> installed =
                installationMapper.listCurrentAndUpdating(userId);
        final List<String> batchIds = new ArrayList<>();
        for (SkillInstallationRecords.Installation installation : installed) {
            if (installation.latestVersion() != null
                    && !installation.latestVersion().equals(
                            installation.semanticVersion())) {
                final String batchId = startUpdate(userId, installation,
                        idempotencyKey + ':' + installation.publicId());
                if (batchId != null) {
                    batchIds.add(batchId);
                }
            }
        }
        return new ClientSkillResponses.UpdateStarted(List.copyOf(batchIds));
    }

    private String startUpdate(
            long userId,
            SkillInstallationRecords.Installation installation,
            String idempotencyKey) {
        final SkillRecords.Skill skill = catalogService.requiredPublished(
                installation.skillPublicId());
        if (skill.status() != SkillStatus.PUBLISHED) {
            throw statusConflict("已暂停的 Skill 不能更新");
        }
        final SkillRecords.Version version = catalogService.requiredCurrent(skill);
        if (installation.skillVersionId() == version.id()) {
            return null;
        }
        requireRuntimeCompatibility(version, skill, installation.assistantTargetKey());
        final String fingerprint = tokenGenerator.hash(
                "skill-update:" + installation.publicId() + ':' + version.publicId());
        final String keyHash = tokenGenerator.hash("skill-update:" + idempotencyKey);
        final SkillInstallationRecords.Batch replay =
                installationMapper.findBatchByHash(userId, keyHash);
        if (replay != null) {
            replay(replay, fingerprint);
            return replay.publicId();
        }
        final SkillInstallationRecords.Batch batch = createBatch(
                userId, skill, version, keyHash, fingerprint);
        if (installationMapper.beginUpdate(
                installation.id(), userId, installation.version(),
                batch.id(), version.id()) != 1) {
            throw statusConflict("已安装 Skill 状态已经变化，请刷新后重试");
        }
        createBatchItem(batch.id(), installation.id());
        createSteps(batch.id(), installation.id());
        return batch.publicId();
    }

    private SkillInstallationRecords.Batch createBatch(
            long userId,
            SkillRecords.Skill skill,
            SkillRecords.Version version,
            String keyHash,
            String fingerprint) {
        final String publicId = publicIdGenerator.generate();
        if (installationMapper.insertBatch(new SkillInstallationCommands.CreateBatch(
                publicId, userId, skill.id(), version.id(), keyHash, fingerprint)) != 1) {
            final SkillInstallationRecords.Batch concurrent =
                    installationMapper.findBatchByHash(userId, keyHash);
            if (concurrent == null) {
                throw statusConflict("相同 Skill 安装请求正在处理中");
            }
            replay(concurrent, fingerprint);
            return concurrent;
        }
        final Long id = installationMapper.findBatchId(publicId);
        if (id == null) {
            throw new IllegalStateException("Skill 安装批次写入结果不可读");
        }
        return installationMapper.findBatch(userId, publicId);
    }

    private void createBatchItem(long batchId, long installationId) {
        if (installationMapper.insertBatchItem(batchId, installationId) != 1) {
            throw new IllegalStateException("Skill 安装批次目标写入异常");
        }
    }

    private void createSteps(long batchId, long installationId) {
        for (int index = 0; index < STEP_CODES.size(); index++) {
            if (installationMapper.insertStep(new SkillInstallationCommands.CreateStep(
                    batchId, installationId, index,
                    STEP_CODES.get(index), "PENDING", null)) != 1) {
                throw new IllegalStateException("Skill 安装步骤写入异常");
            }
        }
    }

    private long requiredInstallationId(String publicId) {
        final Long id = installationMapper.findInstallationId(publicId);
        if (id == null) {
            throw new IllegalStateException("Skill 安装明细写入结果不可读");
        }
        return id;
    }

    private void requireRuntimeCompatibility(
            SkillInstallationRecords.Installation installation) {
        final SkillRecords.Skill skill = catalogService.requiredPublished(
                installation.skillPublicId());
        final SkillRecords.Version version = catalogService.requiredCurrent(skill);
        requireRuntimeCompatibility(version, skill, installation.assistantTargetKey());
    }

    private void requireRuntimeCompatibility(
            SkillRecords.Version version,
            SkillRecords.Skill skill,
            String assistantTargetKey) {
        if (installationMapper.countMissingDependencies(
                version.id(), assistantTargetKey) > 0
                || installationMapper.findConflict(
                        version.id(), skill.id(), assistantTargetKey) != null) {
            throw statusConflict("目标助手缺少依赖 Skill 或存在冲突 Skill");
        }
    }

    private void refreshCounts(long batchId) {
        for (SkillInstallationRecords.BatchTarget target
                : installationMapper.listBatchCustomAssistantTargets(batchId)) {
            refreshCount(target.customAssistantId());
        }
    }

    private void refreshCount(Long customAssistantId) {
        if (customAssistantId != null
                && installationMapper.refreshAssistantCount(customAssistantId) != 1) {
            throw new IllegalStateException("自定义 dong虾 Skill 安装数量更新异常");
        }
    }

    private String fingerprint(String skillId, List<String> assistantIds) {
        final List<String> sorted = new ArrayList<>(assistantIds);
        sorted.sort(Comparator.naturalOrder());
        return tokenGenerator.hash(skillId + ':' + String.join(",", sorted));
    }

    private ClientSkillResponses.InstallationCreated replay(
            SkillInstallationRecords.Batch batch, String fingerprint) {
        if (!batch.requestFingerprint().equals(fingerprint)) {
            throw new BusinessException(BusinessCode.COMMON_IDEMPOTENCY_CONFLICT,
                    "相同 Idempotency-Key 已用于不同的 Skill 安装请求");
        }
        return new ClientSkillResponses.InstallationCreated(batch.publicId());
    }

    private void validateKey(String value, int maximumLength) {
        if (value == null || value.isBlank() || value.length() > maximumLength) {
            throw new BusinessException(BusinessCode.COMMON_VALIDATION_FAILED,
                    "Idempotency-Key 长度必须在 1 到 " + maximumLength + " 之间");
        }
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
