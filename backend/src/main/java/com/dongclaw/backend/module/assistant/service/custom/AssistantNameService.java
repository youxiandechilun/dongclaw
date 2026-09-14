package com.dongclaw.backend.module.assistant.service.custom;

import com.dongclaw.backend.module.assistant.mapper.CustomAssistantMapper;
import com.dongclaw.backend.module.assistant.model.response.custom.CustomAssistantResponses;
import org.springframework.stereotype.Service;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
public class AssistantNameService {

    private static final int MINIMUM_CODE_POINTS = 5;
    private static final int MAXIMUM_CODE_POINTS = 20;
    private static final Set<String> IMPERSONATION_TERMS = Set.of(
            "官方", "管理员", "平台", "系统助手", "官方客服");

    private final CustomAssistantMapper assistantMapper;

    public AssistantNameService(CustomAssistantMapper assistantMapper) {
        this.assistantMapper = assistantMapper;
    }

    public CustomAssistantResponses.NameCheck check(long userId, String value) {
        final String normalized = normalize(value);
        final int length = normalized.codePointCount(0, normalized.length());
        final boolean prefix = normalized.startsWith("dong");
        final boolean lengthValid = length >= MINIMUM_CODE_POINTS
                && length <= MAXIMUM_CODE_POINTS;
        final boolean officialUnique =
                assistantMapper.countActiveOfficialName(normalized) == 0;
        final boolean userUnique =
                assistantMapper.countOwnedName(userId, normalized) == 0;
        final boolean contentSafe = contentSafe(normalized);
        final List<CustomAssistantResponses.NameRule> rules = List.of(
                rule(CustomAssistantResponses.NameRuleKey.DONG_PREFIX,
                        "以 dong 开头", prefix, "名称必须以 dong 开头"),
                rule(CustomAssistantResponses.NameRuleKey.LENGTH,
                        "名称长度", lengthValid, "名称长度必须在 5 到 20 个字符之间"),
                rule(CustomAssistantResponses.NameRuleKey.NOT_OFFICIAL_DUPLICATE,
                        "不与官方 dong虾重名", officialUnique, "名称与官方 dong虾重复"),
                rule(CustomAssistantResponses.NameRuleKey.NOT_USER_DUPLICATE,
                        "不与我的 dong虾重名", userUnique, "你已经使用过这个名称"),
                rule(CustomAssistantResponses.NameRuleKey.CONTENT_SAFE,
                        "不冒充平台身份且不含控制字符", contentSafe,
                        "名称包含不可使用的冒充词或控制字符"));
        return new CustomAssistantResponses.NameCheck(
                rules.stream().allMatch(CustomAssistantResponses.NameRule::passed), rules);
    }

    public String normalize(String value) {
        if (value == null) {
            return "";
        }
        return Normalizer.normalize(value.strip(), Normalizer.Form.NFKC)
                .toLowerCase(Locale.ROOT);
    }

    private boolean contentSafe(String value) {
        if (value.codePoints().anyMatch(Character::isISOControl)) {
            return false;
        }
        return IMPERSONATION_TERMS.stream().noneMatch(value::contains);
    }

    private CustomAssistantResponses.NameRule rule(
            CustomAssistantResponses.NameRuleKey key,
            String label,
            boolean passed,
            String failureMessage) {
        return new CustomAssistantResponses.NameRule(
                key, label, passed, passed ? null : failureMessage);
    }
}
