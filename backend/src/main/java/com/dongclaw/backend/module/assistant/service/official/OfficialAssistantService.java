package com.dongclaw.backend.module.assistant.service.official;

import com.dongclaw.backend.common.api.PageQuery;
import com.dongclaw.backend.common.api.PageResult;
import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.module.ai.model.billing.PointBillingRuleRecord;
import com.dongclaw.backend.module.ai.model.route.AiSceneRouteRecord;
import com.dongclaw.backend.module.ai.service.billing.PointBillingRuleService;
import com.dongclaw.backend.module.ai.service.route.AiSceneRouteService;
import com.dongclaw.backend.module.assistant.mapper.OfficialAssistantMapper;
import com.dongclaw.backend.module.assistant.mapper.OfficialAssistantSkillMapper;
import com.dongclaw.backend.module.assistant.model.official.OfficialAssistantAvatarUpdate;
import com.dongclaw.backend.module.assistant.model.official.OfficialAssistantCreation;
import com.dongclaw.backend.module.assistant.model.official.OfficialAssistantOrderUpdate;
import com.dongclaw.backend.module.assistant.model.official.OfficialAssistantRecord;
import com.dongclaw.backend.module.assistant.model.official.OfficialAssistantStatus;
import com.dongclaw.backend.module.assistant.model.official.skill.OfficialAssistantSkillCreation;
import com.dongclaw.backend.module.assistant.model.official.skill.OfficialAssistantSkillDocument;
import com.dongclaw.backend.module.assistant.model.request.official.OfficialAssistantCreateRequest;
import com.dongclaw.backend.module.assistant.model.request.official.OfficialAssistantOrderUpdateRequest;
import com.dongclaw.backend.module.assistant.model.request.official.OfficialAssistantUpdateRequest;
import com.dongclaw.backend.module.assistant.model.response.official.OfficialAssistantResponse;
import com.dongclaw.backend.module.assistant.model.response.official.OfficialAssistantSkillResponse;
import com.dongclaw.backend.module.auth.model.enums.AdminOperationEventType;
import com.dongclaw.backend.module.auth.model.enums.AdminResourceType;
import com.dongclaw.backend.module.auth.service.AdminOperationLogService;
import com.dongclaw.backend.module.avatar.model.response.AdminAvatarResponses;
import com.dongclaw.backend.module.avatar.service.AvatarResourceAdminService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.net.URI;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class OfficialAssistantService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    private final OfficialAssistantMapper assistantMapper;
    private final OfficialAssistantSkillMapper skillMapper;
    private final AiSceneRouteService routeService;
    private final PointBillingRuleService billingRuleService;
    private final AvatarResourceAdminService avatarResourceService;
    private final AdminOperationLogService operationLogService;
    private final PublicIdGenerator publicIdGenerator;

    public OfficialAssistantService(
            OfficialAssistantMapper assistantMapper,
            OfficialAssistantSkillMapper skillMapper,
            AiSceneRouteService routeService,
            PointBillingRuleService billingRuleService,
            AvatarResourceAdminService avatarResourceService,
            AdminOperationLogService operationLogService,
            PublicIdGenerator publicIdGenerator) {
        this.assistantMapper = assistantMapper;
        this.skillMapper = skillMapper;
        this.routeService = routeService;
        this.billingRuleService = billingRuleService;
        this.avatarResourceService = avatarResourceService;
        this.operationLogService = operationLogService;
        this.publicIdGenerator = publicIdGenerator;
    }

    public PageResult<OfficialAssistantResponse> page(PageQuery query) {
        final long total = assistantMapper.count();
        if (total == 0) {
            return PageResult.empty(query.pageNo(), query.pageSize());
        }
        return PageResult.of(assistantMapper.page(query).stream().map(this::response).toList(),
                query.pageNo(), query.pageSize(), total);
    }

    @Transactional
    public OfficialAssistantResponse create(
            OfficialAssistantCreateRequest request,
            AdminPrincipal principal,
            String ipAddress) {
        validateAvatarUrl(request.avatarUrl());
        if (assistantMapper.findAssistantIdByCode(request.code()) != null) {
            throw new BusinessException(BusinessCode.ASSISTANT_STATUS_CONFLICT,
                    "官方 dong虾代码已经存在");
        }
        final String assistantPublicId = publicIdGenerator.generate();
        if (assistantMapper.insertAssistant(new OfficialAssistantCreation(
                assistantPublicId, request.code(), principal.administratorId())) != 1) {
            throw new IllegalStateException("官方 dong虾身份写入异常");
        }
        final long assistantId = requiredAssistantId(assistantPublicId);
        final String configurationPublicId = publicIdGenerator.generate();
        if (assistantMapper.insertVersion(OfficialAssistantVersionFactory.fromCreate(
                configurationPublicId, assistantId, 1, request, principal)) != 1) {
            throw new IllegalStateException("官方 dong虾配置写入异常");
        }
        record(principal, AdminOperationEventType.OFFICIAL_ASSISTANT_CREATED,
                assistantPublicId, ipAddress);
        return response(requiredConfiguration(configurationPublicId));
    }

    public OfficialAssistantResponse detail(String assistantPublicId) {
        return response(required(assistantPublicId));
    }

    @Transactional
    public OfficialAssistantResponse replaceBuiltInSkills(
            String assistantPublicId,
            long version,
            List<OfficialAssistantSkillDocument> skills,
            String combinedInstruction,
            AdminPrincipal principal,
            String ipAddress) {
        final OfficialAssistantRecord current = required(assistantPublicId);
        if (current.status() != OfficialAssistantStatus.DRAFT) {
            throw new BusinessException(BusinessCode.ASSISTANT_STATUS_CONFLICT,
                    "请先编辑配置生成草稿，再替换内置 Skill");
        }
        if (current.version() != version || assistantMapper.updateDraftInstruction(
                current.id(), combinedInstruction, version) != 1) {
            throw versionConflict();
        }
        skillMapper.deleteAll(current.id());
        for (int index = 0; index < skills.size(); index++) {
            final OfficialAssistantSkillDocument skill = skills.get(index);
            if (skillMapper.insert(new OfficialAssistantSkillCreation(
                    current.id(), index, skill.name(), skill.description(),
                    skill.instruction(), skill.sourceSha256())) != 1) {
                throw new IllegalStateException("官方 dong虾内置 Skill 写入异常");
            }
        }
        record(principal, AdminOperationEventType.OFFICIAL_ASSISTANT_UPDATED,
                assistantPublicId, ipAddress);
        return response(required(assistantPublicId));
    }

    @Transactional
    public OfficialAssistantResponse update(
            String assistantPublicId,
            OfficialAssistantUpdateRequest request,
            AdminPrincipal principal,
            String ipAddress) {
        validateAvatarUrl(request.avatarUrl());
        final OfficialAssistantRecord current = required(assistantPublicId);
        final OfficialAssistantRecord updated;
        if (current.status() == OfficialAssistantStatus.DRAFT) {
            if (current.version() != request.version()) {
                throw versionConflict();
            }
            if (assistantMapper.updateDraft(
                    OfficialAssistantVersionFactory.draftUpdate(current.id(), request)) != 1) {
                throw versionConflict();
            }
            updated = requiredConfiguration(current.configurationPublicId());
        } else {
            final long nextVersion = assistantMapper.maxVersionForUpdate(current.assistantId()) + 1;
            final String configurationPublicId = publicIdGenerator.generate();
            if (assistantMapper.insertVersion(OfficialAssistantVersionFactory.fromUpdate(
                    configurationPublicId, current.assistantId(), nextVersion,
                    request, principal)) != 1) {
                throw new IllegalStateException("官方 dong虾草稿写入异常");
            }
            copyBuiltInSkills(current.id(), configurationPublicId);
            updated = requiredConfiguration(configurationPublicId);
        }
        record(principal, AdminOperationEventType.OFFICIAL_ASSISTANT_UPDATED,
                assistantPublicId, ipAddress);
        return response(updated);
    }

    @Transactional
    public OfficialAssistantResponse publish(
            String assistantPublicId,
            AdminPrincipal principal,
            String ipAddress) {
        final OfficialAssistantRecord draft = required(assistantPublicId);
        if (draft.status() != OfficialAssistantStatus.DRAFT) {
            throw new BusinessException(BusinessCode.ASSISTANT_STATUS_CONFLICT,
                    "只有草稿配置可以发布");
        }
        validateExecutionConfiguration(draft);
        final OffsetDateTime now = OffsetDateTime.now(BUSINESS_ZONE);
        assistantMapper.disableOtherActive(draft.assistantId(), draft.id(), now);
        if (assistantMapper.publish(draft.id(), draft.version(), now) != 1) {
            throw versionConflict();
        }
        record(principal, AdminOperationEventType.OFFICIAL_ASSISTANT_PUBLISHED,
                assistantPublicId, ipAddress);
        return response(requiredConfiguration(draft.configurationPublicId()));
    }

    @Transactional
    public OfficialAssistantResponse uploadAvatar(
            String assistantPublicId,
            long version,
            MultipartFile file,
            AdminPrincipal principal,
            String ipAddress) {
        final OfficialAssistantRecord current = required(assistantPublicId);
        if (current.version() != version) {
            throw versionConflict();
        }
        final AdminAvatarResponses.Resource resource = avatarResourceService.upload(
                current.name() + " 官方头像", current.sortOrder(), file,
                principal, ipAddress);
        final String avatarUrl = "/api/public/v1/avatar-resources/"
                + resource.avatarId() + "/content";
        final long resourceVersion = Long.parseLong(resource.resourceVersion());
        final OfficialAssistantRecord updated;
        if (current.status() == OfficialAssistantStatus.DRAFT) {
            if (assistantMapper.updateDraftAvatar(new OfficialAssistantAvatarUpdate(
                    current.id(), avatarUrl, resourceVersion, current.version())) != 1) {
                throw versionConflict();
            }
            updated = requiredConfiguration(current.configurationPublicId());
        } else {
            final long nextVersion = assistantMapper.maxVersionForUpdate(current.assistantId()) + 1;
            final String configurationPublicId = publicIdGenerator.generate();
            if (assistantMapper.insertVersion(OfficialAssistantVersionFactory.fromAvatar(
                    configurationPublicId, current, nextVersion,
                    avatarUrl, resourceVersion, principal)) != 1) {
                throw new IllegalStateException("官方 dong虾头像配置写入异常");
            }
            copyBuiltInSkills(current.id(), configurationPublicId);
            updated = requiredConfiguration(configurationPublicId);
        }
        record(principal, AdminOperationEventType.OFFICIAL_ASSISTANT_AVATAR_UPDATED,
                assistantPublicId, ipAddress);
        return response(updated);
    }

    @Transactional
    public List<OfficialAssistantResponse> updateOrder(
            OfficialAssistantOrderUpdateRequest request,
            AdminPrincipal principal,
            String ipAddress) {
        validateOrderItems(request.items());
        for (OfficialAssistantOrderUpdateRequest.Item item : request.items()) {
            final OfficialAssistantRecord current = required(item.assistantId());
            if (current.version() != item.version()
                    || assistantMapper.updateOrder(new OfficialAssistantOrderUpdate(
                    current.id(), item.sortOrder(), item.version())) != 1) {
                throw versionConflict();
            }
            record(principal, AdminOperationEventType.OFFICIAL_ASSISTANT_ORDER_UPDATED,
                    item.assistantId(), ipAddress);
        }
        return request.items().stream()
                .map(item -> response(required(item.assistantId())))
                .toList();
    }

    public OfficialAssistantRecord requiredActive(String assistantPublicId) {
        final OfficialAssistantRecord assistant = assistantMapper.findActive(assistantPublicId);
        if (assistant == null) {
            throw new BusinessException(BusinessCode.ASSISTANT_NOT_FOUND,
                    "已启用的官方 dong虾不存在");
        }
        return assistant;
    }

    public OfficialAssistantRecord findActive(String assistantPublicId) {
        return assistantMapper.findActive(assistantPublicId);
    }

    private void validateExecutionConfiguration(OfficialAssistantRecord assistant) {
        routeService.requireAssistantCapabilityRoutes(assistant.sceneCode());
        final AiSceneRouteRecord route = routeService.requiredActiveBySceneCode(
                assistant.sceneCode());
        final PointBillingRuleRecord rule = billingRuleService.requiredActiveByRuleKey(
                assistant.billingRuleKey());
        if (!rule.sceneCode().equals(route.sceneCode())) {
            throw new BusinessException(BusinessCode.COMMON_VALIDATION_FAILED,
                    "官方 dong虾的场景路由与积分规则不匹配");
        }
    }

    private void validateAvatarUrl(String value) {
        if (value != null && value.matches(
                "/api/public/v1/avatar-resources/[0-9A-HJKMNP-TV-Z]{26}/content")) {
            return;
        }
        try {
            final URI uri = URI.create(value);
            if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null
                    || uri.getUserInfo() != null) {
                throw new IllegalArgumentException();
            }
        } catch (IllegalArgumentException exception) {
            throw new BusinessException(BusinessCode.COMMON_VALIDATION_FAILED,
                    "官方 dong虾头像地址必须是无用户信息的 HTTPS 地址");
        }
    }

    private void validateOrderItems(List<OfficialAssistantOrderUpdateRequest.Item> items) {
        final Set<String> assistantIds = new HashSet<>();
        final Set<Integer> sortOrders = new HashSet<>();
        for (OfficialAssistantOrderUpdateRequest.Item item : items) {
            if (!assistantIds.add(item.assistantId())) {
                throw new BusinessException(BusinessCode.COMMON_VALIDATION_FAILED,
                        "官方 dong虾排序请求包含重复助手");
            }
            if (!sortOrders.add(item.sortOrder())) {
                throw new BusinessException(BusinessCode.COMMON_VALIDATION_FAILED,
                        "官方 dong虾排序值不能重复");
            }
        }
    }

    private long requiredAssistantId(String publicId) {
        final Long id = assistantMapper.findAssistantIdByPublicId(publicId);
        if (id == null) {
            throw new IllegalStateException("官方 dong虾身份写入后不可见");
        }
        return id;
    }

    private OfficialAssistantRecord required(String assistantPublicId) {
        final OfficialAssistantRecord assistant = assistantMapper.findPreferred(assistantPublicId);
        if (assistant == null) {
            throw new BusinessException(BusinessCode.ASSISTANT_NOT_FOUND,
                    "官方 dong虾不存在");
        }
        return assistant;
    }

    private OfficialAssistantRecord requiredConfiguration(String publicId) {
        final OfficialAssistantRecord assistant = assistantMapper.findByConfigurationId(publicId);
        if (assistant == null) {
            throw new IllegalStateException("官方 dong虾配置写入后不可见");
        }
        return assistant;
    }

    private OfficialAssistantResponse response(OfficialAssistantRecord record) {
        return new OfficialAssistantResponse(
                record.assistantPublicId(), record.configurationPublicId(), record.assistantCode(),
                Long.toString(record.configurationVersion()), record.status(), record.name(),
                record.roleSummary(), record.roleInstruction(), record.greeting(),
                record.sceneCode(), record.billingRuleKey(), record.billingRuleName(),
                record.avatarUrl(),
                Long.toString(record.avatarResourceVersion()), record.sortOrder(),
                record.builtInSkillCount(), skillMapper.listByVersionId(record.id()).stream()
                        .map(skill -> new OfficialAssistantSkillResponse(
                                skill.skillOrder(), skill.name(), skill.description(),
                                skill.sourceSha256()))
                        .toList(),
                Long.toString(record.version()), record.publishedAt(),
                record.createdAt(), record.updatedAt());
    }

    private void copyBuiltInSkills(long sourceVersionId, String targetConfigurationId) {
        final Long targetVersionId = assistantMapper.findVersionIdByPublicId(
                targetConfigurationId);
        if (targetVersionId == null) {
            throw new IllegalStateException("官方 dong虾新草稿写入后不可见");
        }
        final int expected = skillMapper.listByVersionId(sourceVersionId).size();
        if (expected > 0 && skillMapper.copyAll(sourceVersionId, targetVersionId) != expected) {
            throw new IllegalStateException("官方 dong虾内置 Skill 复制异常");
        }
    }

    private void record(
            AdminPrincipal principal,
            AdminOperationEventType event,
            String publicId,
            String ipAddress) {
        operationLogService.recordSuccess(
                principal.administratorId(), event, AdminResourceType.OFFICIAL_ASSISTANT,
                publicId, ipAddress);
    }

    private BusinessException versionConflict() {
        return new BusinessException(BusinessCode.COMMON_VERSION_CONFLICT,
                "官方 dong虾配置已被其他请求修改");
    }
}
