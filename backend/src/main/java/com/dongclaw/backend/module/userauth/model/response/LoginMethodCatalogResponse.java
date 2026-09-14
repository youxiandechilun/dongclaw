package com.dongclaw.backend.module.userauth.model.response;

import java.util.List;

public record LoginMethodCatalogResponse(
        List<LoginMethodOptionResponse> options,
        boolean developmentLoginEnabled) {

    public LoginMethodCatalogResponse {
        options = List.copyOf(options);
    }
}
