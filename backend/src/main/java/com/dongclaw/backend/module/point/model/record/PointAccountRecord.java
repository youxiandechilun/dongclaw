package com.dongclaw.backend.module.point.model.record;

import com.dongclaw.backend.module.user.model.enums.UserStatus;

public record PointAccountRecord(
        long id,
        long userId,
        String userPublicId,
        UserStatus userStatus,
        long availablePoints,
        long frozenPoints,
        long version) {
}
