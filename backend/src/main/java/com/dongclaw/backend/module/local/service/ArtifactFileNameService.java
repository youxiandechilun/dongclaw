package com.dongclaw.backend.module.local.service;

import org.springframework.stereotype.Service;

import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 为本地成果生成简短、可读且与内容相关的文件名。 */
@Service
public class ArtifactFileNameService {

    private static final int MAX_STEM_LENGTH = 48;
    private static final Pattern WINDOWS_PATH = Pattern.compile(
            "(?iu)(?:[A-Za-z]:[\\\\/]|(?:我的)?(?:桌面|下载|文档)[\\\\/])"
                    + "[^\\s，,。；;！!？?\\\"'<>|*]+"
                    + "(?:[\\\\/]([^\\s\\\\/，,。；;！!？?\\\"'<>|*]+))?");
    private static final Pattern NATURAL_FOLDER = Pattern.compile(
            "(?iu)(?:我的)?(?:桌面|下载|文档)(?:上|里|中的)?[\\s，,]*(?:的)?"
                    + "([^\\s，,。；;！!？?]{2,24}?)(?:文件夹|目录)");
    private static final Pattern MARKDOWN_HEADING = Pattern.compile(
            "(?m)^\\s*#{1,6}\\s+(.{2,100})\\s*$");
    private static final Pattern JSON_TITLE = Pattern.compile(
            "(?iu)\\\"(?:title|name)\\\"\\s*:\\s*\\\"([^\\\"]{2,100})\\\"");
    private static final Pattern LEADING_REQUEST = Pattern.compile(
            "(?iu)^(?:(?:请|麻烦|劳驾)?(?:帮我|给我|为我)?|我(?:想要|需要)|能否|可以)?"
                    + "(?:创建|生成|制作|导出|写出?|做出?|整理成|保存为)?"
                    + "(?:一个|一份|一篇|一张|一段|一下)?(?:关于)?");
    private static final Pattern FORMAT_WORDS = Pattern.compile(
            "(?iu)\\b(?:word|docx|excel|xlsx|powerpoint|pptx?|pdf|markdown|md|txt|csv)\\b"
                    + "|Word文档|PDF文档|Excel表格|电子表格|演示文稿|PPT文件|"
                    + "文档文件|文档|文件|图片|图像|照片|视频|短片");
    private static final Pattern CREATION_WORDS = Pattern.compile(
            "(?iu)(?:请|麻烦|帮我|给我|为我|创建|生成|制作|导出|写出?|做出?|"
                    + "整理成|保存为|内容是|主题是|一份|一篇|一张|一段|一个)");
    private static final Pattern UNSAFE = Pattern.compile("[<>:\"/\\\\|?*\\p{Cntrl}]");
    private static final Pattern SEPARATORS = Pattern.compile(
            "[\\s，,。；;：:！!？?、/\\\\|]+|[-—_]{2,}");
    private static final Set<String> GENERIC = Set.of(
            "工作报告", "工作总结", "报告", "总结", "方案", "数据", "数据表",
            "表格", "演示文稿", "标题", "正文", "生成图片", "生成视频", "自动制作视频");

    public String artifactName(
            String request, String generatedContent, String extension, String fallbackStem) {
        final String requestStem = stem(request);
        final String contentStem = contentStem(generatedContent);
        final String pathStem = pathStem(request);
        return choose(pathStem, requestStem, contentStem, fallbackStem) + "." + extension;
    }

    public String mediaName(String prompt, boolean video) {
        final String fallback = video ? "生成视频" : "生成图片";
        final String extension = video ? "mp4" : "jpg";
        return choose("", stem(prompt), "", fallback) + "." + extension;
    }

    private String contentStem(String content) {
        final String value = content == null ? "" : content.strip();
        if (value.isEmpty()) return "";
        final Matcher heading = MARKDOWN_HEADING.matcher(value);
        if (heading.find()) return stem(heading.group(1));
        final Matcher jsonTitle = JSON_TITLE.matcher(value);
        if (jsonTitle.find()) return stem(jsonTitle.group(1));
        return "";
    }

    private String choose(
            String pathStem, String requestStem, String contentStem, String fallback) {
        if (meaningful(pathStem)) return limit(pathStem);
        final String request = meaningful(requestStem) ? requestStem : "";
        final String content = meaningful(contentStem) ? contentStem : "";
        if (!request.isEmpty() && !content.isEmpty()) {
            if (request.contains(content) || content.contains(request)) {
                return limit(request.length() >= content.length() ? request : content);
            }
            return limit(request);
        }
        if (!request.isEmpty()) return limit(request);
        if (!content.isEmpty()) return limit(content);
        return limit(stem(fallback).isEmpty() ? "未命名成果" : stem(fallback));
    }

    private String pathStem(String request) {
        if (request == null || request.isBlank()) return "";
        final Matcher matcher = WINDOWS_PATH.matcher(request);
        if (!matcher.find()) {
            final Matcher natural = NATURAL_FOLDER.matcher(request);
            return natural.find() ? stem(natural.group(1)) : "";
        }
        final String matched = matcher.group();
        String leaf = matcher.group(1);
        if (leaf == null || leaf.isBlank()) {
            final String normalized = matched.replace('\\', '/');
            leaf = normalized.substring(normalized.lastIndexOf('/') + 1);
        }
        final int extension = leaf.lastIndexOf('.');
        if (extension > 0) leaf = leaf.substring(0, extension);
        return stem(leaf);
    }

    private boolean meaningful(String value) {
        if (value == null || value.isBlank()) return false;
        final String normalized = value.toLowerCase(Locale.ROOT);
        return normalized.length() >= 2 && !GENERIC.contains(normalized);
    }

    private String stem(String source) {
        if (source == null || source.isBlank()) return "";
        String value = source.strip();
        value = LEADING_REQUEST.matcher(value).replaceFirst("");
        value = FORMAT_WORDS.matcher(value).replaceAll(" ");
        value = CREATION_WORDS.matcher(value).replaceAll(" ");
        value = UNSAFE.matcher(value).replaceAll(" ");
        value = SEPARATORS.matcher(value).replaceAll("-");
        value = value.replaceAll("^[. _-]+|[. _-]+$", "");
        value = value.replaceAll("(?iu)^(?:关于|针对|整理|研究|调研|一下|目前)+", "");
        value = value.replaceAll("(?iu)(?:的|了|没了|即可|就行|谢谢)[。！!？?]*$", "");
        value = value.replaceAll("^[. _-]+|[. _-]+$", "");
        return limit(value);
    }

    private String limit(String value) {
        if (value.length() <= MAX_STEM_LENGTH) return value;
        return value.substring(0, MAX_STEM_LENGTH).replaceAll("[. _-]+$", "");
    }
}
