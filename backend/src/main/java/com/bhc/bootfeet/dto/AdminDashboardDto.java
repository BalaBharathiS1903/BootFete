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
        long totalTeams,
        long totalParticipants,
        long attendanceCompleted,
        List<RecentRegistration> recentRegistrations,
        List<EventCount> eventCounts
) {
    public record RecentRegistration(Long id, String teamCode, String leaderName, String college,
                                     String department, java.time.LocalDateTime createdAt) {}

    public record EventCount(
            Long eventId,
            String eventTitle, int price,
            String eventType,
            long activeCount,
            long confirmedCount,
            long qualifiedCount
    ) {}
}
