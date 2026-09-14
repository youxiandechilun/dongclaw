package com.dongclaw.backend.module.conversation.model.response.message;

import java.util.List;

public record RecognitionResultResponse(
        String sourceImageUrl,
        List<RecognitionFieldResponse> fields,
        int uncertainCount,
        String analysis) {

    public RecognitionResultResponse {
        fields = List.copyOf(fields);
    }
}
