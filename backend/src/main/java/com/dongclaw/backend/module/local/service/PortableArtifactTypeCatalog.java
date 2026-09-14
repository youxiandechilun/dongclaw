package com.dongclaw.backend.module.local.service;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class PortableArtifactTypeCatalog {

    private static final List<String> EXTENSIONS = List.of(
            "docx", "pdf", "xlsx", "pptx", "txt", "md", "csv",
            "json", "jsonl", "xml", "yaml", "yml", "toml", "ini", "conf", "log",
            "html", "htm", "css", "scss", "less", "js", "mjs", "cjs", "jsx",
            "ts", "tsx", "vue", "py", "java", "kt", "kts", "go", "rs", "c",
            "h", "cpp", "hpp", "cs", "php", "rb", "swift", "sql", "sh", "bash",
            "ps1", "bat", "cmd");
    private static final Set<String> SUPPORTED = Set.copyOf(EXTENSIONS);
    private static final Pattern EXPLICIT_NAME = Pattern.compile(
            "(?iu)([\\p{L}\\p{N}_.\\-（）()]{1,120}\\.(" +
                    String.join("|", EXTENSIONS) + "))");
    private static final Pattern REQUEST_PREFIX = Pattern.compile(
            "(?iu)^(?:请|帮我|给我|麻烦|创建|生成|制作|导出|写入|写|做|"
                    + "保存为|另存为|一个|一份|一篇)+");

    private PortableArtifactTypeCatalog() {
    }

    static Optional<NamedArtifact> explicit(String request) {
        final Matcher matcher = EXPLICIT_NAME.matcher(request == null ? "" : request);
        if (!matcher.find()) return Optional.empty();
        final String matchedName = sanitize(matcher.group(1));
        final String cleanedName = REQUEST_PREFIX.matcher(matchedName).replaceFirst("");
        return Optional.of(new NamedArtifact(
                cleanedName.isBlank() ? matchedName : cleanedName,
                matcher.group(2).toLowerCase(Locale.ROOT)));
    }

    static boolean supportedFileName(String value) {
        if (value == null || value.contains("/") || value.contains("\\")) return false;
        final int separator = value.lastIndexOf('.');
        return separator > 0 && separator < value.length() - 1
                && SUPPORTED.contains(value.substring(separator + 1).toLowerCase(Locale.ROOT));
    }

    static String inferredExtension(String lower) {
        if (lower.matches("(?s).*\\bpdf\\b.*") || lower.contains("pdf文件")) return "pdf";
        if (lower.contains("excel") || lower.contains("xlsx") || lower.contains("电子表格")) return "xlsx";
        if (lower.contains("pptx") || lower.contains("ppt") || lower.contains("演示文稿")) return "pptx";
        if (lower.matches("(?s).*\\bcsv\\b.*")) return "csv";
        if (lower.matches("(?s).*\\bjsonl?\\b.*")) return lower.contains("jsonl") ? "jsonl" : "json";
        if (lower.contains("yaml") || lower.contains("yml")) return "yaml";
        if (lower.matches("(?s).*\\bxml\\b.*")) return "xml";
        if (lower.contains("html") || lower.contains("网页文件")) return "html";
        if (lower.matches("(?s).*\\bcss\\b.*") || lower.contains("样式文件")) return "css";
        if (lower.contains("vue") || lower.contains("vue组件")) return "vue";
        if (lower.contains("react tsx") || lower.contains("tsx组件")) return "tsx";
        if (lower.contains("react jsx") || lower.contains("jsx组件")) return "jsx";
        if (lower.contains("typescript") || lower.matches("(?s).*\\btsx?\\b.*")) return "ts";
        if (lower.contains("javascript") || lower.matches("(?s).*\\bjsx?\\b.*")) return "js";
        if (lower.contains("python") || lower.matches("(?s).*\\bpy\\b.*")) return "py";
        if (lower.contains("java文件") || lower.contains("java代码")) return "java";
        if (lower.contains("kotlin")) return "kt";
        if (lower.contains("golang") || lower.contains("go代码")) return "go";
        if (lower.contains("rust")) return "rs";
        if (lower.contains("c++") || lower.contains("cpp")) return "cpp";
        if (lower.contains("c#") || lower.contains("csharp")) return "cs";
        if (lower.matches("(?s).*\\bc语言.*")) return "c";
        if (lower.contains("php")) return "php";
        if (lower.contains("ruby")) return "rb";
        if (lower.contains("swift")) return "swift";
        if (lower.matches("(?s).*\\bsql\\b.*")) return "sql";
        if (lower.contains("powershell")) return "ps1";
        if (lower.contains("批处理") || lower.matches("(?s).*\\bbat\\b.*")) return "bat";
        if (lower.contains("shell脚本") || lower.contains("bash脚本")) return "sh";
        if (lower.matches("(?s).*\\btxt\\b.*") || lower.contains("纯文本")
                || lower.contains("代码文件")) return "txt";
        if (lower.matches("(?s).*\\bmd\\b.*") || lower.contains("markdown")) return "md";
        return null;
    }

    static String defaultStem(String extension) {
        return switch (extension) {
            case "docx" -> "Word文档";
            case "pdf" -> "PDF文档";
            case "xlsx" -> "Excel表格";
            case "pptx" -> "演示文稿";
            case "csv" -> "数据表";
            case "md" -> "Markdown文档";
            case "txt" -> "文本文档";
            case "html" -> "index";
            case "css" -> "styles";
            case "vue" -> "App";
            case "jsx", "tsx" -> "App";
            case "js", "ts", "py", "java", "kt", "go", "rs", "c", "cpp", "cs",
                    "php", "rb", "swift", "sql", "sh", "ps1", "bat", "cmd" -> "main";
            default -> "数据文件";
        };
    }

    private static String sanitize(String value) {
        return value.strip().replaceAll("[<>:\"/\\\\|?*]", "_");
    }

    record NamedArtifact(String fileName, String extension) {
    }
}
