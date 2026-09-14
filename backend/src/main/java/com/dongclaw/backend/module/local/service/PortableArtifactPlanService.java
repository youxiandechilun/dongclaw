package com.dongclaw.backend.module.local.service;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.module.local.model.ClientLocalActions;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

/** 将明确的成果文件请求转换为确定性的本地创建动作，避免让模型拼装动作协议。 */
@Service
public class PortableArtifactPlanService {

    private static final int MAX_CONTENT = 2 * 1024 * 1024;
    private static final Pattern CREATE_WORD = Pattern.compile(
            "(?iu)(创建|生成|制作|导出|写|做).{0,16}(word|docx|文档|报告|方案|总结|通知|合同|简历|论文)"
                    + "|(word|docx|文档|报告|方案|总结|通知|合同|简历|论文).{0,16}(创建|生成|制作|导出|写|做)");
    private final ArtifactFileNameService fileNameService;

    public PortableArtifactPlanService(ArtifactFileNameService fileNameService) {
        this.fileNameService = fileNameService;
    }

    public Optional<Intent> detect(String request) {
        final String value = request == null ? "" : request.strip();
        if (value.isEmpty()) {
            return Optional.empty();
        }
        final String lower = value.toLowerCase(Locale.ROOT);
        final Optional<PortableArtifactTypeCatalog.NamedArtifact> explicit =
                PortableArtifactTypeCatalog.explicit(value);
        final String extension = explicit.map(
                PortableArtifactTypeCatalog.NamedArtifact::extension)
                .orElseGet(() -> extension(lower));
        if (extension == null || !creationRequested(lower, extension)) {
            return Optional.empty();
        }
        return Optional.of(explicit
                .map(named -> new Intent(extension, named.fileName(), value, true))
                .orElseGet(() -> new Intent(
                        extension, fileName(value, extension), value, false)));
    }

    public String systemInstruction(String assistantInstruction, Intent intent) {
        return assistantInstruction + "\n\n" + switch (intent.extension()) {
            case "docx", "pdf" -> "用户要求创建真实的 " + intent.fileName()
                    + "。请直接输出完整的 Markdown 成果正文。正文只供 Windows 客户端创建文件，"
                    + "不作为聊天答复展示。"
                    + "不要输出 JSON、代码围栏、文件路径、创建说明或执行步骤；"
                    + "本地客户端会把这份正文确定性转换为文件。";
            case "xlsx" -> "用户要求创建真实的 " + intent.fileName()
                    + "。只输出严格 JSON：{\"sheets\":[{\"name\":\"工作表名称\","
                    + "\"rows\":[[\"表头\"],[\"数据\"]]}]}，不要输出代码围栏或说明。";
            case "pptx" -> "用户要求创建真实的 " + intent.fileName()
                    + "。只输出严格 JSON：{\"slides\":[{\"title\":\"标题\","
                    + "\"bullets\":[\"要点\"]}]}，不要输出代码围栏或说明。";
            case "csv" -> "用户要求创建真实的 " + intent.fileName()
                    + "。只输出完整 CSV 正文，不要输出代码围栏或说明。";
            default -> "用户要求创建真实的 " + intent.fileName()
                    + "。只输出完整成果正文，不要输出代码围栏、文件路径或说明。";
        };
    }

    public ClientLocalActions.Plan plan(Intent intent, String generatedContent) {
        final String content = stripFence(generatedContent);
        if (content.isBlank() || content.length() > MAX_CONTENT) {
            throw new BusinessException(BusinessCode.AI_PROVIDER_RESPONSE_INVALID,
                    "AI 返回的成果正文为空或过长");
        }
        final String fileName = intent.explicitFileName()
                ? intent.fileName()
                : fileNameService.artifactName(
                        intent.request(), content, intent.extension(), intent.fileName());
        final ClientLocalActions.Planned action = new ClientLocalActions.Planned(
                ClientLocalActions.Type.CREATE_ARTIFACT,
                fileName, null, content, List.of());
        return new ClientLocalActions.Plan(
                "已生成成果正文，等待 Windows 客户端创建 " + fileName + "。",
                List.of(action));
    }

    private String extension(String lower) {
        final String inferred = PortableArtifactTypeCatalog.inferredExtension(lower);
        return inferred != null ? inferred : CREATE_WORD.matcher(lower).find() ? "docx" : null;
    }

    private boolean creationRequested(String lower, String extension) {
        final boolean verb = lower.matches(
                "(?s).*(创建|生成|制作|导出|写|做|整理成|保存为).*");
        return verb || "docx".equals(extension) && CREATE_WORD.matcher(lower).find();
    }

    private String fileName(String request, String extension) {
        final String stem = List.of("工作报告", "工作总结", "项目方案", "实施方案", "会议纪要",
                        "通知", "合同", "简历", "论文", "报告", "方案", "总结", "表格", "演示文稿")
                .stream().filter(request::contains).findFirst()
                .orElse(PortableArtifactTypeCatalog.defaultStem(extension));
        return stem + "." + extension;
    }

    private String stripFence(String value) {
        final String stripped = value == null ? "" : value.strip();
        if (!stripped.startsWith("```") || !stripped.endsWith("```")) return stripped;
        final int firstLine = stripped.indexOf('\n');
        return firstLine < 0 ? stripped
                : stripped.substring(firstLine + 1, stripped.length() - 3).strip();
    }

    public record Intent(
            String extension, String fileName, String request, boolean explicitFileName) {
    }
}
