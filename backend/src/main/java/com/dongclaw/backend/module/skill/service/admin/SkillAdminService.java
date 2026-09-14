package com.dongclaw.backend.module.skill.service.admin;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.module.auth.model.enums.AdminOperationEventType;
import com.dongclaw.backend.module.auth.model.enums.AdminResourceType;
import com.dongclaw.backend.module.auth.service.AdminOperationLogService;
import com.dongclaw.backend.module.skill.mapper.SkillCatalogMapper;
import com.dongclaw.backend.module.skill.mapper.SkillVersionMapper;
import com.dongclaw.backend.module.skill.model.command.SkillCommands;
import com.dongclaw.backend.module.skill.model.enums.SkillStatus;
import com.dongclaw.backend.module.skill.model.record.SkillRecords;
import com.dongclaw.backend.module.skill.model.request.admin.SkillCategoryCreateRequest;
import com.dongclaw.backend.module.skill.model.request.admin.SkillCreateRequest;
import com.dongclaw.backend.module.skill.model.response.AdminSkillResponses;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;

@Service
public class SkillAdminService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    private final SkillCatalogMapper catalogMapper;
    private final SkillVersionMapper versionMapper;
    private final AdminOperationLogService operationLogService;
    private final PublicIdGenerator publicIdGenerator;

    public SkillAdminService(
            SkillCatalogMapper catalogMapper,
            SkillVersionMapper versionMapper,
            AdminOperationLogService operationLogService,
            PublicIdGenerator publicIdGenerator) {
        this.catalogMapper = catalogMapper;
        this.versionMapper = versionMapper;
        this.operationLogService = operationLogService;
        this.publicIdGenerator = publicIdGenerator;
    }

    @Transactional
    public AdminSkillResponses.Category createCategory(
            SkillCategoryCreateRequest request,
            AdminPrincipal principal,
            String ipAddress) {
        final String publicId = publicIdGenerator.generate();
        final String categoryKey = request.categoryKey() == null || request.categoryKey().isBlank()
                ? "CATEGORY_" + publicId : request.categoryKey();
        if (catalogMapper.countCategoryKey(categoryKey) > 0) {
            throw validation("Skill 分类键已存在");
        }
        if (catalogMapper.insertCategory(new SkillCommands.CreateCategory(
                publicId, categoryKey, request.label().strip(),
                request.sortOrder(), principal.administratorId())) != 1) {
            throw new IllegalStateException("Skill 分类写入异常");
        }
        record(principal, AdminOperationEventType.SKILL_CATEGORY_CREATED,
                AdminResourceType.SKILL_CATEGORY, publicId, ipAddress);
        return category(requiredCategory(publicId));
    }

    @Transactional(readOnly = true)
    public List<AdminSkillResponses.Category> categories() {
        return catalogMapper.listCategories(false).stream().map(this::category).toList();
    }

    @Transactional
    public AdminSkillResponses.Detail create(
            SkillCreateRequest request,
            AdminPrincipal principal,
            String ipAddress) {
        final SkillRecords.Category category = requiredCategory(request.categoryId());
        if (!"ACTIVE".equals(category.status())) {
            throw validation("Skill 分类未启用");
        }
        if (catalogMapper.countSkillKey(request.skillKey()) > 0) {
            throw validation("Skill 键已存在");
        }
        final String publicId = publicIdGenerator.generate();
        if (catalogMapper.insertSkill(new SkillCommands.CreateSkill(
                publicId, request.skillKey(), category.id(), request.name().strip(),
                request.summary().strip(), request.description().strip(),
                stripNullable(request.iconUrl()), request.publisher().strip(),
                request.publisherVerified(), request.permissionLevel(),
                principal.administratorId())) != 1) {
            throw new IllegalStateException("Skill 元数据写入异常");
        }
        record(principal, AdminOperationEventType.SKILL_CREATED,
                AdminResourceType.SKILL, publicId, ipAddress);
        return detail(publicId);
    }

    @Transactional(readOnly = true)
    public PageResult<AdminSkillResponses.ListItem> page(PageQuery query) {
        final long total = catalogMapper.adminCount(query);
        if (total == 0) {
            return PageResult.empty(query.pageNo(), query.pageSize());
        }
        return PageResult.of(catalogMapper.adminPage(query).stream()
                        .map(this::listItem).toList(),
                query.pageNo(), query.pageSize(), total);
    }

    @Transactional(readOnly = true)
    public AdminSkillResponses.Detail detail(String skillId) {
        return detail(requiredAnyStatus(skillId));
    }

    @Transactional
    public AdminSkillResponses.Detail pause(
            String skillId, AdminPrincipal principal, String ipAddress) {
        final SkillRecords.Skill skill = requiredForUpdate(skillId);
        if (catalogMapper.pause(skill.id(), skill.version(),
                OffsetDateTime.now(BUSINESS_ZONE)) != 1) {
            throw versionConflict("只有已发布 Skill 可以暂停新安装");
        }
        record(principal, AdminOperationEventType.SKILL_PAUSED,
                AdminResourceType.SKILL, skillId, ipAddress);
        return detail(skillId);
    }

    @Transactional
    public AdminSkillResponses.Detail remove(
            String skillId, AdminPrincipal principal, String ipAddress) {
        final SkillRecords.Skill skill = requiredForUpdate(skillId);
        if (catalogMapper.remove(skill.id(), skill.version(),
                OffsetDateTime.now(BUSINESS_ZONE)) != 1) {
            throw versionConflict("Skill 状态已经变化，请刷新后重试");
        }
        record(principal, AdminOperationEventType.SKILL_REMOVED,
                AdminResourceType.SKILL, skillId, ipAddress);
        return detail(skillId);
    }

    private SkillRecords.Skill requiredAnyStatus(String publicId) {
        final SkillRecords.Skill skill = catalogMapper.findByPublicId(publicId);
        if (skill == null) {
            throw notFound();
        }
        return skill;
    }

    public SkillRecords.Skill required(String publicId) {
        final SkillRecords.Skill skill = catalogMapper.findByPublicId(publicId);
        if (skill == null || skill.status() == SkillStatus.REMOVED) {
            throw notFound();
        }
        return skill;
    }

    public SkillRecords.Skill requiredForUpdate(String publicId) {
        final SkillRecords.Skill skill = catalogMapper.findByPublicIdForUpdate(publicId);
        if (skill == null || skill.status() == SkillStatus.REMOVED) {
            throw notFound();
        }
        return skill;
    }

    private SkillRecords.Category requiredCategory(String publicId) {
        final SkillRecords.Category category = catalogMapper.findCategory(publicId);
        if (category == null) {
            throw validation("Skill 分类不存在");
        }
        return category;
    }

    private AdminSkillResponses.Detail detail(SkillRecords.Skill skill) {
        final SkillRecords.Version current = skill.currentVersionId() == null
                ? null : versionMapper.findById(skill.currentVersionId());
        return new AdminSkillResponses.Detail(
                skill.publicId(), skill.skillKey(), skill.name(), skill.categoryLabel(),
                skill.categoryPublicId(), skill.publisher(), skill.publisherVerified(),
                skill.currentVersion(), skill.status(), skill.permissionLevel(),
                current == null ? null : current.minimumClientVersion(),
                current == null ? null : current.packageSha256(),
                current == null ? null : signatureStatus(current),
                skill.summary(), skill.description(), skill.iconUrl(),
                versionMapper.listBySkill(skill.id()).stream()
                        .map(this::version).toList(),
                Long.toString(skill.version()), skill.createdAt(), skill.updatedAt());
    }

    private AdminSkillResponses.ListItem listItem(SkillRecords.Skill skill) {
        return new AdminSkillResponses.ListItem(
                skill.publicId(), skill.name(), skill.iconUrl(), skill.categoryLabel(),
                skill.publisher(), skill.currentVersion(), skill.status(),
                Long.toString(skill.installedUsers()), Long.toString(skill.installations()),
                Long.toString(skill.activeUsers()), null, null,
                skill.permissionLevel(), skill.updatedAt());
    }

    private AdminSkillResponses.Version version(SkillRecords.Version version) {
        return new AdminSkillResponses.Version(
                version.publicId(), version.semanticVersion(), version.status(),
                version.minimumClientVersion(), Long.toString(version.packageSizeBytes()),
                version.packageSha256(), version.signingKeyFingerprint(),
                signatureStatus(version), version.changelogNote(), version.releasedAt(),
                Long.toString(version.version()));
    }

    private AdminSkillResponses.Category category(SkillRecords.Category category) {
        return new AdminSkillResponses.Category(
                category.publicId(), category.categoryKey(), category.label(),
                category.status(), category.sortOrder(), category.skillCount(),
                Long.toString(category.version()));
    }

    private String signatureStatus(SkillRecords.Version version) {
        return version.signatureVerified() ? "VERIFIED" : "INVALID";
    }

    private String stripNullable(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private void record(
            AdminPrincipal principal,
            AdminOperationEventType event,
            AdminResourceType resourceType,
            String resourceId,
            String ipAddress) {
        operationLogService.recordSuccess(
                principal.administratorId(), event, resourceType, resourceId, ipAddress);
    }

    private BusinessException validation(String message) {
        return new BusinessException(BusinessCode.COMMON_VALIDATION_FAILED, message);
    }

    private BusinessException notFound() {
        return new BusinessException(BusinessCode.SKILL_NOT_FOUND, "Skill 不存在");
    }

    private BusinessException versionConflict(String message) {
        return new BusinessException(BusinessCode.SKILL_VERSION_CONFLICT, message);
    }
}
