package com.dongclaw.backend.module.skill.service.runtime;

import com.dongclaw.backend.module.assistant.model.runtime.AssistantExecutionProfile;
import com.dongclaw.backend.module.skill.mapper.SkillExecutionContextMapper;
import com.dongclaw.backend.module.skill.model.command.SkillExecutionContextCreation;
import com.dongclaw.backend.module.skill.model.runtime.SkillExecutionRecords;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

@Service
public class SkillExecutionContextService {

    private static final int MAX_SKILLS = 50;
    private static final int MAX_MARKDOWN_BYTES = 1024 * 1024;
    private static final int MAX_TOTAL_INSTRUCTION_CHARS = 100_000;

    private final SkillExecutionContextMapper mapper;

    public SkillExecutionContextService(SkillExecutionContextMapper mapper) {
        this.mapper = mapper;
    }

    public void snapshot(
            long taskId, long userId, AssistantExecutionProfile assistant) {
        if (assistant.assistantKind()
                != AssistantExecutionProfile.AssistantKind.CUSTOM) {
            return;
        }
        final List<SkillExecutionRecords.Package> packages = mapper.listEnabledPackages(
                userId, assistant.assistantKind().name(), assistant.assistantPublicId());
        if (packages.size() > MAX_SKILLS) {
            throw new IllegalStateException("单只 dong虾启用的 Skill 不能超过 " + MAX_SKILLS + " 个");
        }
        int totalCharacters = 0;
        for (int index = 0; index < packages.size(); index++) {
            final SkillExecutionRecords.Package source = packages.get(index);
            final String instruction = instruction(source.packageContent());
            totalCharacters = Math.addExact(totalCharacters, instruction.length());
            if (totalCharacters > MAX_TOTAL_INSTRUCTION_CHARS) {
                throw new IllegalStateException("已启用 Skill 的指令总长度超过执行限制");
            }
            if (mapper.insert(new SkillExecutionContextCreation(
                    taskId, source.installationId(), source.skillVersionId(),
                    source.skillName(), source.semanticVersion(), instruction,
                    sha256(instruction), index)) != 1) {
                throw new IllegalStateException("AI 任务 Skill 指令快照写入异常");
            }
        }
    }

    public String appendTo(long taskId, String baseInstruction) {
        final List<SkillExecutionRecords.Instruction> skills =
                mapper.listTaskInstructions(taskId);
        if (skills.isEmpty()) {
            return baseInstruction;
        }
        final StringBuilder result = new StringBuilder(baseInstruction)
                .append("\n\n以下是这只 dong虾已启用的多个 Skill。仅在用户任务相关时使用，")
                .append("若 Skill 之间有差异，以更具体且与当前任务直接相关的指令为准：");
        for (SkillExecutionRecords.Instruction skill : skills) {
            result.append("\n\n<skill name=\"").append(skill.skillName())
                    .append("\" version=\"").append(skill.semanticVersion())
                    .append("\">\n").append(skill.instruction()).append("\n</skill>");
        }
        return result.toString();
    }

    public void copy(long sourceTaskId, long targetTaskId) {
        mapper.copyTaskContexts(sourceTaskId, targetTaskId);
    }

    private String instruction(byte[] archive) {
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(archive))) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                if (!entry.isDirectory() && "SKILL.md".equalsIgnoreCase(entry.getName())) {
                    final ByteArrayOutputStream output = new ByteArrayOutputStream();
                    zip.transferTo(output);
                    if (output.size() > MAX_MARKDOWN_BYTES) {
                        throw new IllegalStateException("SKILL.md 超过 1 MiB");
                    }
                    final String markdown = output.toString(StandardCharsets.UTF_8).strip();
                    final String[] sections = markdown.split("(?m)^---\\s*$", 3);
                    return sections.length == 3 ? sections[2].strip() : markdown;
                }
            }
        } catch (IOException exception) {
            throw new IllegalStateException("已安装 Skill 包读取失败", exception);
        }
        throw new IllegalStateException("已安装 Skill 包缺少 SKILL.md");
    }

    private String sha256(String value) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(
                            value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("运行环境缺少 SHA-256", exception);
        }
    }
}
