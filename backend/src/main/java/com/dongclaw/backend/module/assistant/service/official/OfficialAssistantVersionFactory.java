package com.dongclaw.backend.module.assistant.service.official;

import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.module.assistant.model.official.OfficialAssistantDraftUpdate;
import com.dongclaw.backend.module.assistant.model.official.OfficialAssistantRecord;
import com.dongclaw.backend.module.assistant.model.official.OfficialAssistantStatus;
import com.dongclaw.backend.module.assistant.model.official.OfficialAssistantVersionCreation;
import com.dongclaw.backend.module.assistant.model.request.official.OfficialAssistantCreateRequest;
import com.dongclaw.backend.module.assistant.model.request.official.OfficialAssistantUpdateRequest;

final class OfficialAssistantVersionFactory {

    private OfficialAssistantVersionFactory() {
    }

    static OfficialAssistantVersionCreation fromCreate(
            String publicId, long assistantId, long configurationVersion,
            OfficialAssistantCreateRequest request, AdminPrincipal principal) {
        return new OfficialAssistantVersionCreation(
                publicId, assistantId, configurationVersion, OfficialAssistantStatus.DRAFT,
                request.name(), request.roleSummary(), request.roleInstruction(), request.greeting(),
                request.sceneCode(), request.billingRuleKey(), request.avatarUrl(),
                request.avatarResourceVersion(), request.sortOrder(), principal.administratorId());
    }

    static OfficialAssistantVersionCreation fromAvatar(
            String publicId, OfficialAssistantRecord current, long configurationVersion,
            String avatarUrl, long avatarResourceVersion, AdminPrincipal principal) {
        return new OfficialAssistantVersionCreation(
                publicId, current.assistantId(), configurationVersion,
                OfficialAssistantStatus.DRAFT, current.name(), current.roleSummary(),
                current.roleInstruction(), current.greeting(), current.sceneCode(),
                current.billingRuleKey(), avatarUrl, avatarResourceVersion,
                current.sortOrder(), principal.administratorId());
    }

    static OfficialAssistantVersionCreation fromUpdate(
            String publicId, long assistantId, long configurationVersion,
            OfficialAssistantUpdateRequest request, AdminPrincipal principal) {
        return new OfficialAssistantVersionCreation(
                publicId, assistantId, configurationVersion, OfficialAssistantStatus.DRAFT,
                request.name(), request.roleSummary(), request.roleInstruction(), request.greeting(),
                request.sceneCode(), request.billingRuleKey(), request.avatarUrl(),
                request.avatarResourceVersion(), request.sortOrder(), principal.administratorId());
    }

    static OfficialAssistantDraftUpdate draftUpdate(
            long id, OfficialAssistantUpdateRequest request) {
        return new OfficialAssistantDraftUpdate(
                id, request.name(), request.roleSummary(), request.roleInstruction(),
                request.greeting(), request.sceneCode(), request.billingRuleKey(),
                request.avatarUrl(), request.avatarResourceVersion(), request.sortOrder(),
                request.version());
    }
}
