package com.dongclaw.backend.module.ai.service.web;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

@Component
public class WebSearchClient {

    private static final int MAX_BODY_BYTES = 1_048_576;
    private static final String USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) "
            + "AppleWebKit/537.36 Chrome/127 Safari/537.36 dongclaw/0.1";
    private final PublicWebAddressPolicy addressPolicy;
    private final HttpClient httpClient;

    public WebSearchClient(PublicWebAddressPolicy addressPolicy) {
        this.addressPolicy = addressPolicy;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3))
                .followRedirects(HttpClient.Redirect.NEVER).build();
    }

    public List<WebSource> search(String query) throws IOException, InterruptedException {
        final String encoded = URLEncoder.encode(query, StandardCharsets.UTF_8);
        try {
            final List<WebSource> duckDuckGo = parseDuckDuckGo(get(URI.create(
                    "https://html.duckduckgo.com/html/?q=" + encoded)));
            if (!duckDuckGo.isEmpty()) return duckDuckGo;
        } catch (IOException exception) {
            // 继续尝试第二个公开搜索入口；两者都失败时由调用方记录明确状态。
        }
        return parseBing(get(URI.create(
                "https://www.bing.com/search?q=" + encoded + "&count=6")));
    }

    public WebSource read(String rawUri) throws IOException, InterruptedException {
        URI current = addressPolicy.requirePublic(rawUri);
        for (int redirects = 0; redirects <= 3; redirects++) {
            final HttpResponse<InputStream> response = send(current);
            if (response.statusCode() >= 300 && response.statusCode() < 400) {
                final String location = response.headers().firstValue("location")
                        .orElseThrow(() -> new IOException("网页跳转缺少目标地址"));
                current = addressPolicy.requirePublic(current.resolve(location).toString());
                continue;
            }
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new IOException("网页返回 HTTP " + response.statusCode());
            }
            final byte[] body = limited(response.body());
            final String contentType = response.headers().firstValue("content-type").orElse("");
            if (!(contentType.contains("text/") || contentType.contains("html")
                    || contentType.contains("json") || contentType.isBlank())) {
                throw new IOException("网页不是可读取的文本内容");
            }
            final String text = new String(body, StandardCharsets.UTF_8);
            if (contentType.contains("html") || text.stripLeading().startsWith("<")) {
                final Document document = Jsoup.parse(text, current.toString());
                document.select("script,style,noscript,svg,nav,footer").remove();
                return new WebSource(document.title(), current.toString(),
                        limit(document.body() == null ? "" : document.body().text(), 16_000));
            }
            return new WebSource(current.getHost(), current.toString(), limit(text, 16_000));
        }
        throw new IOException("网页跳转次数超过限制");
    }

    static List<WebSource> parseBing(String html) {
        final Document document = Jsoup.parse(html);
        final List<WebSource> result = new ArrayList<>();
        for (Element item : document.select("li.b_algo")) {
            final Element link = item.selectFirst("h2 a[href]");
            if (link == null || !publicResult(link.attr("href"))) continue;
            final Element snippet = item.selectFirst(".b_caption p");
            result.add(new WebSource(link.text(), link.attr("href"),
                    snippet == null ? "" : snippet.text()));
            if (result.size() == 5) break;
        }
        return List.copyOf(result);
    }

    static List<WebSource> parseDuckDuckGo(String html) {
        final Document document = Jsoup.parse(html);
        final List<WebSource> result = new ArrayList<>();
        for (Element item : document.select(".result")) {
            final Element link = item.selectFirst("a.result__a[href]");
            if (link == null) continue;
            final String href = duckDuckGoTarget(link.attr("href"));
            if (!publicResult(href)) continue;
            final Element snippet = item.selectFirst(".result__snippet");
            result.add(new WebSource(link.text(), href, snippet == null ? "" : snippet.text()));
            if (result.size() == 5) break;
        }
        return List.copyOf(result);
    }

    private String get(URI uri) throws IOException, InterruptedException {
        final HttpResponse<InputStream> response = send(uri);
        if (response.statusCode() < 200 || response.statusCode() >= 300) return "";
        return new String(limited(response.body()), StandardCharsets.UTF_8);
    }

    private HttpResponse<InputStream> send(URI uri) throws IOException, InterruptedException {
        final HttpRequest request = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(5))
                .header("User-Agent", USER_AGENT).header("Accept-Language", "zh-CN,zh;q=0.9")
                .GET().build();
        return httpClient.send(request, HttpResponse.BodyHandlers.ofInputStream());
    }

    private byte[] limited(InputStream stream) throws IOException {
        try (stream) {
            final byte[] body = stream.readNBytes(MAX_BODY_BYTES + 1);
            if (body.length > MAX_BODY_BYTES) throw new IOException("网页内容超过 1 MB");
            return body;
        }
    }

    private static boolean publicResult(String value) {
        return value != null && (value.startsWith("https://") || value.startsWith("http://"));
    }

    private static String duckDuckGoTarget(String href) {
        if (!href.startsWith("//duckduckgo.com/l/?")) return href;
        final String marker = "uddg=";
        final int start = href.indexOf(marker);
        if (start < 0) return href;
        final String encoded = href.substring(start + marker.length()).split("&", 2)[0];
        return java.net.URLDecoder.decode(encoded, StandardCharsets.UTF_8);
    }

    private static String limit(String value, int maximum) {
        final String normalized = value.replaceAll("\\s+", " ").strip();
        return normalized.length() <= maximum ? normalized : normalized.substring(0, maximum);
    }

    public record WebSource(String title, String url, String content) {
    }
}
