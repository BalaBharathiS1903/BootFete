package com.bhc.bootfeet.dto;

import java.math.BigDecimal;
import java.util.List;

public record AdminDashboardDto(
        long totalRegistrations,
        long paidCount,
        long freeCount,
        long pendingCount,
        BigDecimal totalRevenue,
        List<EventCount> eventCounts
) {
    public record EventCount(Long eventId, String eventTitle, long count) {}
}
