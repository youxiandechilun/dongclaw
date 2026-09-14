package com.dongclaw.backend.module.userauth.provider;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import com.dongclaw.backend.module.userauth.model.wechat.WechatLoginModels;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

@Component
public class WechatOpenPlatformClient {

    private static final URI TOKEN_ENDPOINT =
            URI.create("https://api.weixin.qq.com/sns/oauth2/access_token");
    private static final URI USER_INFO_ENDPOINT =
            URI.create("https://api.weixin.qq.com/sns/userinfo");

    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    @Autowired
    public WechatOpenPlatformClient(ObjectMapper objectMapper) {
        this(objectMapper, HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5)).build());
    }

    WechatOpenPlatformClient(ObjectMapper objectMapper, HttpClient httpClient) {
        this.objectMapper = objectMapper;
        this.httpClient = httpClient;
    }

    public WechatLoginModels.Identity exchange(
            String appId, char[] appSecret, String authorizationCode) {
        final TokenPayload token = get(TOKEN_ENDPOINT + "?appid=" + encode(appId)
                        + "&secret=" + encode(new String(appSecret))
                        + "&code=" + encode(authorizationCode)
                        + "&grant_type=authorization_code",
                TokenPayload.class);
        if (token.errcode() != null || blank(token.accessToken()) || blank(token.openId())) {
            throw providerRejected(token.errcode());
        }
        final UserInfoPayload user = get(USER_INFO_ENDPOINT + "?access_token="
                        + encode(token.accessToken()) + "&openid=" + encode(token.openId())
                        + "&lang=zh_CN",
                UserInfoPayload.class);
        if (user.errcode() != null || blank(user.openId()) || blank(user.nickname())) {
            throw providerRejected(user.errcode());
        }
        if (!token.openId().equals(user.openId())) {
            throw new BusinessException(
                    BusinessCode.USER_AUTH_METHOD_UNAVAILABLE,
                    "微信开放平台返回的用户身份不一致");
        }
        final String unionId = blank(user.unionId()) ? token.unionId() : user.unionId();
        return new WechatLoginModels.Identity(
                user.openId(), blank(unionId) ? null : unionId, user.nickname().strip());
    }

    private <T> T get(String url, Class<T> type) {
        final HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(10))
                .header("Accept", "application/json")
                .GET()
                .build();
        try {
            final HttpResponse<String> response = httpClient.send(
                    request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() != 200) {
                throw new BusinessException(
                        BusinessCode.USER_AUTH_METHOD_UNAVAILABLE,
                        "微信开放平台当前不可用");
            }
            return objectMapper.readValue(response.body(), type);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new BusinessException(
                    BusinessCode.USER_AUTH_METHOD_UNAVAILABLE,
                    "微信开放平台请求被中断");
        } catch (IOException | IllegalArgumentException exception) {
            throw new BusinessException(
                    BusinessCode.USER_AUTH_METHOD_UNAVAILABLE,
                    "微信开放平台响应无效");
        }
    }

    private BusinessException providerRejected(Integer errorCode) {
        final String suffix = errorCode == null ? "" : "（错误码 " + errorCode + "）";
        return new BusinessException(
                BusinessCode.USER_AUTH_METHOD_UNAVAILABLE,
                "微信开放平台拒绝登录授权" + suffix);
    }

    private String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private boolean blank(String value) {
        return value == null || value.isBlank();
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record TokenPayload(
            @JsonProperty("access_token") String accessToken,
            @JsonProperty("openid") String openId,
            @JsonProperty("unionid") String unionId,
            @JsonProperty("errcode") Integer errcode) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record UserInfoPayload(
            @JsonProperty("openid") String openId,
            @JsonProperty("nickname") String nickname,
            @JsonProperty("unionid") String unionId,
            @JsonProperty("errcode") Integer errcode) {
    }
}
