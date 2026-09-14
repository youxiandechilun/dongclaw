package com.dongclaw.backend.module.assistant.support;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.module.assistant.model.official.OfficialAssistantMarkdown;
import com.dongclaw.backend.module.assistant.model.official.skill.OfficialAssistantSkillDocument;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class OfficialAssistantMarkdownParser {

    private static final Pattern ENTRY = Pattern.compile("^([A-Za-z][A-Za-z0-9_-]*):\\s*(.+)$");
    private static final Pattern ASSISTANT_CODE = Pattern.compile("[A-Z][A-Z0-9_]{1,31}");

    public OfficialAssistantMarkdown parse(MultipartFile file) {
        final byte[] content = read(file);
        final ParsedSkill parsed = parsed(content);
        return new OfficialAssistantMarkdown(
                assistantCode(parsed.metadata(), content),
                parsed.name(), parsed.description(), parsed.instruction(),
                required(parsed.metadata(), "greeting", 500));
    }

    public OfficialAssistantSkillDocument parseSkill(MultipartFile file) {
        final byte[] content = read(file);
        final ParsedSkill parsed = parsed(content);
        return new OfficialAssistantSkillDocument(
                parsed.name(), parsed.description(), parsed.instruction(), sha256(content));
    }

    private byte[] read(MultipartFile file) {
        final String filename = file == null ? null : file.getOriginalFilename();
        if (file == null || file.isEmpty() || file.getSize() > 1024 * 1024
                || filename == null || !filename.equalsIgnoreCase("SKILL.md")) {
            throw invalid("请选择不超过 1 MiB 且文件名为 SKILL.md 的文档");
        }
        try {
            return file.getBytes();
        } catch (IOException exception) {
            throw invalid("SKILL.md 读取失败");
        }
    }

    private Map<String, String> metadata(String source) {
        final Map<String, String> values = new LinkedHashMap<>();
        for (String line : source.split("\\R")) {
            if (line.isBlank() || line.stripLeading().startsWith("#")) continue;
            final Matcher matcher = ENTRY.matcher(line.strip());
            if (!matcher.matches()) throw invalid("SKILL.md 元数据仅支持“字段: 值”格式");
            values.put(matcher.group(1).toLowerCase(), unquote(matcher.group(2).strip()));
        }
        return values;
    }

    private ParsedSkill parsed(byte[] content) {
        final String[] parts = new String(content, StandardCharsets.UTF_8)
                .strip().split("(?m)^---\\s*$", 3);
        if (parts.length != 3 || !parts[0].isBlank()) {
            throw invalid("SKILL.md 必须以 YAML 元数据区开始和结束");
        }
        final Map<String, String> metadata = metadata(parts[1]);
        final String instruction = parts[2].strip();
        if (instruction.isBlank() || instruction.length() > 20_000) {
            throw invalid("SKILL.md 正文必须包含不超过 20000 字符的指令");
        }
        return new ParsedSkill(
                required(metadata, "name", 64),
                required(metadata, "description", 255),
                instruction, metadata);
    }

    private String required(Map<String, String> values, String key, int maxLength) {
        final String value = values.get(key);
        if (value == null || value.isBlank() || value.length() > maxLength) {
            throw invalid("SKILL.md 缺少有效的 " + key + " 字段");
        }
        return value;
    }

    private String assistantCode(Map<String, String> values, byte[] content) {
        final String configured = values.get("code");
        if (configured == null) {
            return "OFFICIAL_" + sha256(content).substring(0, 16).toUpperCase();
        }
        if (!ASSISTANT_CODE.matcher(configured).matches()) {
            throw invalid("SKILL.md 的 code 字段必须是 2 到 32 位大写字母、数字或下划线");
        }
        return configured;
    }

    private String unquote(String value) {
        if (value.length() >= 2 && ((value.startsWith("\"") && value.endsWith("\""))
                || (value.startsWith("'") && value.endsWith("'")))) {
            return value.substring(1, value.length() - 1);
        }
        return value;
    }

    private String sha256(byte[] content) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(content));
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("运行环境缺少 SHA-256", exception);
        }
    }

    private BusinessException invalid(String message) {
        return new BusinessException(BusinessCode.COMMON_VALIDATION_FAILED, message);
    }

    private record ParsedSkill(
            String name,
            String description,
            String instruction,
            Map<String, String> metadata) {
    }
}
