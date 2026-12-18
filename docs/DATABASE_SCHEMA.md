# BOOTFETE 2027 — Database Schema (MySQL 8 / Flyway V1–V10)

All schema changes are managed automatically via Flyway migrations (`V1__baseline.sql` through `V10__bootfete_v2_schema.sql`). Zero payment columns, fee columns, or `PAID` statuses exist in the schema.

## Entity Relationship Diagram

```mermaid
erDiagram
    ROLES ||--o{ USERS : assigns
    USERS ||--o| EVENTS : assigned_as_event_head
    VENUES ||--o{ ROUNDS : hosts
    EVENTS ||--o{ ROUNDS : has_rounds
    STUDENTS ||--o{ TEAMS : leads
    TEAMS ||--o{ TEAM_MEMBERS : contains
    STUDENTS ||--o{ TEAM_MEMBERS : belongs_to
    EVENTS ||--o{ REGISTRATIONS : receives
    STUDENTS ||--o{ REGISTRATIONS : submits
    TEAMS ||--o{ REGISTRATIONS : links_to
    REGISTRATIONS ||--o{ STUDENT_EVENT : creates_slot_rows
    STUDENTS ||--o{ STUDENT_EVENT : participates
    EVENTS ||--o{ STUDENT_EVENT : hosts_participant
    EVENTS ||--o{ REGISTRATION_CONFLICTS : logs_import_conflicts
    EVENTS ||--o{ MESSAGES : scopes
    REGISTRATIONS ||--o{ MESSAGES : attaches_thread
    USERS ||--o{ MESSAGES : sends
    USERS ||--o{ AUDIT_LOGS : records
    EVENTS ||--o{ QUESTION_BANKS : owns
    QUESTION_BANKS ||--o{ QUESTIONS : contains
    EVENTS ||--o{ TESTS : schedules
    TESTS ||--o{ TEST_QUESTIONS : includes
    TESTS ||--o{ ATTEMPTS : tracks
    STUDENTS ||--o{ ATTEMPTS : writes
    ATTEMPTS ||--o{ ANSWERS : saves
    ATTEMPTS ||--o{ VIOLATIONS : logs
    ATTEMPTS ||--o| RESULTS : evaluates
```

## Core Tables Summary

| Table | Purpose & Key Constraints |
|---|---|
| `roles`, `users` | Role-based accounts (`ADMIN`, `EVENT_HEAD`, `STUDENT`), `full_name`, `department`, `staff_code`, `phone`, `token_version` (JWT logout/revocation), `otp_hash`, expiry, error count, request time, delivery state and active state. Historical password columns are unused. |
| `venues` | Campus rooms & halls (`name` UNIQUE, `building`, `capacity`). Seeded with `CS Lab 4`, `CS 202`, `CS 203`, `CS 204`, `Multipurpose Auditorium`, `GJ Block Seminar Hall`. |
| `events` | 8 seeded fest events (editable by Admin). Fields: `title` (UNIQUE), `event_type` (`INDIVIDUAL`/`TEAM`), `min_team_size`, `max_team_size`, `is_open`, `event_lead_user_id` (UNIQUE 1:1), `staff_coordinator_name` (display text), `price` (integer INR, default 150). |
| `rounds` | Event rounds (`PRELIMS`, `FINALS`). Fields: `event_id`, `round_type`, `round_date`, `start_time`, `end_time`, `venue_id`. `UNIQUE(event_id, round_type)` + composite index `idx_rounds_venue_date`. |
| `students` | Participant master identity keyed by `register_no` (UNIQUE) and `email` (UNIQUE), linked to a provisional or confirmed user. Students, messages and teams support archival. |
| `teams`, `team_members` | Team metadata (`team_code` UNIQUE, `access_token` UNIQUE UUID for public `/team/{accessToken}` workspace) and roster rows `UNIQUE(team_id, student_id)`. |
| `registrations` | Primary registration record: `registration_code` (UNIQUE), `status` (`PENDING`, `CONFIRMED`, `REJECTED`, `CANCELLED`), `source` (`WEBSITE`, `GOOGLE_FORM`, `CSV_IMPORT`, `MANUAL`, `ADMIN_OVERRIDE`), `team_id`, `override_by_user_id`, `override_reason`, `@Version`. |
| `student_event` | Normalized enforcement table (1 row per student per event including every team member): `UNIQUE(student_id, event_id)`, `team_id`, `status`, `qualified` (finalist marker), `qualified_by_user_id`. |
| `registration_conflicts` | Failed Google Form / CSV rows stored with `conflict_reason`, `source`, `members_json`, `status` (`OPEN`, `RESOLVED`, `DISMISSED`). |
| `messages` | Scoped communication thread per `event_id` and optional `registration_id` (`recipient_scope`, `sent_via_email`, `created_at`). |
| `audit_logs` | Immutable action trail including `override_flag`, `reason`, `actor_id`, `actor_type`, `entity_type`, `entity_id`. |
| `question_banks`, `questions`, `tests`, `test_questions`, `attempts`, `answers`, `violations`, `results` | Proctored online exam schema supporting MCQ + `CODING`/`TEXT` (`starter_code`, `answer_text`), live status transitions (`DRAFT`/`LIVE`/`PAUSED`/`COMPLETED`), anti-cheat violations, retest request time, requesting head and reason, and score publication isolation. |
