package com.bhc.bootfeet.service;

import com.bhc.bootfeet.config.CacheConfig;
import com.bhc.bootfeet.entity.*;
import com.bhc.bootfeet.repository.*;
import com.bhc.bootfeet.security.*;
import jakarta.validation.constraints.*;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.*;

@Service
public class CompetitionService {
    public record Scores(@Min(0) Integer prelims, @Min(0) Integer finals, @Min(1) Integer place,
                         @NotNull Long version) {}
    public record Entry(Long id, String code, String name, String teamCode, Scores scores) {}
    public record Rank(int rank, String name, String teamCode, int score) {}
    public record Board(String title, List<Rank> rows) {}
    public record Winner(int place, String name, String teamCode) {}
    public record Overview(LocalDateTime completedAt, List<Entry> entries, List<Board> boards, List<Winner> winners) {}
    private record Points(String name, String teamCode, int score) {}

    private final EventRepository events;
    private final RegistrationRepository registrations;
    private final ExamTestRepository tests;
    private final ResultRepository results;
    private final StudentEventRepository students;
    private final EventAccessGuard access;
    private final AuditService audit;

    public CompetitionService(EventRepository events, RegistrationRepository registrations,
            ExamTestRepository tests, ResultRepository results, StudentEventRepository students,
            EventAccessGuard access, AuditService audit) {
        this.events = events;
        this.registrations = registrations;
        this.tests = tests;
        this.results = results;
        this.students = students;
        this.access = access;
        this.audit = audit;
    }

    public static void requireUnfinished(Event event) {
        if (event.getCompletedAt() != null) throw conflict("This event has been completed");
    }

    private static ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }

    private Event lock(AuthenticatedUser user, Long id) {
        Event event = events.findLockedById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        access.assertCanAccessEvent(user, id);
        requireUnfinished(event);
        return event;
    }

    @Transactional
    public void record(AuthenticatedUser user, Long eventId, Long id, Scores score) {
        Event event = lock(user, eventId);
        Registration entry = registrations.findLockedById(id)
                .filter(r -> r.getEvent().getId().equals(eventId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Registration unavailable"));
        if (entry.getStatus() != RegistrationStatus.CONFIRMED) throw conflict("Only confirmed registrations can be scored");
        if (!Objects.equals(entry.getVersion(), score.version())) throw conflict("Results have changed. Refresh before saving.");
        var types = event.getRounds().stream().flatMap(r -> r.getRoundType().scoringRounds().stream()).toList();
        if ((score.prelims() != null && !types.contains(RoundType.PRELIMS))
                || (score.finals() != null && !types.contains(RoundType.FINALS))) {
            throw conflict("This round is not scheduled for the event");
        }
        if (score.place() != null && registrations.existsByEventIdAndWinnerPlaceAndIdNot(eventId, score.place(), id)) {
            throw conflict("That place is already assigned. Clear it first.");
        }
        entry.recordScores(score.prelims(), score.finals(), score.place());
        audit.log(user.userId(), user.role(), "ROUND_ENTRY_UPDATED", "REGISTRATION", id.toString(),
                "Prelims " + score.prelims() + ", finals " + score.finals() + ", place " + score.place());
    }

    @Transactional
    @CacheEvict(value = {CacheConfig.CACHE_PUBLIC_EVENTS, CacheConfig.CACHE_PUBLIC_SCHEDULE}, allEntries = true)
    public void complete(AuthenticatedUser user, Long id) {
        Event event = lock(user, id);
        if (registrations.countByEventIdAndStatusIn(id, List.of(RegistrationStatus.PENDING)) > 0) throw conflict("Resolve outstanding registrations first");
        for (ExamTest test : tests.findByEventIdInOrderByCreatedAtDesc(List.of(id))) {
            if (!Set.of("CANCELLED", "COMPLETED").contains(test.getStatus())) {
                throw conflict("End or cancel all tests before completing the event");
            }
            if ("COMPLETED".equals(test.getStatus()) && "LIVE".equals(test.getTestMode()) && !test.isResultsPublished()) {
                throw conflict("Grade and publish all completed live tests first");
            }
        }
        event.complete();
        audit.log(user.userId(), user.role(), "EVENT_COMPLETED", "EVENT", id.toString(), event.getTitle());
    }

    @Transactional(readOnly = true)
    public Overview overview(AuthenticatedUser user, Long id) {
        boolean participant = "STUDENT".equals(user.role());
        if (participant) {
            if (!students.existsByStudentUserIdAndEventIdAndStatusIn(user.userId(), id, List.of(RegistrationStatus.CONFIRMED))) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Confirmed registration required");
            }
        } else {
            access.assertCanAccessEvent(user, id);
        }
        Event event = events.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        List<Entry> entries = new ArrayList<>();
        List<Board> boards = new ArrayList<>();
        List<Winner> winners = new ArrayList<>();
        if (!participant || event.getCompletedAt() != null) {
            for (Registration r : registrations.findByEventIdOrderByCreatedAtDesc(id)) {
                if (r.getStatus() != RegistrationStatus.CONFIRMED) continue;
                String name = r.getTeam() == null ? r.getStudent().getName() : r.getTeam().getTeamName();
                String teamCode = participant || r.getTeam() == null ? null : r.getTeam().getTeamCode();
                entries.add(new Entry(r.getId(), r.getRegistrationCode(), name, teamCode,
                        new Scores(r.getPrelimsScore(), r.getFinalsScore(), r.getWinnerPlace(), r.getVersion())));
                if (r.getWinnerPlace() != null) winners.add(new Winner(r.getWinnerPlace(), name, teamCode));
            }
            winners.sort(Comparator.comparingInt(Winner::place));
            for (RoundType type : event.getRounds().stream().flatMap(r -> r.getRoundType().scoringRounds().stream()).distinct().toList()) {
                List<Points> points = new ArrayList<>();
                for (Entry entry : entries) {
                    Integer score = type == RoundType.PRELIMS ? entry.scores().prelims() : entry.scores().finals();
                    if (score != null) points.add(new Points(entry.name(), entry.teamCode(), score));
                }
                if (!points.isEmpty()) boards.add(rank(type.label(), points));
            }
        }
        for (ExamTest test : tests.findByEventIdInOrderByCreatedAtDesc(List.of(id))) {
            if (!"LIVE".equals(test.getTestMode()) || !"COMPLETED".equals(test.getStatus()) || !test.isResultsPublished()) continue;
            List<Points> points = new ArrayList<>();
            for (Result r : results.findByTestIdOrderByScoreDescCreatedAtAsc(test.getId())) {
                if (r.isPassed() != null && !"DISQUALIFIED".equals(r.getAttempt().getStatus())) {
                    points.add(new Points(r.getStudent().getName(), null, r.getScore()));
                }
            }
            if (!points.isEmpty()) boards.add(rank(test.getTitle(), points));
        }
        return new Overview(event.getCompletedAt(), participant ? List.of() : entries, boards, winners);
    }

    private Board rank(String title, List<Points> points) {
        points.sort(Comparator.comparingInt(Points::score).reversed().thenComparing(Points::name));
        List<Rank> rows = new ArrayList<>();
        int place = 0;
        for (int i = 0; i < points.size(); i++) {
            Points current = points.get(i);
            if (i == 0 || current.score() != points.get(i - 1).score()) place = i + 1;
            rows.add(new Rank(place, current.name(), current.teamCode(), current.score()));
        }
        return new Board(title, rows);
    }
}
