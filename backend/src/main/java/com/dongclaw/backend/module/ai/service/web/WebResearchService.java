package com.dongclaw.backend.module.ai.service.web;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class WebResearchService {

    private static final Logger LOGGER = LoggerFactory.getLogger(WebResearchService.class);
    private static final Pattern URL = Pattern.compile("https?://\\S+", Pattern.CASE_INSENSITIVE);
    private static final Pattern GREETING = Pattern.compile(
            "(?iu)^(你好|您好|嗨|hi|hello|谢谢|感谢|在吗)[呀啊吗！!。,.，\\s]*$");
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");
    private final WebSearchClient client;

    @Value("${dongclaw.web-research.enabled:true}")
    private boolean enabled = true;

    public WebResearchService(WebSearchClient client) {
        this.client = client;
    }

    /** 默认联网：公开 URL 优先读取，其余有实际内容的问题自动搜索。失败不阻断主任务。 */
    public ResearchContext research(String request) {
        final String value = request == null ? "" : request.strip();
        if (!enabled || value.length() < 2 || GREETING.matcher(value).matches()) {
            return ResearchContext.empty();
        }
        final Set<String> urls = urls(value);
        final List<WebSearchClient.WebSource> sources = new ArrayList<>();
        String failure = null;
        try {
            if (!urls.isEmpty()) {
                for (String url : urls.stream().limit(2).toList()) sources.add(client.read(url));
            } else {
                sources.addAll(client.search(value));
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            failure = "联网读取被中断";
        } catch (RuntimeException | java.io.IOException exception) {
            failure = exception.getMessage() == null ? "联网读取失败" : exception.getMessage();
            LOGGER.warn("Default web research failed: {}", failure);
        }
        if (sources.isEmpty()) return ResearchContext.failed(failure == null ? "没有找到可用来源" : failure);
        return ResearchContext.found(format(sources));
    }

    private Set<String> urls(String request) {
        final Set<String> result = new LinkedHashSet<>();
        final Matcher matcher = URL.matcher(request);
        while (matcher.find() && result.size() < 2) {
            result.add(matcher.group().replaceAll("[，,。；;！!？?）)\\]}>]+$", ""));
        }
        return result;
    }

    private String format(List<WebSearchClient.WebSource> sources) {
        final StringBuilder result = new StringBuilder("\n\n自动联网取得的实时来源（检索时间：")
                .append(OffsetDateTime.now(BUSINESS_ZONE)).append("）：\n");
        int index = 1;
        for (WebSearchClient.WebSource source : sources.stream().limit(5).toList()) {
            result.append("[来源").append(index++).append("] ")
                    .append(source.title()).append('\n')
                    .append("网址：").append(source.url()).append('\n')
                    .append("内容：").append(source.content()).append("\n\n");
        }
        return result.toString();
    }

    public record ResearchContext(String instructionSuffix, String promptSuffix) {
        static ResearchContext empty() {
            return new ResearchContext("", "");
        }

        static ResearchContext found(String prompt) {
            return new ResearchContext(
                    "\n系统已默认联网并提供真实来源。涉及实时事实时必须依据来源回答，"
                            + "在相关段落使用[来源N]标注，不得编造未提供的网页或数据。",
                    prompt);
        }

        static ResearchContext failed(String reason) {
            return new ResearchContext(
                    "\n系统已尝试默认联网，但本次没有取得可用来源。涉及最新事实时必须明确说明未能实时核验。",
                    "\n\n自动联网状态：" + reason + "。\n");
        }
    }
}
