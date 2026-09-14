package com.dongclaw.backend.module.conversation.model.response.session;

import java.time.OffsetDateTime;

public record SessionContextResponse(
        long usedUnits,
        long limitUnits,
        long remainingUnits,
        int usagePercent,
        boolean compactionAvailable,
        OffsetDateTime lastCompactedAt) {
}
