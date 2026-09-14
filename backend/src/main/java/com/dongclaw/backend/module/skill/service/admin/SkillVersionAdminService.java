package com.dongclaw.backend.module.skill.service.admin;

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
import com.dongclaw.backend.module.skill.model.enums.SkillItemType;
import com.dongclaw.backend.module.skill.model.enums.SkillRelationType;
import com.dongclaw.backend.module.skill.model.enums.SkillVersionStatus;
import com.dongclaw.backend.module.skill.model.record.SkillRecords;
import com.dongclaw.backend.module.skill.model.request.admin.SkillVersionCreateRequest;
import com.dongclaw.backend.module.skill.model.response.AdminSkillResponses;
import com.dongclaw.backend.module.skill.model.value.SkillPackageInspection;
import com.dongclaw.backend.module.skill.support.SkillPackageInspector;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class SkillVersionAdminService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    private final SkillCatalogMapper catalogMapper;
    private final SkillVersionMapper versionMapper;
    private final SkillAdminService skillAdminService;
    private final SkillPackageInspector packageInspector;
    private final AdminOperationLogService operationLogService;
    private final PublicIdGenerator publicIdGenerator;

    public SkillVersionAdminService(
            SkillCatalogMapper catalogMapper,
            SkillVersionMapper versionMapper,
            SkillAdminService skillAdminService,
            SkillPackageInspector packageInspector,
            AdminOperationLogService operationLogService,
            PublicIdGenerator publicIdGenerator) {
        this.catalogMapper = catalogMapper;
        this.versionMapper = versionMapper;
        this.skillAdminService = skillAdminService;
        this.packageInspector = packageInspector;
        this.operationLogService = operationLogService;
        this.publicIdGenerator = publicIdGenerator;
    }

    @Transactional
    public AdminSkillResponses.Version register(
            String skillId,
            SkillVersionCreateRequest request,
            MultipartFile file,
            AdminPrincipal principal,
            String ipAddress) {
        final SkillRecords.Skill skill = skillAdminService.requiredForUpdate(skillId);
        if (versionMapper.countSemanticVersion(
                skill.id(), request.semanticVersion()) > 0) {
            throw versionConflict("该 Skill 语义版本已经登记");
        }
        validateCollections(request);
        final PointRange points = points(request);
        final SkillPackageInspection inspection = packageInspector.inspect(
                file, request.signatureAlgorithm(), request.signingPublicKey(),
                request.signatureValue());
        final String versionPublicId = publicIdGenerator.generate();
        if (versionMapper.insert(new SkillCommands.CreateVersion(
                versionPublicId, skill.id(), request.semanticVersion(),
                request.minimumClientVersion(), inspection.mediaType(),
                inspection.byteSize(), inspection.sha256(), inspection.content(),
                request.signatureAlgorithm(), request.signingPublicKey(),
                inspection.signingKeyFingerprint(), request.signatureValue(),
                stripNullable(request.securityNote()), request.accessesNetwork(),
                request.executesLocalCode(), request.usesHighCostModel(),
                request.requiresPoints(), points.minimum(), points.maximum(),
                request.changelogNote().strip(), principal.administratorId())) != 1) {
            throw new IllegalStateException("Skill 版本写入异常");
        }
        final Long versionId = versionMapper.findId(versionPublicId);
        if (versionId == null) {
            throw new IllegalStateException("Skill 版本写入结果不可读");
        }
        insertItems(versionId, SkillItemType.TAG, request.tags());
        insertItems(versionId, SkillItemType.SCENARIO, request.scenarios());
        insertItems(versionId, SkillItemType.REQUIRED_TOOL, request.requiredLocalTools());
        insertItems(versionId, SkillItemType.SUPPORTED_INPUT, request.supportedInputs());
        insertItems(versionId, SkillItemType.SUPPORTED_OUTPUT, request.supportedOutputs());
        insertExamples(versionId, request.examples());
        insertPermissions(versionId, request.permissions());
        insertRelations(versionId, skill, request.dependencySkillIds(),
                SkillRelationType.DEPENDENCY);
        insertRelations(versionId, skill, request.conflictSkillIds(),
                SkillRelationType.CONFLICT);
        if (catalogMapper.markReady(skill.id(), skill.version()) != 1) {
            throw versionConflict("Skill 元数据已经变化，请刷新后重试");
        }
        record(principal, AdminOperationEventType.SKILL_VERSION_REGISTERED,
                versionPublicId, ipAddress);
        return response(versionMapper.findByPublicId(versionPublicId));
    }

    @Transactional
    public AdminSkillResponses.Version publish(
            String skillId,
            String versionId,
            AdminPrincipal principal,
            String ipAddress) {
        final SkillRecords.Skill skill = skillAdminService.requiredForUpdate(skillId);
        final SkillRecords.Version version = versionMapper.findOwned(skillId, versionId);
        if (version == null) {
            throw new BusinessException(BusinessCode.SKILL_NOT_FOUND, "Skill 版本不存在");
        }
        if (version.status() != SkillVersionStatus.READY_TO_PUBLISH
                || !version.signatureVerified()) {
            throw publishNotAllowed("Skill 版本未通过结构和签名检查");
        }
        final OffsetDateTime now = OffsetDateTime.now(BUSINESS_ZONE);
        if (versionMapper.publish(version.id(), version.version(), now) != 1
                || catalogMapper.publish(
                        skill.id(), version.id(), skill.version()) != 1) {
            throw versionConflict("Skill 或版本状态已经变化，请刷新后重试");
        }
        record(principal, AdminOperationEventType.SKILL_VERSION_PUBLISHED,
                versionId, ipAddress);
        return response(versionMapper.findByPublicId(versionId));
    }

    private void validateCollections(SkillVersionCreateRequest request) {
        unique(request.tags(), "标签");
        unique(request.scenarios(), "适用场景");
        unique(request.requiredLocalTools(), "本地工具");
        unique(request.supportedInputs(), "输入类型");
        unique(request.supportedOutputs(), "输出类型");
        unique(request.dependencySkillIds(), "依赖 Skill");
        unique(request.conflictSkillIds(), "冲突 Skill");
        final Set<String> dependencyIds = new HashSet<>(request.dependencySkillIds());
        if (request.conflictSkillIds().stream().anyMatch(dependencyIds::contains)) {
            throw validation("同一个 Skill 不能同时声明为依赖和冲突");
        }
        final Set<String> permissionKeys = new HashSet<>();
        if (request.permissions().stream()
                .anyMatch(permission -> !permissionKeys.add(permission.key()))) {
            throw validation("Skill 权限键不能重复");
        }
    }

    private void unique(List<String> values, String label) {
        if (new HashSet<>(values).size() != values.size()) {
            throw validation(label + "不能重复");
        }
    }

    private PointRange points(SkillVersionCreateRequest request) {
        if (!request.requiresPoints()) {
            if (request.minimumEstimatedPoints() != null
                    || request.maximumEstimatedPoints() != null) {
                throw validation("免费 Skill 不能配置预估积分范围");
            }
            return new PointRange(null, null);
        }
        final Long minimum = parsePoints(request.minimumEstimatedPoints());
        final Long maximum = parsePoints(request.maximumEstimatedPoints());
        if (minimum == null || maximum == null || minimum > maximum) {
            throw validation("付费 Skill 必须配置有效的预估积分范围");
        }
        return new PointRange(minimum, maximum);
    }

    private Long parsePoints(String value) {
        if (value == null) {
            return null;
        }
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException exception) {
            throw validation("预估积分超出允许范围");
        }
    }

    private void insertItems(long versionId, SkillItemType type, List<String> values) {
        for (int index = 0; index < values.size(); index++) {
            if (versionMapper.insertItem(new SkillCommands.CreateItem(
                    versionId, type, values.get(index).strip(), index)) != 1) {
                throw new IllegalStateException("Skill 结构化条目写入异常");
            }
        }
    }

    private void insertExamples(
            long versionId, List<SkillVersionCreateRequest.Example> examples) {
        for (int index = 0; index < examples.size(); index++) {
            final SkillVersionCreateRequest.Example example = examples.get(index);
            if (versionMapper.insertExample(new SkillCommands.CreateExample(
                    versionId, example.title().strip(), example.body().strip(), index)) != 1) {
                throw new IllegalStateException("Skill 示例写入异常");
            }
        }
    }

    private void insertPermissions(
            long versionId, List<SkillVersionCreateRequest.Permission> permissions) {
        for (int index = 0; index < permissions.size(); index++) {
            final SkillVersionCreateRequest.Permission permission = permissions.get(index);
            if (versionMapper.insertPermission(new SkillCommands.CreatePermission(
                    versionId, permission.key(), permission.label().strip(),
                    permission.explanation().strip(), index)) != 1) {
                throw new IllegalStateException("Skill 权限写入异常");
            }
        }
    }

    private void insertRelations(
            long versionId,
            SkillRecords.Skill skill,
            List<String> relatedIds,
            SkillRelationType type) {
        for (String relatedPublicId : relatedIds) {
            if (relatedPublicId.equals(skill.publicId())) {
                throw validation("Skill 不能依赖或冲突自身");
            }
            final SkillRecords.Skill related = skillAdminService.required(relatedPublicId);
            if (versionMapper.insertRelation(new SkillCommands.CreateRelation(
                    versionId, type, related.id())) != 1) {
                throw new IllegalStateException("Skill 关系写入异常");
            }
        }
    }

    private AdminSkillResponses.Version response(SkillRecords.Version version) {
        return new AdminSkillResponses.Version(
                version.publicId(), version.semanticVersion(), version.status(),
                version.minimumClientVersion(), Long.toString(version.packageSizeBytes()),
                version.packageSha256(), version.signingKeyFingerprint(),
                version.signatureVerified() ? "VERIFIED" : "INVALID",
                version.changelogNote(), version.releasedAt(),
                Long.toString(version.version()));
    }

    private String stripNullable(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private void record(
            AdminPrincipal principal,
            AdminOperationEventType event,
            String resourceId,
            String ipAddress) {
        operationLogService.recordSuccess(
                principal.administratorId(), event,
                AdminResourceType.SKILL_VERSION, resourceId, ipAddress);
    }

    private BusinessException validation(String message) {
        return new BusinessException(BusinessCode.COMMON_VALIDATION_FAILED, message);
    }

    private BusinessException versionConflict(String message) {
        return new BusinessException(BusinessCode.SKILL_VERSION_CONFLICT, message);
    }

    private BusinessException publishNotAllowed(String message) {
        return new BusinessException(BusinessCode.SKILL_PUBLISH_NOT_ALLOWED, message);
    }

    private record PointRange(Long minimum, Long maximum) {
    }
}
