package com.dongclaw.backend.module.ai.service.web;

import org.springframework.stereotype.Component;

import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;

/** 阻止默认联网读取访问本机、内网、链路本地和云元数据地址。 */
@Component
public class PublicWebAddressPolicy {

    public URI requirePublic(String value) {
        final URI uri;
        try {
            uri = URI.create(value.strip());
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("网页地址格式无效", exception);
        }
        final String scheme = uri.getScheme();
        if (!("https".equalsIgnoreCase(scheme) || "http".equalsIgnoreCase(scheme))
                || uri.getHost() == null || uri.getUserInfo() != null) {
            throw new IllegalArgumentException("只允许访问无用户信息的 HTTP 或 HTTPS 公开网页");
        }
        requirePublicHost(uri.getHost());
        return uri;
    }

    private void requirePublicHost(String host) {
        try {
            for (InetAddress address : InetAddress.getAllByName(host)) {
                if (address.isAnyLocalAddress() || address.isLoopbackAddress()
                        || address.isLinkLocalAddress() || address.isSiteLocalAddress()
                        || address.isMulticastAddress() || reserved(address.getAddress())) {
                    throw new IllegalArgumentException("网页地址不能解析到本机、内网或保留网络");
                }
            }
        } catch (UnknownHostException exception) {
            throw new IllegalArgumentException("网页域名无法解析", exception);
        }
    }

    private boolean reserved(byte[] bytes) {
        if (bytes.length != 4) return false;
        final int first = Byte.toUnsignedInt(bytes[0]);
        final int second = Byte.toUnsignedInt(bytes[1]);
        return first == 0 || first == 10 || first == 127 || first >= 224
                || first == 100 && second >= 64 && second <= 127
                || first == 169 && second == 254
                || first == 172 && second >= 16 && second <= 31
                || first == 192 && second == 168
                || first == 198 && (second == 18 || second == 19);
    }
}
