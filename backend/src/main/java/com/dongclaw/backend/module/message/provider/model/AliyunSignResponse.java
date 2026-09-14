package com.dongclaw.backend.module.message.provider.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record AliyunSignResponse(
        @JsonProperty("Code") String code,
        @JsonProperty("Message") String message,
        @JsonProperty("RequestId") String requestId,
        @JsonProperty("SignStatus") Integer signStatus) {

    public boolean requestSucceeded() {
        return "OK".equals(code);
    }
}
