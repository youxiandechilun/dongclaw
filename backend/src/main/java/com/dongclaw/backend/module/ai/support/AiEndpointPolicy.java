package com.dongclaw.backend.module.ai.support;

import com.dongclaw.backend.common.error.BusinessCode;
import com.dongclaw.backend.common.error.BusinessException;
import org.springframework.stereotype.Component;

import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;

@Component
public class AiEndpointPolicy {

    public String normalize(String value) {
        final URI uri;
        try {
            uri = URI.create(value.strip());
        } catch (IllegalArgumentException exception) {
            throw invalid("AI 服务基础地址格式无效");
        }
        if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null
                || uri.getUserInfo() != null || uri.getQuery() != null || uri.getFragment() != null) {
            throw invalid("AI 服务基础地址必须是无用户信息、查询参数和片段的 HTTPS 地址");
        }
        final String normalized = uri.toString();
        return normalized.endsWith("/") ? normalized : normalized + "/";
    }

    public void requirePublicResolution(String normalizedUri) {
        final String host = URI.create(normalizedUri).getHost();
        try {
            for (InetAddress address : InetAddress.getAllByName(host)) {
                if (address.isAnyLocalAddress() || address.isLoopbackAddress()
                        || address.isLinkLocalAddress() || address.isSiteLocalAddress()
                        || address.isMulticastAddress()) {
                    throw invalid("AI 服务基础地址不能解析到本机或私有网络");
                }
            }
        } catch (UnknownHostException exception) {
            throw new BusinessException(BusinessCode.AI_SERVICE_UNAVAILABLE, "AI 服务域名无法解析");
        }
    }

    private BusinessException invalid(String message) {
        return new BusinessException(BusinessCode.AI_SERVICE_CONFIG_INVALID, message);
    }
}
