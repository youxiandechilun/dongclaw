package com.dongclaw.backend.common.web;

import jakarta.servlet.http.HttpServletRequest;

public final class ClientIpResolver {

    private ClientIpResolver() {
    }

    public static String resolve(HttpServletRequest request) {
        final String address = request.getRemoteAddr();
        return address == null || address.isBlank() ? "UNKNOWN" : address;
    }
}
