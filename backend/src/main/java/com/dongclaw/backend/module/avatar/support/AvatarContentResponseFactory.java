package com.dongclaw.backend.module.avatar.support;

import com.dongclaw.backend.module.avatar.model.record.AvatarContentRecord;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.util.concurrent.TimeUnit;

public final class AvatarContentResponseFactory {

    private AvatarContentResponseFactory() {
    }

    public static ResponseEntity<byte[]> publicContent(AvatarContentRecord content) {
        final byte[] body = content.content();
        return base(content, body.length)
                .cacheControl(CacheControl.maxAge(365, TimeUnit.DAYS)
                        .cachePublic().immutable())
                .body(body);
    }

    public static ResponseEntity<byte[]> privateContent(AvatarContentRecord content) {
        final byte[] body = content.content();
        return base(content, body.length)
                .cacheControl(CacheControl.noStore())
                .body(body);
    }

    private static ResponseEntity.BodyBuilder base(
            AvatarContentRecord content, int contentLength) {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(content.mediaType()))
                .contentLength(contentLength)
                .eTag("\"" + content.contentSha256() + "\"");
    }
}
