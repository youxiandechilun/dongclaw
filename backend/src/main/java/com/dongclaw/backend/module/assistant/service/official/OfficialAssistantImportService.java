package com.dongclaw.backend.module.assistant.service.official;

import com.dongclaw.backend.common.web.AdminPrincipal;
import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.module.assistant.model.official.OfficialAssistantMarkdown;
import com.dongclaw.backend.module.assistant.mapper.OfficialAssistantMapper;
import com.dongclaw.backend.module.assistant.mapper.OfficialAssistantSkillMapper;
import com.dongclaw.backend.module.assistant.model.official.skill.OfficialAssistantSkillCreation;
import com.dongclaw.backend.module.assistant.model.official.skill.OfficialAssistantSkillDocument;
import com.dongclaw.backend.module.assistant.model.request.official.OfficialAssistantCreateRequest;
import com.dongclaw.backend.module.assistant.model.response.official.OfficialAssistantResponse;
import com.dongclaw.backend.module.assistant.support.OfficialAssistantMarkdownParser;
import com.dongclaw.backend.module.avatar.model.response.AdminAvatarResponses;
import com.dongclaw.backend.module.avatar.service.AvatarResourceAdminService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class OfficialAssistantImportService {

    private static final int MAX_SKILLS = 20;
    private static final int MAX_COMBINED_INSTRUCTION_CHARS = 50_000;

    private final OfficialAssistantMarkdownParser markdownParser;
    private final AvatarResourceAdminService avatarResourceService;
    private final OfficialAssistantService assistantService;
    private final OfficialAssistantMapper assistantMapper;
    private final OfficialAssistantSkillMapper skillMapper;

    public OfficialAssistantImportService(
            OfficialAssistantMarkdownParser markdownParser,
            AvatarResourceAdminService avatarResourceService,
            OfficialAssistantService assistantService,
            OfficialAssistantMapper assistantMapper,
            OfficialAssistantSkillMapper skillMapper) {
        this.markdownParser = markdownParser;
        this.avatarResourceService = avatarResourceService;
        this.assistantService = assistantService;
        this.assistantMapper = assistantMapper;
        this.skillMapper = skillMapper;
    }

    @Transactional
    public OfficialAssistantResponse importDraft(
            String sceneCode,
            String billingRuleKey,
            int sortOrder,
            List<MultipartFile> skillFiles,
            MultipartFile avatar,
            AdminPrincipal principal,
            String ipAddress) {
        if (skillFiles == null || skillFiles.isEmpty() || skillFiles.size() > MAX_SKILLS) {
            throw invalid("官方 dong虾必须上传 1 到 " + MAX_SKILLS + " 个 SKILL.md");
        }
        final OfficialAssistantMarkdown metadata = markdownParser.parse(skillFiles.getFirst());
        final List<OfficialAssistantSkillDocument> skills = skillFiles.stream()
                .map(markdownParser::parseSkill)
                .toList();
        validateUniqueSkills(skills);
        final String instruction = combinedInstruction(metadata.roleInstruction(), skills);
        final AdminAvatarResponses.Resource image = avatarResourceService.upload(
                metadata.name() + " 官方头像", sortOrder, avatar, principal, ipAddress);
        final OfficialAssistantResponse created = assistantService.create(new OfficialAssistantCreateRequest(
                metadata.code(), metadata.name(), metadata.roleSummary(),
                instruction, metadata.greeting(), sceneCode, billingRuleKey,
                "/api/public/v1/avatar-resources/" + image.avatarId() + "/content",
                Long.parseLong(image.resourceVersion()), sortOrder), principal, ipAddress);
        final Long versionId = assistantMapper.findVersionIdByPublicId(created.configurationId());
        if (versionId == null) throw new IllegalStateException("官方 dong虾配置写入后不可见");
        for (int index = 0; index < skills.size(); index++) {
            final OfficialAssistantSkillDocument skill = skills.get(index);
            if (skillMapper.insert(new OfficialAssistantSkillCreation(
                    versionId, index, skill.name(), skill.description(),
                    skill.instruction(), skill.sourceSha256())) != 1) {
                throw new IllegalStateException("官方 dong虾内置 Skill 写入异常");
            }
        }
        return assistantService.detail(created.assistantId());
    }

    @Transactional
    public OfficialAssistantResponse replaceSkills(
            String assistantId,
            long version,
            List<MultipartFile> skillFiles,
            AdminPrincipal principal,
            String ipAddress) {
        if (skillFiles == null || skillFiles.isEmpty() || skillFiles.size() > MAX_SKILLS) {
            throw invalid("官方 dong虾必须保留 1 到 " + MAX_SKILLS + " 个 SKILL.md");
        }
        final List<OfficialAssistantSkillDocument> skills = skillFiles.stream()
                .map(markdownParser::parseSkill)
                .toList();
        validateUniqueSkills(skills);
        return assistantService.replaceBuiltInSkills(
                assistantId, version, skills,
                combinedInstruction(skills.getFirst().instruction(), skills),
                principal, ipAddress);
    }

    private void validateUniqueSkills(List<OfficialAssistantSkillDocument> skills) {
        final Set<String> hashes = new HashSet<>();
        for (OfficialAssistantSkillDocument skill : skills) {
            if (!hashes.add(skill.sourceSha256())) {
                throw invalid("不能重复上传内容相同的 SKILL.md");
            }
        }
    }

    private String combinedInstruction(
            String primaryInstruction,
            List<OfficialAssistantSkillDocument> skills) {
        final StringBuilder result = new StringBuilder(primaryInstruction);
        for (int index = 1; index < skills.size(); index++) {
            final OfficialAssistantSkillDocument skill = skills.get(index);
            result.append("\n\n## 内置 Skill：").append(skill.name())
                    .append("\n").append(skill.instruction());
        }
        if (result.length() > MAX_COMBINED_INSTRUCTION_CHARS) {
            throw invalid("全部 SKILL.md 的指令总长度不能超过 50000 字符");
        }
        return result.toString();
    }

    private BusinessException invalid(String message) {
        return new BusinessException(BusinessCode.COMMON_VALIDATION_FAILED, message);
    }
}
