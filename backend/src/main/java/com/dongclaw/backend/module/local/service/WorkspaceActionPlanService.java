package com.dongclaw.backend.module.local.service;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.module.local.model.ClientLocalActions;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.regex.Pattern;

@Service
public class WorkspaceActionPlanService {

    private static final int MAX_ACTIONS = 20;
    private static final int MAX_CONTENT = 2 * 1024 * 1024;
    private static final Pattern LOCAL_ACTION_REQUEST = Pattern.compile(
            "(?iu)(读取|打开|查看|看一下|看看|浏览|列出|列个清单|搜索|查找|整理).{0,32}"
                    + "(U\\s*盘|本地|电脑|桌面|下载|文档|文件|文件夹|目录|[A-Za-z]:[\\\\/])"
                    + "|(U\\s*盘|本地|电脑|桌面|下载|文档|文件|文件夹|目录|[A-Za-z]:[\\\\/]).{0,32}"
                    + "(读取|打开|查看|看一下|看看|浏览|列出|列个清单|搜索|查找|整理)");
    private static final String PROTOCOL = """

            当前任务可以调用 Windows 客户端的只读本地文件能力。若需要查看本地内容，只能返回以下 JSON，不能添加 Markdown 围栏：
            {"reply":"只读动作完成后的处理说明","actions":[{"type":"LIST_DIRECTORY|READ_TEXT|SEARCH_TEXT","path":"绝对路径、桌面/下载/文档别名路径","pattern":"搜索词或 null","content":null,"arguments":[]}]}
            CREATE_ARTIFACT 用于交付真实文件，path 必须是受支持的单个成果文件名，不能包含目录；content 是完整成果源内容。支持 DOCX、PDF、XLSX、PPTX、TXT、MD、CSV，以及 JSON、XML、YAML、HTML、CSS、JavaScript、TypeScript、Vue、Python、Java、Go、Rust、C/C++、C#、PHP、Ruby、Swift、SQL、Shell、PowerShell、BAT 等文本或代码文件。DOCX/PDF 的 content 使用 Markdown；普通文本与代码文件使用最终原文；XLSX 使用严格 JSON：{"sheets":[{"name":"工作表名称","rows":[["表头"],["数据"]]}]}；PPTX 使用严格 JSON：{"slides":[{"title":"标题","bullets":["要点"]}]}。用户要求创建、生成、导出或交付文件时，必须调用 CREATE_ARTIFACT，绝对不能只在 reply 中声称文件已创建。文件创建结果由客户端返回，最终回复只能依据真实结果。
            LIST_DIRECTORY 用于只读列出目录；READ_TEXT 用于读取不超过 2 MB 的文本文件；SEARCH_TEXT 用于在指定目录或文件内搜索文本，path 和 pattern 都必须提供。允许用户明确给出的 Windows 绝对路径，也允许“桌面/文件夹”“下载/文件”“文档/文件”等常用目录写法。禁止请求删除、编辑、覆盖、写入或执行本机文件。若用户同时要求先读取本地内容再创建成果，本阶段只返回读取动作，客户端会在取得真实结果后进入成果创建阶段。最多 20 个动作。若不需要本地动作，actions 返回空数组。
            """;

    private final ObjectMapper objectMapper;

    public WorkspaceActionPlanService(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public String systemInstruction(String assistantInstruction) {
        return assistantInstruction + PROTOCOL;
    }

    /** 只有用户明确要求操作本地文件或脚本时才启用内部 JSON 协议。 */
    public boolean requested(String request) {
        return request != null && LOCAL_ACTION_REQUEST.matcher(request).find();
    }

    public ClientLocalActions.Plan parse(String text) {
        try {
            final ClientLocalActions.Plan plan = objectMapper.readValue(
                    stripFence(text), ClientLocalActions.Plan.class);
            return validate(plan);
        } catch (JsonProcessingException exception) {
            throw new BusinessException(BusinessCode.AI_PROVIDER_RESPONSE_INVALID,
                    "AI 服务没有返回有效的本地工作区动作计划");
        }
    }

    public String argumentsJson(List<String> arguments) {
        try {
            return objectMapper.writeValueAsString(arguments == null ? List.of() : arguments);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("本地动作参数序列化失败", exception);
        }
    }

    public List<String> arguments(String value) {
        if (value == null || value.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(value, new TypeReference<List<String>>() { });
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("本地动作参数记录损坏", exception);
        }
    }

    private ClientLocalActions.Plan validate(ClientLocalActions.Plan plan) {
        if (plan == null || plan.reply() == null || plan.reply().isBlank()
                || plan.reply().length() > 20_000 || plan.actions() == null
                || plan.actions().size() > MAX_ACTIONS) {
            throw invalid("本地动作计划的回复或动作数量不符合要求");
        }
        final List<ClientLocalActions.Planned> actions = plan.actions().stream()
                .map(this::validateAction).toList();
        return new ClientLocalActions.Plan(plan.reply().strip(), actions);
    }

    private ClientLocalActions.Planned validateAction(ClientLocalActions.Planned action) {
        if (action == null || action.type() == null) {
            throw invalid("本地动作缺少类型");
        }
        final String path = clean(action.path(), 1_024);
        final String pattern = clean(action.pattern(), 500);
        final String content = action.content();
        final List<String> arguments = action.arguments() == null ? List.of() : action.arguments();
        if (arguments.size() > 100 || arguments.stream().anyMatch(
                value -> value == null || value.length() > 2_000)) {
            throw invalid("Python 参数数量或长度超出限制");
        }
        switch (action.type()) {
            case LIST_DIRECTORY -> require(readPath(path) && pattern == null && content == null
                    && arguments.isEmpty(), "目录读取动作参数不完整");
            case READ_TEXT -> require(readPath(path) && pattern == null && content == null,
                    "读取动作参数不完整");
            case SEARCH_TEXT -> require(readPath(path) && pattern != null && content == null,
                    "搜索动作参数不完整");
            case WRITE_TEXT, RUN_PYTHON -> throw invalid("客户端只允许查看本机文件，禁止编辑或执行");
            case CREATE_ARTIFACT -> require(path != null && artifactName(path)
                    && content != null && content.length() <= MAX_CONTENT
                    && pattern == null && arguments.isEmpty(),
                    "成果创建动作参数不完整");
            case IMPORT_MEDIA, PRODUCE_VIDEO ->
                    throw invalid("媒体导入和视频制作动作只能由服务端生成");
        }
        return new ClientLocalActions.Planned(
                action.type(), path, pattern, content, List.copyOf(arguments));
    }

    private boolean artifactName(String path) {
        return PortableArtifactTypeCatalog.supportedFileName(path);
    }

    private boolean readPath(String path) {
        return path != null && (path.matches("(?iu)^[A-Za-z]:[\\\\/].+")
                || path.matches("(?u)^\\\\\\\\[^\\\\]+\\\\[^\\\\]+.*")
                || path.matches("(?iu)^(?:我的)?(?:桌面|下载|下载目录|文档|我的文档|"
                + "desktop|downloads|documents)(?:[：:]|[\\\\/\\s].*)?$"));
    }

    private String clean(String value, int maximum) {
        if (value == null) {
            return null;
        }
        final String cleaned = value.strip();
        if (cleaned.isEmpty() || cleaned.length() > maximum || cleaned.indexOf('\0') >= 0) {
            throw invalid("本地动作文本参数长度不符合要求");
        }
        return cleaned;
    }

    private void require(boolean condition, String message) {
        if (!condition) {
            throw invalid(message);
        }
    }

    private String stripFence(String value) {
        final String stripped = value == null ? "" : value.strip();
        if (!stripped.startsWith("```") || !stripped.endsWith("```")) {
            return stripped;
        }
        final int firstLine = stripped.indexOf('\n');
        return firstLine < 0 ? stripped : stripped.substring(firstLine + 1, stripped.length() - 3).strip();
    }

    private BusinessException invalid(String message) {
        return new BusinessException(BusinessCode.AI_PROVIDER_RESPONSE_INVALID, message);
    }
}
