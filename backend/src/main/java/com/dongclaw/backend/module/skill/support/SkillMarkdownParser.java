package com.dongclaw.backend.module.skill.support;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.module.skill.model.enums.SkillPermissionLevel;
import com.dongclaw.backend.module.skill.model.value.SkillMarkdownMetadata;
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
public class SkillMarkdownParser {

    private static final long MAX_BYTES = 1024 * 1024;
    private static final Pattern ENTRY = Pattern.compile("^([A-Za-z][A-Za-z0-9_-]*):\\s*(.+)$");
    private static final Pattern VERSION = Pattern.compile("[0-9]+\\.[0-9]+\\.[0-9]+(?:-[0-9A-Za-z.-]+)?");

    public SkillMarkdownMetadata parse(MultipartFile file) {
        final byte[] content = read(file);
        final String markdown = new String(content, StandardCharsets.UTF_8).strip();
        final String[] parts = markdown.split("(?m)^---\\s*$", 3);
        if (parts.length != 3 || !parts[0].isBlank()) {
            throw invalid("SKILL.md 必须以 YAML 元数据区开始和结束");
        }
        final Map<String, String> metadata = metadata(parts[1]);
        final String name = required(metadata, "name", 100);
        final String summary = required(metadata, "description", 255);
        final String body = parts[2].strip();
        if (body.isBlank() || body.length() > 10_000) {
            throw invalid("SKILL.md 正文长度必须在 1 到 10000 字符之间");
        }
        final String version = metadata.getOrDefault("version", "1.0.0");
        if (!VERSION.matcher(version).matches()) {
            throw invalid("SKILL.md 的 version 必须是语义版本，例如 1.0.0");
        }
        final SkillPermissionLevel level = permissionLevel(
                metadata.getOrDefault("permission-level", "LOW"));
        return new SkillMarkdownMetadata(
                "SKILL_" + sha256(content).substring(0, 20).toUpperCase(),
                name, summary, body, version,
                metadata.getOrDefault("publisher", "dongclaw 官方"), level);
    }

    private byte[] read(MultipartFile file) {
        final String filename = file == null ? null : file.getOriginalFilename();
        if (file == null || file.isEmpty() || file.getSize() > MAX_BYTES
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

    private String required(Map<String, String> values, String key, int maxLength) {
        final String value = values.get(key);
        if (value == null || value.isBlank() || value.length() > maxLength) {
            throw invalid("SKILL.md 缺少有效的 " + key + " 字段");
        }
        return value;
    }

    private String unquote(String value) {
        if (value.length() >= 2 && ((value.startsWith("\"") && value.endsWith("\""))
                || (value.startsWith("'") && value.endsWith("'")))) {
            return value.substring(1, value.length() - 1);
        }
        return value;
    }

    private SkillPermissionLevel permissionLevel(String value) {
        try {
            return SkillPermissionLevel.valueOf(value.toUpperCase());
        } catch (IllegalArgumentException exception) {
            throw invalid("permission-level 仅支持 LOW、MEDIUM 或 HIGH");
        }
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
}
