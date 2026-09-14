package com.dongclaw.backend.module.assistant.service.custom;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.common.web.UserPrincipal;
import com.dongclaw.backend.module.assistant.mapper.AssistantWizardMapper;
import com.dongclaw.backend.module.assistant.mapper.CustomAssistantMapper;
import com.dongclaw.backend.module.assistant.mapper.CustomAssistantRoleMapper;
import com.dongclaw.backend.module.assistant.model.custom.AssistantWizardSessionRecord;
import com.dongclaw.backend.module.assistant.model.custom.CustomAssistantCommands;
import com.dongclaw.backend.module.assistant.model.custom.CustomAssistantRecords;
import com.dongclaw.backend.module.assistant.model.custom.RoleItemType;
import com.dongclaw.backend.module.assistant.model.custom.RoleUpdatedBy;
import com.dongclaw.backend.module.assistant.model.request.custom.CreateCustomAssistantRequest;
import com.dongclaw.backend.module.assistant.model.request.custom.DeleteCustomAssistantRequest;
import com.dongclaw.backend.module.assistant.model.request.custom.UpdateRoleInstructionRequest;
import com.dongclaw.backend.module.assistant.model.response.custom.CustomAssistantResponses;
import com.dongclaw.backend.module.avatar.mapper.AvatarResourceMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;

@Service
public class CustomAssistantService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    private final CustomAssistantMapper assistantMapper;
    private final CustomAssistantRoleMapper roleMapper;
    private final AssistantWizardMapper wizardMapper;
    private final AvatarResourceMapper avatarMapper;
    private final AssistantNameService nameService;
    private final PublicIdGenerator publicIdGenerator;
    private final AssistantWizardRoleCreationService wizardRoleCreationService;
    private final AssistantWizardSettlementService wizardSettlementService;

    public CustomAssistantService(
            CustomAssistantMapper assistantMapper,
            CustomAssistantRoleMapper roleMapper,
            AssistantWizardMapper wizardMapper,
            AvatarResourceMapper avatarMapper,
            AssistantNameService nameService,
            PublicIdGenerator publicIdGenerator,
            AssistantWizardRoleCreationService wizardRoleCreationService,
            AssistantWizardSettlementService wizardSettlementService) {
        this.assistantMapper = assistantMapper;
        this.roleMapper = roleMapper;
        this.wizardMapper = wizardMapper;
        this.avatarMapper = avatarMapper;
        this.nameService = nameService;
        this.publicIdGenerator = publicIdGenerator;
        this.wizardRoleCreationService = wizardRoleCreationService;
        this.wizardSettlementService = wizardSettlementService;
    }

    @Transactional(readOnly = true)
    public List<CustomAssistantResponses.Summary> list(UserPrincipal principal) {
        return assistantMapper.listByUser(principal.userId()).stream()
                .map(this::summary).toList();
    }

    @Transactional(readOnly = true)
    public CustomAssistantResponses.Summary detail(
            UserPrincipal principal, String assistantId) {
        return summary(required(principal.userId(), assistantId));
    }

    @Transactional
    public CustomAssistantResponses.Summary create(
            UserPrincipal principal,
            CreateCustomAssistantRequest request,
            String idempotencyKey) {
        final String normalizedName = nameService.normalize(request.name());
        final String keyHash = sha256(idempotencyKey);
        final String fingerprint = sha256(
                request.wizardSessionId() + "\0" + normalizedName
                        + "\0" + request.avatarResourceId());
        if (assistantMapper.lockUser(principal.userId()) == null) {
            throw new BusinessException(BusinessCode.USER_NOT_FOUND, "用户不存在");
        }
        final CustomAssistantRecords.CreationReplay replay =
                assistantMapper.findCreationReplay(principal.userId(), keyHash);
        if (replay != null) {
            if (!replay.requestFingerprint().equals(fingerprint)) {
                throw new BusinessException(BusinessCode.COMMON_IDEMPOTENCY_CONFLICT,
                        "相同 Idempotency-Key 已用于不同的自定义 dong虾创建请求");
            }
            return summary(required(principal.userId(), replay.assistantPublicId()));
        }
        requireValidName(principal.userId(), request.name());
        final AssistantWizardSessionRecord wizard = requiredReadyWizard(
                principal.userId(), request.wizardSessionId());
        final Long avatarId = avatarMapper.findUsableId(
                request.avatarResourceId(), principal.userId());
        if (avatarId == null) {
            throw new BusinessException(BusinessCode.AVATAR_RESOURCE_NOT_FOUND,
                    "选择的头像不存在或当前用户不可用");
        }
        final String publicId = publicIdGenerator.generate();
        if (assistantMapper.insert(new CustomAssistantCommands.CreateAssistant(
                publicId, principal.userId(), wizard.id(), request.name().strip(),
                normalizedName, avatarId, wizard.runtimeSceneCode(),
                wizard.runtimeBillingRuleKey())) != 1) {
            throw new IllegalStateException("自定义 dong虾写入异常");
        }
        final Long assistantId = assistantMapper.findId(publicId);
        if (assistantId == null) {
            throw new IllegalStateException("自定义 dong虾写入结果不可读");
        }
        wizardRoleCreationService.create(assistantId, wizard);
        if ("ACTIVE".equals(wizard.status()) && wizardMapper.markCompleted(
                wizard.id(), wizard.version(), request.name().strip(),
                OffsetDateTime.now(BUSINESS_ZONE)) != 1) {
            throw new BusinessException(BusinessCode.ASSISTANT_WIZARD_STATUS_CONFLICT,
                    "创建向导状态已经变化，请重新确认");
        }
        wizardSettlementService.settle(wizard);
        if (assistantMapper.insertCreationRequest(new CustomAssistantCommands.CreateRequest(
                principal.userId(), keyHash, fingerprint, assistantId)) != 1) {
            throw new IllegalStateException("自定义 dong虾创建幂等记录写入异常");
        }
        return summary(required(principal.userId(), publicId));
    }

    @Transactional
    public void delete(
            UserPrincipal principal,
            String assistantId,
            DeleteCustomAssistantRequest request) {
        if (!assistantId.equals(request.assistantId())) {
            throw new BusinessException(BusinessCode.COMMON_VALIDATION_FAILED,
                    "路径助手编号与请求体不一致");
        }
        final CustomAssistantRecords.Assistant assistant =
                requiredForUpdate(principal.userId(), assistantId);
        if (!assistant.normalizedName().equals(
                nameService.normalize(request.confirmedName()))) {
            throw new BusinessException(BusinessCode.COMMON_VALIDATION_FAILED,
                    "确认名称与当前助手名称不一致");
        }
        if (assistantMapper.softDelete(
                assistant.id(), principal.userId(), assistant.version(),
                OffsetDateTime.now(BUSINESS_ZONE)) != 1) {
            throw versionConflict();
        }
    }

    @Transactional(readOnly = true)
    public CustomAssistantResponses.RoleInstruction role(
            UserPrincipal principal, String assistantId) {
        required(principal.userId(), assistantId);
        return roleResponse(requiredRole(principal.userId(), assistantId));
    }

    @Transactional
    public CustomAssistantResponses.RoleInstruction updateRole(
            UserPrincipal principal,
            String assistantId,
            UpdateRoleInstructionRequest request) {
        requiredForUpdate(principal.userId(), assistantId);
        final CustomAssistantRecords.RoleVersion current =
                requiredRole(principal.userId(), assistantId);
        final long expectedVersion = parseVersion(request.version());
        if (current.configurationVersion() != expectedVersion) {
            throw versionConflict();
        }
        final List<CustomAssistantRecords.RoleItem> items =
                roleMapper.listItems(current.id());
        if (roleMapper.archive(current.id()) != 1) {
            throw versionConflict();
        }
        final String versionPublicId = publicIdGenerator.generate();
        if (roleMapper.insertVersion(new CustomAssistantCommands.CreateRoleVersion(
                versionPublicId, current.assistantId(), expectedVersion + 1,
                current.rolePositioning(), current.toneAndStyle(),
                request.defaultDeliveryFormat().strip(), current.workflowPreference(),
                current.greeting(), request.roleInstruction().strip(),
                RoleUpdatedBy.USER_EDIT)) != 1) {
            throw new IllegalStateException("自定义 dong虾角色版本写入异常");
        }
        final long versionId = requiredRoleVersionId(versionPublicId);
        copyItems(items, versionId);
        insertExamples(request.examples(), versionId);
        return roleResponse(requiredRole(principal.userId(), assistantId));
    }

    private void copyItems(
            List<CustomAssistantRecords.RoleItem> items, long versionId) {
        for (CustomAssistantRecords.RoleItem item : items) {
            if (roleMapper.insertItem(new CustomAssistantCommands.CreateRoleItem(
                    versionId, item.itemType(), item.sortOrder(), item.itemText())) != 1) {
                throw new IllegalStateException("自定义 dong虾角色条目写入异常");
            }
        }
    }

    private void insertExamples(
            List<UpdateRoleInstructionRequest.Example> examples, long versionId) {
        for (int index = 0; index < examples.size(); index++) {
            final UpdateRoleInstructionRequest.Example example = examples.get(index);
            if (roleMapper.insertExample(new CustomAssistantCommands.CreateRoleExample(
                    publicIdGenerator.generate(), versionId,
                    example.userMessage().strip(), example.assistantReply().strip(),
                    index)) != 1) {
                throw new IllegalStateException("自定义 dong虾角色示例写入异常");
            }
        }
    }

    private AssistantWizardSessionRecord requiredReadyWizard(
            long userId, String wizardId) {
        final AssistantWizardSessionRecord wizard =
                wizardMapper.findOwnedForUpdate(userId, wizardId);
        if (wizard == null) {
            throw new BusinessException(BusinessCode.ASSISTANT_WIZARD_NOT_FOUND,
                    "创建向导会话不存在");
        }
        final boolean completed = "COMPLETED".equals(wizard.status())
                && "COMPLETED".equals(wizard.step()) && wizard.completedAt() != null;
        final boolean ready = "ACTIVE".equals(wizard.status())
                && ("NAME".equals(wizard.step()) || "AVATAR".equals(wizard.step())
                || "SUMMARY".equals(wizard.step()));
        if ((!completed && !ready)
                || !wizard.expiresAt().isAfter(OffsetDateTime.now(BUSINESS_ZONE))) {
            throw new BusinessException(BusinessCode.ASSISTANT_WIZARD_STATUS_CONFLICT,
                    "创建向导尚未生成完整角色草稿");
        }
        requireWizardDraft(wizard);
        return wizard;
    }

    private void requireWizardDraft(AssistantWizardSessionRecord wizard) {
        if (blank(wizard.rolePositioning())
                || blank(wizard.toneAndStyle())
                || blank(wizard.defaultDeliveryFormat())
                || blank(wizard.workflowPreference())
                || blank(wizard.draftRoleInstruction())) {
            throw new BusinessException(BusinessCode.ASSISTANT_WIZARD_STATUS_CONFLICT,
                    "创建向导缺少完整角色配置");
        }
    }

    private boolean blank(String value) {
        return value == null || value.isBlank();
    }

    private void requireValidName(long userId, String name) {
        if (!nameService.check(userId, name).valid()) {
            throw new BusinessException(BusinessCode.COMMON_VALIDATION_FAILED,
                    "自定义 dong虾名称不符合规则");
        }
    }

    private CustomAssistantRecords.Assistant required(long userId, String publicId) {
        final CustomAssistantRecords.Assistant assistant =
                assistantMapper.findOwned(userId, publicId);
        if (assistant == null) {
            throw notFound();
        }
        return assistant;
    }

    private CustomAssistantRecords.Assistant requiredForUpdate(
            long userId, String publicId) {
        final CustomAssistantRecords.Assistant assistant =
                assistantMapper.findOwnedForUpdate(userId, publicId);
        if (assistant == null) {
            throw notFound();
        }
        return assistant;
    }

    private CustomAssistantRecords.RoleVersion requiredRole(
            long userId, String assistantId) {
        final CustomAssistantRecords.RoleVersion role =
                roleMapper.findActiveOwned(userId, assistantId);
        if (role == null) {
            throw notFound();
        }
        return role;
    }

    private long requiredRoleVersionId(String publicId) {
        final Long id = roleMapper.findVersionId(publicId);
        if (id == null) {
            throw new IllegalStateException("自定义 dong虾角色版本写入结果不可读");
        }
        return id;
    }

    private CustomAssistantResponses.Summary summary(
            CustomAssistantRecords.Assistant assistant) {
        return new CustomAssistantResponses.Summary(
                assistant.publicId(), assistant.name(), assistant.rolePositioning(),
                avatarUrl(assistant), assistant.installedSkillCount(),
                assistant.createdAt(), assistant.updatedAt());
    }

    private CustomAssistantResponses.RoleInstruction roleResponse(
            CustomAssistantRecords.RoleVersion role) {
        final List<CustomAssistantRecords.RoleItem> items =
                roleMapper.listItems(role.id());
        return new CustomAssistantResponses.RoleInstruction(
                role.assistantPublicId(), role.rolePositioning(),
                itemTexts(items, RoleItemType.CAPABLE_TASK),
                itemTexts(items, RoleItemType.EXCLUDED_TASK),
                role.toneAndStyle(), role.defaultDeliveryFormat(),
                role.workflowPreference(), itemTexts(items, RoleItemType.QUESTION),
                role.roleInstruction(),
                roleMapper.listExamples(role.id()).stream()
                        .map(example -> new CustomAssistantResponses.Example(
                                example.publicId(), example.userMessage(),
                                example.assistantReply())).toList(),
                Long.toString(role.configurationVersion()), role.updatedAt(),
                role.lastUpdatedBy());
    }

    private List<String> itemTexts(
            List<CustomAssistantRecords.RoleItem> items, RoleItemType type) {
        final List<String> result = new ArrayList<>();
        items.stream().filter(item -> item.itemType() == type)
                .forEach(item -> result.add(item.itemText()));
        return List.copyOf(result);
    }

    private String avatarUrl(CustomAssistantRecords.Assistant assistant) {
        return "/api/public/v1/avatar-resources/"
                + assistant.avatarResourcePublicId() + "/content?v="
                + assistant.avatarResourceVersion();
    }

    private long parseVersion(String value) {
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException exception) {
            throw versionConflict();
        }
    }

    private String sha256(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("运行环境缺少 SHA-256", exception);
        }
    }

    private BusinessException notFound() {
        return new BusinessException(BusinessCode.CUSTOM_ASSISTANT_NOT_FOUND,
                "自定义 dong虾不存在");
    }

    private BusinessException versionConflict() {
        return new BusinessException(BusinessCode.COMMON_VERSION_CONFLICT,
                "自定义 dong虾角色配置已经变化，请刷新后重试");
    }
}
