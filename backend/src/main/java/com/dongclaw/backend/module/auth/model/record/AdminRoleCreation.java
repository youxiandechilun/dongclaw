package com.dongclaw.backend.module.auth.model.record;

import com.dongclaw.backend.module.auth.model.enums.AdminRoleCode;
import com.dongclaw.backend.module.auth.model.enums.AdminStatus;

public record AdminRoleCreation(
        String publicId,
        AdminRoleCode roleCode,
        String roleName,
        AdminStatus status) {
}
