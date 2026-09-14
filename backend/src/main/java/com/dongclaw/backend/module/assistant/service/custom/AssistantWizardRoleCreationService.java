package com.dongclaw.backend.module.assistant.service.custom;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.common.util.PublicIdGenerator;
import com.dongclaw.backend.module.assistant.mapper.AssistantWizardMapper;
import com.dongclaw.backend.module.assistant.mapper.CustomAssistantRoleMapper;
import com.dongclaw.backend.module.assistant.model.custom.AssistantWizardSessionRecord;
import com.dongclaw.backend.module.assistant.model.custom.CustomAssistantCommands;
import com.dongclaw.backend.module.assistant.model.custom.RoleItemType;
import com.dongclaw.backend.module.assistant.model.custom.RoleUpdatedBy;
import com.dongclaw.backend.module.assistant.model.custom.wizard.AssistantWizardRecords;
import org.springframework.stereotype.Service;

@Service
public class AssistantWizardRoleCreationService {

    private final CustomAssistantRoleMapper roleMapper;
    private final AssistantWizardMapper wizardMapper;
    private final PublicIdGenerator publicIdGenerator;

    public AssistantWizardRoleCreationService(
            CustomAssistantRoleMapper roleMapper,
            AssistantWizardMapper wizardMapper,
            PublicIdGenerator publicIdGenerator) {
        this.roleMapper = roleMapper;
        this.wizardMapper = wizardMapper;
        this.publicIdGenerator = publicIdGenerator;
    }

    public void create(long assistantId, AssistantWizardSessionRecord wizard) {
        requireDraft(wizard);
        final String rolePublicId = publicIdGenerator.generate();
        if (roleMapper.insertVersion(new CustomAssistantCommands.CreateRoleVersion(
                rolePublicId, assistantId, 1, wizard.rolePositioning().strip(),
                wizard.toneAndStyle().strip(), wizard.defaultDeliveryFormat().strip(),
                wizard.workflowPreference().strip(),
                wizard.draftGreeting() == null ? null : wizard.draftGreeting().strip(),
                wizard.draftRoleInstruction().strip(),
                RoleUpdatedBy.AI_WIZARD)) != 1) {
            throw new IllegalStateException("自定义 dong虾初始角色版本写入异常");
        }
        final Long roleVersionId = roleMapper.findVersionId(rolePublicId);
        if (roleVersionId == null) {
            throw new IllegalStateException("自定义 dong虾初始角色版本写入结果不可读");
        }
        for (AssistantWizardRecords.RoleItem item :
                wizardMapper.listRoleItems(wizard.id())) {
            if (roleMapper.insertItem(new CustomAssistantCommands.CreateRoleItem(
                    roleVersionId, RoleItemType.valueOf(item.itemType()),
                    item.sortOrder(), item.itemText())) != 1) {
                throw new IllegalStateException("自定义 dong虾初始角色条目写入异常");
            }
        }
        for (AssistantWizardRecords.RoleExample example :
                wizardMapper.listRoleExamples(wizard.id())) {
            if (roleMapper.insertExample(new CustomAssistantCommands.CreateRoleExample(
                    publicIdGenerator.generate(), roleVersionId,
                    example.userMessage(), example.assistantReply(),
                    example.sortOrder())) != 1) {
                throw new IllegalStateException("自定义 dong虾初始角色示例写入异常");
            }
        }
    }

    private void requireDraft(AssistantWizardSessionRecord wizard) {
        if (blank(wizard.rolePositioning()) || blank(wizard.toneAndStyle())
                || blank(wizard.defaultDeliveryFormat())
                || blank(wizard.workflowPreference())
                || blank(wizard.draftRoleInstruction())
                || wizard.runtimeSceneCode() != null && blank(wizard.draftGreeting())) {
            throw new BusinessException(BusinessCode.ASSISTANT_WIZARD_STATUS_CONFLICT,
                    "创建向导缺少完整角色配置");
        }
    }

    private boolean blank(String value) {
        return value == null || value.isBlank();
    }
}
