package com.bhc.bootfeet.dto;

import java.util.List;

public record AdminDashboardDto(
        long totalRegistrations,
        long pendingCount,
        long confirmedCount,
        long rejectedCount,
        long cancelledCount,
        long openConflictsCount,
        long venueWarningsCount,
        List<EventCount> eventCounts
) {
    public record EventCount(
            Long eventId,
            String eventTitle, int price,
            String eventType,
            long activeCount,
            long confirmedCount,
            long qualifiedCount
    ) {}
}
