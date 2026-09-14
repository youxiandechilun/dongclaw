package com.dongclaw.backend.module.ai.model.request.client;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ClientTaskMediaInputRequest(
        @NotBlank
        @Pattern(regexp = "[0-9a-f]{8}-[0-9a-f]{4}-[1-5][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}")
        String materialId,
        @NotBlank @Size(max = 180) String fileName,
        @NotBlank @Pattern(regexp = "(?:image/(?:png|jpeg|webp|gif)|audio/(?:mpeg|wav|mp4|flac|ogg)|video/(?:mp4|webm|quicktime|x-msvideo|x-matroska))") String mimeType,
        @Min(1) @Max(209_715_200) long sizeBytes,
        @Size(max = 11_184_812) String dataBase64) {

    public ClientTaskMediaInputRequest {
        fileName = fileName == null ? null : fileName.strip();
        mimeType = mimeType == null ? null : mimeType.strip().toLowerCase();
        dataBase64 = dataBase64 == null ? "" : dataBase64.strip();
    }
}
