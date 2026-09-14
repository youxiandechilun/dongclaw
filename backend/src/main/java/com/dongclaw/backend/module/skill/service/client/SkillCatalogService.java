package com.dongclaw.backend.module.skill.service.client;

import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.module.skill.mapper.SkillCatalogMapper;
import com.dongclaw.backend.module.skill.mapper.SkillInstallationMapper;
import com.dongclaw.backend.module.skill.mapper.SkillVersionMapper;
import com.dongclaw.backend.module.skill.model.enums.SkillItemType;
import com.dongclaw.backend.module.skill.model.enums.SkillRelationType;
import com.dongclaw.backend.module.skill.model.enums.SkillStatus;
import com.dongclaw.backend.module.skill.model.query.ClientSkillQuery;
import com.dongclaw.backend.module.skill.model.record.SkillInstallationRecords;
import com.dongclaw.backend.module.skill.model.record.SkillRecords;
import com.dongclaw.backend.module.skill.model.response.ClientSkillResponses;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class SkillCatalogService {

    private final SkillCatalogMapper catalogMapper;
    private final SkillVersionMapper versionMapper;
    private final SkillInstallationMapper installationMapper;

    public SkillCatalogService(
            SkillCatalogMapper catalogMapper,
            SkillVersionMapper versionMapper,
            SkillInstallationMapper installationMapper) {
        this.catalogMapper = catalogMapper;
        this.versionMapper = versionMapper;
        this.installationMapper = installationMapper;
    }

    @Transactional(readOnly = true)
    public ClientSkillResponses.CategoryCatalog categories(long userId) {
        return new ClientSkillResponses.CategoryCatalog(
                catalogMapper.listCategories(true).stream()
                        .map(category -> new ClientSkillResponses.Category(
                                category.publicId(), category.label(), category.skillCount()))
                        .toList(),
                installationMapper.countInstalled(userId),
                installationMapper.countUpdatable(userId));
    }

    @Transactional(readOnly = true)
    public PageResult<ClientSkillResponses.Summary> page(ClientSkillQuery query) {
        validatePricing(query.pricing());
        final long total = catalogMapper.clientCount(query);
        if (total == 0) {
            return PageResult.empty(query.pageNo(), query.pageSize());
        }
        return PageResult.of(catalogMapper.clientPage(query).stream()
                        .map(skill -> summary(query.userId(), skill)).toList(),
                query.pageNo(), query.pageSize(), total);
    }

    @Transactional(readOnly = true)
    public ClientSkillResponses.Detail detail(long userId, String skillId) {
        final SkillRecords.Skill skill = requiredPublished(skillId);
        final SkillRecords.Version version = requiredCurrent(skill);
        final List<SkillRecords.Item> items = versionMapper.listItems(version.id());
        final List<SkillRecords.Relation> relations =
                versionMapper.listRelations(version.id());
        final ClientSkillResponses.Summary summary = summary(userId, skill);
        return new ClientSkillResponses.Detail(
                summary.skillId(), summary.name(), summary.summary(), summary.iconUrl(),
                summary.publisher(), summary.publisherVerified(), summary.version(),
                summary.tags(), summary.installState(), summary.requiresPoints(),
                summary.compatibleWithMyAssistants(), skill.description(),
                values(items, SkillItemType.SCENARIO),
                versionMapper.listExamples(version.id()).stream()
                        .map(example -> new ClientSkillResponses.Example(
                                example.title(), example.body())).toList(),
                versionMapper.listPermissions(version.id()).stream()
                        .map(permission -> new ClientSkillResponses.Permission(
                                permission.permissionKey(), permission.label(),
                                permission.explanation())).toList(),
                values(items, SkillItemType.REQUIRED_TOOL), version.accessesNetwork(),
                values(items, SkillItemType.SUPPORTED_INPUT),
                values(items, SkillItemType.SUPPORTED_OUTPUT), points(version),
                relationNames(relations, SkillRelationType.DEPENDENCY),
                relationNames(relations, SkillRelationType.CONFLICT),
                versionMapper.listChangelog(skill.id()).stream()
                        .map(entry -> new ClientSkillResponses.Changelog(
                                entry.semanticVersion(), entry.changelogNote(),
                                entry.releasedAt())).toList(),
                version.signatureVerified(), version.securityNote(),
                Long.toString(version.packageSizeBytes()));
    }

    public SkillRecords.Skill requiredPublished(String skillId) {
        final SkillRecords.Skill skill = catalogMapper.findByPublicId(skillId);
        if (skill == null || skill.currentVersionId() == null
                || skill.status() != SkillStatus.PUBLISHED
                && skill.status() != SkillStatus.PAUSED) {
            throw notFound();
        }
        return skill;
    }

    public SkillRecords.Version requiredCurrent(SkillRecords.Skill skill) {
        final SkillRecords.Version version = versionMapper.findById(skill.currentVersionId());
        if (version == null || !version.signatureVerified()) {
            throw new BusinessException(BusinessCode.SKILL_SIGNATURE_INVALID,
                    "Skill 当前版本签名无效");
        }
        return version;
    }

    private ClientSkillResponses.Summary summary(long userId, SkillRecords.Skill skill) {
        final SkillRecords.Version version = requiredCurrent(skill);
        final SkillInstallationRecords.Installation installed =
                installationMapper.findLatestInstalledSkill(userId, skill.id());
        final String installState = installed == null ? "NOT_INSTALLED"
                : installed.skillVersionId() == skill.currentVersionId()
                ? "INSTALLED" : "UPDATABLE";
        return new ClientSkillResponses.Summary(
                skill.publicId(), skill.name(), skill.summary(), skill.iconUrl(),
                skill.publisher(), skill.publisherVerified(), version.semanticVersion(),
                values(versionMapper.listItems(version.id()), SkillItemType.TAG),
                installState, version.requiresPoints(), compatible(userId, skill, version));
    }

    private boolean compatible(
            long userId, SkillRecords.Skill skill, SkillRecords.Version version) {
        for (SkillInstallationRecords.Target target : installationMapper.listTargets(userId)) {
            if (installationMapper.countMissingDependencies(
                    version.id(), target.assistantTargetKey()) == 0
                    && installationMapper.findConflict(
                            version.id(), skill.id(), target.assistantTargetKey()) == null) {
                return true;
            }
        }
        return false;
    }

    private List<String> values(
            List<SkillRecords.Item> items, SkillItemType type) {
        return items.stream().filter(item -> item.itemType() == type)
                .map(SkillRecords.Item::itemValue).toList();
    }

    private List<String> relationNames(
            List<SkillRecords.Relation> relations, SkillRelationType type) {
        return relations.stream().filter(relation -> relation.relationType() == type)
                .map(SkillRecords.Relation::relatedSkillName).toList();
    }

    private List<String> points(SkillRecords.Version version) {
        if (!version.requiresPoints()) {
            return null;
        }
        return List.of(Long.toString(version.minimumEstimatedPoints()),
                Long.toString(version.maximumEstimatedPoints()));
    }

    private void validatePricing(String pricing) {
        if (pricing != null && !pricing.equals("ALL")
                && !pricing.equals("FREE")
                && !pricing.equals("REQUIRES_POINTS")) {
            throw new BusinessException(BusinessCode.COMMON_VALIDATION_FAILED,
                    "Skill 计费筛选值无效");
        }
    }

    private BusinessException notFound() {
        return new BusinessException(BusinessCode.SKILL_NOT_FOUND, "已发布 Skill 不存在");
    }
}
