package com.dongclaw.backend.module.message.provider.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record AliyunSmsResponse(
        @JsonProperty("Code") String code,
        @JsonProperty("Message") String message,
        @JsonProperty("RequestId") String requestId,
        @JsonProperty("BizId") String bizId) {

    public boolean accepted() {
        return "OK".equals(code);
    }
}
