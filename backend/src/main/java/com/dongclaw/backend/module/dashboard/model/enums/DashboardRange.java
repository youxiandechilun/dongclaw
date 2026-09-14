package com.dongclaw.backend.module.dashboard.model.enums;

import java.time.LocalDate;

/** 仪表盘趋势的时间范围，与管理端时间筛选按钮一一对应。 */
public enum DashboardRange {

    TODAY,
    LAST_7_DAYS,
    LAST_30_DAYS,
    THIS_MONTH;

    /** 返回范围的起始日期（含当天）。 */
    public LocalDate startDate(LocalDate today) {
        return switch (this) {
            case TODAY -> today;
            case LAST_7_DAYS -> today.minusDays(6L);
            case LAST_30_DAYS -> today.minusDays(29L);
            case THIS_MONTH -> today.withDayOfMonth(1);
        };
    }
}
