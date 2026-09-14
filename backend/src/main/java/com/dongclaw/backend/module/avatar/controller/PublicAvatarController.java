package com.dongclaw.backend.module.avatar.controller;

import com.dongclaw.backend.module.avatar.service.AvatarLibraryService;
import com.dongclaw.backend.module.avatar.support.AvatarContentResponseFactory;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/public/v1/avatar-resources")
public class PublicAvatarController {

    private static final String PUBLIC_ID_PATTERN = "[0-9A-HJKMNP-TV-Z]{26}";

    private final AvatarLibraryService libraryService;

    public PublicAvatarController(AvatarLibraryService libraryService) {
        this.libraryService = libraryService;
    }

    @GetMapping("/{avatarId}/content")
    public ResponseEntity<byte[]> content(
            @PathVariable @Pattern(regexp = PUBLIC_ID_PATTERN) String avatarId) {
        return AvatarContentResponseFactory.publicContent(
                libraryService.publicContent(avatarId));
    }
}
