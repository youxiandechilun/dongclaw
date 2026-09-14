package com.dongclaw.backend.module.skill.model.query;

public record ClientSkillQuery(
        long userId,
        int pageNo,
        int pageSize,
        String keyword,
        String categoryId,
        String pricing,
        boolean compatibleOnly) {

    public long offset() {
        return Math.multiplyExact((long) pageNo - 1, pageSize);
    }
}
