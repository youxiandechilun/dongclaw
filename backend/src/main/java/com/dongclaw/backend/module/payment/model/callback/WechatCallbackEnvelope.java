package com.dongclaw.backend.module.payment.model.callback;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record WechatCallbackEnvelope(
        String id,
        @JsonProperty("create_time") String createTime,
        @JsonProperty("resource_type") String resourceType,
        @JsonProperty("event_type") String eventType,
        String summary,
        Resource resource) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Resource(
            String algorithm,
            String ciphertext,
            @JsonProperty("associated_data") String associatedData,
            String nonce,
            @JsonProperty("original_type") String originalType) {
    }
}
