package com.dongclaw.backend.module.auth.model.record;

import com.dongclaw.backend.module.auth.model.enums.AdminStatus;

public record AdminAccountCreation(
        String publicId,
        String username,
        String passwordHash,
        String displayName,
        AdminStatus status) {
}
