# MySQL and Flyway audit

The read-only metadata capture covers 30 tables in the isolated MySQL 8.0.46 schema, including Flyway history. It includes 313 columns, 106 indexes and 53 foreign keys. It contains no row data. Spring started with Hibernate schema validation. The existing three-node Compose stack was still at V23. The isolated JAR migrated an empty database from V1 through V24. These are separate databases.

## Integrity and transaction boundaries

Both snapshots returned zero groups for duplicate student register numbers, duplicate student/event pairs, duplicate active registrations and zero mismatched registration status/event links. These narrow aggregate checks do not certify every historical record. No existing rows were removed. The portal tests changed synthetic accounts and entries only.

- Identity resolution matches register number and email together. A mandatory caller transaction creates a student, locks participants in ID order and checks team sizes, overlapping rounds, the two-event rule and capacity. Student/event uniqueness backs the application check. A team event has one registration and multiple participation links. Only the leader participates in a solo event within a mixed request.
- Approval and cancellation synchronize link statuses. Scheduled rounds and event assignment constrain access. Saves, final submits and violations lock the owned attempt, then update answers, counters or the persisted result. A retry reads a completed result. Simultaneous submissions under load remain unmeasured.
- Import previews share a transaction and roll back. Real imports have per-row transactions. File structure and mapped column lengths are checked before writing. Semantic errors can still create conflict records beside valid entries. V24 claims a delivery ID once under read committed isolation in the registration transaction. A failed registration releases the claim. Historical V12 receipts remain. Different historical hashes for one key produce a nonmatching marker for manual review.
- The application owns some relationships and invariants beyond foreign keys. Do not remove apparent prefix indexes without representative EXPLAIN plans. Check the two event/status queue indexes for redundancy and profile case-insensitive identity queries, leading wildcard directory searches and large attendance or results lists. No speculative indexes were added.
- Legacy scripts include structural replacements. The existing Java migration guard blocked a seeded V9 upgrade before V10 on H2 and a separate empty local MySQL test schema. Back up and rehearse upgrades against an authorized copy, check baseline-on-migrate on nonempty unversioned databases and run Flyway validation. Keep old script checksums immutable. Run V24 with intake paused until all writers use the new key table. A mixed V23/V24 writer fleet could miss claims.

## Installed migration history

| Version | Description | Success | Checksum |
|---|---|---|---|
| 1 | baseline | 1 | 1509560706 |
| 2 | users roles audit | 1 | 1091385602 |
| 3 | team lead events | 1 | 1955154233 |
| 4 | student verifications | 1 | -1897854093 |
| 5 | question banks | 1 | -914896055 |
| 6 | tests attempts results | 1 | 429039155 |
| 7 | violations | 1 | -31304911 |
| 8 | otp login | 1 | 877522673 |
| 9 | exam control | 1 | 1127091208 |
| 10 | bootfete v2 schema | 1 | 908331527 |
| 11 | attendance and committees | 1 | -444802725 |
| 12 | form delivery receipts | 1 | -1930694988 |
| 13 | pending manual grading | 1 | 1484566164 |
| 14 | competition and registration forms | 1 | -448018224 |
| 15 | committees and directory | 1 | -1934087805 |
| 16 | test review | 1 | 152635258 |
| 17 | event information | 1 | -47058718 |
| 18 | email access | 1 | 974282119 |
| 19 | portal records | 1 | -1667365611 |
| 20 | archive teams | 1 | 53420236 |
| 21 | event head workflow | 1 | -859901328 |
| 22 | event nicknames | 1 | 1120647283 |
| 23 | otp limits | 1 | -162399385 |
| 24 | form delivery keys | 1 | 1326402476 |

## Physical schema and entity map

Each column shows the SQL type, nullability, reported default and extra attributes. A dash means MySQL reported no non-null default. Primary and unique indexes include column order. Foreign key entries include the database delete action.

### `answers` · Answer

| Column | Type | Nullable | Default | Extra |
|---|---|---|---|---|
| id | bigint | NO | — | auto_increment |
| attempt_id | bigint | NO | — | — |
| question_id | bigint | NO | — | — |
| selected_option | varchar(5) | YES | — | — |
| updated_at | datetime(6) | NO | — | — |
| answer_text | text | YES | — | — |
| manual_correct | tinyint(1) | YES | — | — |

- Index `fk_answers_question (question_id)`
- Primary `PRIMARY (id)`
- Unique `uk_attempt_question (attempt_id,question_id)`
- FK `attempt_id` → `attempts.id` on delete CASCADE
- FK `question_id` → `questions.id` on delete NO ACTION

### `attempt_decisions` · AttemptDecision

| Column | Type | Nullable | Default | Extra |
|---|---|---|---|---|
| id | bigint | NO | — | auto_increment |
| attempt_id | bigint | NO | — | — |
| destination_id | bigint | YES | — | — |
| actor_id | bigint | NO | — | — |
| decision | varchar(24) | NO | — | — |
| explanation | varchar(1500) | NO | — | — |
| decided_at | datetime(6) | NO | — | — |
| reservation_key | varchar(64) | YES | — | — |
| replacement_id | bigint | YES | — | — |

- Index `actor_id (actor_id)`
- Index `idx_decision_attempt (attempt_id,decided_at)`
- Index `idx_decision_capacity (destination_id,reservation_key)`
- Primary `PRIMARY (id)`
- Unique `replacement_id (replacement_id)`
- Unique `reservation_key (reservation_key)`
- FK `attempt_id` → `attempts.id` on delete NO ACTION
- FK `destination_id` → `tests.id` on delete NO ACTION
- FK `actor_id` → `users.id` on delete NO ACTION
- FK `replacement_id` → `attempts.id` on delete NO ACTION

### `attempts` · Attempt

| Column | Type | Nullable | Default | Extra |
|---|---|---|---|---|
| id | bigint | NO | — | auto_increment |
| test_id | bigint | NO | — | — |
| student_id | bigint | NO | — | — |
| status | varchar(30) | NO | IN_PROGRESS | — |
| started_at | datetime(6) | NO | — | — |
| expires_at | datetime(6) | NO | — | — |
| submitted_at | datetime(6) | YES | — | — |
| violation_count | int | NO | 0 | — |
| version | bigint | NO | 0 | — |
| last_violation_at | datetime(6) | YES | — | — |
| review_status | varchar(24) | YES | — | — |
| retest_requested_at | datetime(6) | YES | — | — |
| retest_requested_by | bigint | YES | — | — |
| retest_reason | varchar(1000) | YES | — | — |

- Index `fk_retest_head (retest_requested_by)`
- Index `idx_attempts_student_test (student_id,test_id)`
- Index `idx_event_retests (test_id,status,id)`
- Index `idx_retest_queue (status,id)`
- Primary `PRIMARY (id)`
- FK `student_id` → `students.id` on delete CASCADE
- FK `test_id` → `tests.id` on delete CASCADE
- FK `retest_requested_by` → `users.id` on delete NO ACTION

### `audit_logs` · AuditLog

| Column | Type | Nullable | Default | Extra |
|---|---|---|---|---|
| id | bigint | NO | — | auto_increment |
| actor_user_id | bigint | YES | — | — |
| actor_role | varchar(30) | YES | — | — |
| action | varchar(80) | NO | — | — |
| entity_type | varchar(80) | YES | — | — |
| entity_id | varchar(80) | YES | — | — |
| details | text | YES | — | — |
| created_at | datetime(6) | NO | — | — |
| override_flag | tinyint(1) | NO | 0 | — |
| reason | text | YES | — | — |

- Index `idx_audit_logs_actor (actor_user_id,created_at)`
- Index `idx_audit_logs_entity (entity_type,entity_id)`
- Index `idx_role_history (action,created_at)`
- Primary `PRIMARY (id)`

### `events` · Event

| Column | Type | Nullable | Default | Extra |
|---|---|---|---|---|
| id | bigint | NO | — | auto_increment |
| title | varchar(150) | NO | — | — |
| description | text | YES | — | — |
| category_color | varchar(20) | NO | purple | — |
| map_link | varchar(500) | YES | — | — |
| is_open | tinyint(1) | NO | 1 | — |
| created_at | datetime(6) | NO | — | — |
| event_type | varchar(20) | NO | INDIVIDUAL | — |
| min_team_size | int | NO | 1 | — |
| max_team_size | int | NO | 1 | — |
| event_lead_user_id | bigint | YES | — | — |
| completed_at | datetime(6) | YES | — | — |
| registration_form | text | YES | — | — |
| info_head | text | YES | — | — |
| info_eligibility | text | YES | — | — |
| info_rules | text | YES | — | — |
| info_evaluation | text | YES | — | — |
| info_submission | text | YES | — | — |
| info_contact | text | YES | — | — |
| info_instructions | text | YES | — | — |
| info_category | text | YES | — | — |
| info_documenturl | text | YES | — | — |
| info_originalurl | text | YES | — | — |
| info_review | text | YES | — | — |
| published | tinyint(1) | NO | 1 | — |
| edited_at | datetime(6) | YES | — | — |
| edited_by | bigint | YES | — | — |
| staff_coordinator_name | varchar(200) | NO | To be confirmed | — |
| price | int | NO | 150 | — |
| nickname | varchar(40) | YES | — | — |

- Index `fk_event_editor (edited_by)`
- Primary `PRIMARY (id)`
- Unique `uk_events_event_lead (event_lead_user_id)`
- FK `event_lead_user_id` → `users.id` on delete SET NULL
- FK `edited_by` → `users.id` on delete NO ACTION

### `flyway_schema_history` · JDBC or infrastructure

| Column | Type | Nullable | Default | Extra |
|---|---|---|---|---|
| installed_rank | int | NO | — | — |
| version | varchar(50) | YES | — | — |
| description | varchar(200) | NO | — | — |
| type | varchar(20) | NO | — | — |
| script | varchar(1000) | NO | — | — |
| checksum | int | YES | — | — |
| installed_by | varchar(100) | NO | — | — |
| installed_on | timestamp | NO | CURRENT_TIMESTAMP | DEFAULT_GENERATED |
| execution_time | int | NO | — | — |
| success | tinyint(1) | NO | — | — |

- Index `flyway_schema_history_s_idx (success)`
- Primary `PRIMARY (installed_rank)`

### `form_delivery_keys` · JDBC or infrastructure

| Column | Type | Nullable | Default | Extra |
|---|---|---|---|---|
| delivery_id | varchar(128) | NO | — | — |
| payload_hash | char(64) | NO | — | — |

- Primary `PRIMARY (delivery_id)`

### `form_delivery_receipts` · JDBC or infrastructure

| Column | Type | Nullable | Default | Extra |
|---|---|---|---|---|
| delivery_id | varchar(128) | NO | — | — |
| event_id | bigint | NO | — | — |
| payload_hash | char(64) | NO | — | — |
| received_at | timestamp | NO | CURRENT_TIMESTAMP | DEFAULT_GENERATED |

- Primary `PRIMARY (delivery_id,event_id)`

### `messages` · Message

| Column | Type | Nullable | Default | Extra |
|---|---|---|---|---|
| id | bigint | NO | — | auto_increment |
| event_id | bigint | NO | — | — |
| registration_id | bigint | YES | — | — |
| sender_user_id | bigint | NO | — | — |
| sender_role | varchar(30) | NO | — | — |
| recipient_user_id | bigint | YES | — | — |
| recipient_scope | varchar(30) | NO | — | — |
| subject | varchar(200) | YES | — | — |
| body | text | NO | — | — |
| sent_via_email | tinyint(1) | NO | 0 | — |
| created_at | datetime(6) | NO | — | — |
| email_requested | tinyint(1) | NO | 0 | — |
| archived | tinyint(1) | NO | 0 | — |

- Index `fk_msg_sender (sender_user_id)`
- Index `idx_msg_event (event_id,created_at)`
- Index `idx_msg_recipient (recipient_user_id,created_at)`
- Index `idx_msg_reg (registration_id,created_at)`
- Primary `PRIMARY (id)`
- FK `event_id` → `events.id` on delete CASCADE
- FK `recipient_user_id` → `users.id` on delete SET NULL
- FK `registration_id` → `registrations.id` on delete CASCADE
- FK `sender_user_id` → `users.id` on delete CASCADE

### `notifications` · Notification

| Column | Type | Nullable | Default | Extra |
|---|---|---|---|---|
| id | bigint | NO | — | auto_increment |
| user_id | bigint | NO | — | — |
| title | varchar(180) | NO | — | — |
| message | text | NO | — | — |
| is_read | tinyint(1) | NO | 0 | — |
| created_at | datetime(6) | NO | — | — |

- Index `idx_notifications_user_read (user_id,is_read)`
- Primary `PRIMARY (id)`
- FK `user_id` → `users.id` on delete CASCADE

### `options` · QuestionOption

| Column | Type | Nullable | Default | Extra |
|---|---|---|---|---|
| id | bigint | NO | — | auto_increment |
| question_id | bigint | NO | — | — |
| option_key | varchar(5) | NO | — | — |
| option_text | text | NO | — | — |

- Index `idx_opt_question (question_id)`
- Primary `PRIMARY (id)`
- FK `question_id` → `questions.id` on delete CASCADE

### `otp_ip_limits` · JDBC or infrastructure

| Column | Type | Nullable | Default | Extra |
|---|---|---|---|---|
| address | varchar(64) | NO | — | — |
| window_start | datetime(6) | NO | — | — |
| sends | int | NO | — | — |

- Index `idx_otp_window (window_start)`
- Primary `PRIMARY (address)`

### `question_approval_history` · QuestionApprovalHistory

| Column | Type | Nullable | Default | Extra |
|---|---|---|---|---|
| id | bigint | NO | — | auto_increment |
| question_bank_id | bigint | NO | — | — |
| actor_user_id | bigint | NO | — | — |
| actor_role | varchar(30) | NO | — | — |
| from_status | varchar(30) | YES | — | — |
| to_status | varchar(30) | NO | — | — |
| remarks | text | YES | — | — |
| created_at | datetime(6) | NO | — | — |

- Index `fk_qah_actor (actor_user_id)`
- Index `idx_qah_bank (question_bank_id,created_at)`
- Primary `PRIMARY (id)`
- FK `actor_user_id` → `users.id` on delete NO ACTION
- FK `question_bank_id` → `question_banks.id` on delete CASCADE

### `question_banks` · QuestionBank

| Column | Type | Nullable | Default | Extra |
|---|---|---|---|---|
| id | bigint | NO | — | auto_increment |
| event_id | bigint | NO | — | — |
| created_by_user_id | bigint | NO | — | — |
| title | varchar(180) | NO | — | — |
| description | text | YES | — | — |
| status | varchar(30) | NO | DRAFT | — |
| admin_notes | text | YES | — | — |
| locked | tinyint(1) | NO | 0 | — |
| created_at | datetime(6) | NO | — | — |
| updated_at | datetime(6) | YES | — | — |

- Index `fk_qb_creator (created_by_user_id)`
- Index `idx_qb_event_status (event_id,status)`
- Index `idx_qb_status (status)`
- Primary `PRIMARY (id)`
- FK `created_by_user_id` → `users.id` on delete NO ACTION
- FK `event_id` → `events.id` on delete CASCADE

### `question_upload_history` · QuestionUploadHistory

| Column | Type | Nullable | Default | Extra |
|---|---|---|---|---|
| id | bigint | NO | — | auto_increment |
| question_bank_id | bigint | NO | — | — |
| uploaded_by_user_id | bigint | NO | — | — |
| file_name | varchar(200) | NO | — | — |
| file_type | varchar(20) | NO | — | — |
| total_rows | int | NO | 0 | — |
| imported_rows | int | NO | 0 | — |
| error_rows | int | NO | 0 | — |
| created_at | datetime(6) | NO | — | — |

- Index `fk_quh_bank (question_bank_id)`
- Index `fk_quh_user (uploaded_by_user_id)`
- Primary `PRIMARY (id)`
- FK `question_bank_id` → `question_banks.id` on delete CASCADE
- FK `uploaded_by_user_id` → `users.id` on delete NO ACTION

### `questions` · Question

| Column | Type | Nullable | Default | Extra |
|---|---|---|---|---|
| id | bigint | NO | — | auto_increment |
| question_bank_id | bigint | NO | — | — |
| question_text | text | NO | — | — |
| question_hash | varchar(64) | NO | — | — |
| question_type | varchar(20) | NO | MCQ | — |
| difficulty | varchar(20) | NO | MEDIUM | — |
| marks | int | NO | 1 | — |
| negative_marks | int | NO | 0 | — |
| correct_option | varchar(5) | YES | — | — |
| explanation | text | YES | — | — |
| created_at | datetime(6) | NO | — | — |
| starter_code | text | YES | — | — |
| expected_output | text | YES | — | — |

- Primary `PRIMARY (id)`
- Unique `uk_qb_hash (question_bank_id,question_hash)`
- FK `question_bank_id` → `question_banks.id` on delete CASCADE

### `registration_conflicts` · RegistrationConflict

| Column | Type | Nullable | Default | Extra |
|---|---|---|---|---|
| id | bigint | NO | — | auto_increment |
| event_id | bigint | YES | — | — |
| event_title_raw | varchar(200) | YES | — | — |
| source | varchar(30) | NO | GOOGLE_FORM | — |
| student_name | varchar(120) | YES | — | — |
| register_no | varchar(40) | YES | — | — |
| email | varchar(150) | YES | — | — |
| phone | varchar(25) | YES | — | — |
| department | varchar(100) | YES | — | — |
| college | varchar(180) | YES | — | — |
| year | varchar(20) | YES | — | — |
| team_name | varchar(150) | YES | — | — |
| members_json | text | YES | — | — |
| conflict_reason | text | NO | — | — |
| raw_payload | text | YES | — | — |
| status | varchar(20) | NO | OPEN | — |
| resolved_by_user_id | bigint | YES | — | — |
| resolved_at | datetime(6) | YES | — | — |
| created_at | datetime(6) | NO | — | — |

- Index `fk_rc_resolved_by (resolved_by_user_id)`
- Index `idx_rc_event_status (event_id,status)`
- Primary `PRIMARY (id)`
- FK `event_id` → `events.id` on delete SET NULL
- FK `resolved_by_user_id` → `users.id` on delete SET NULL

### `registrations` · Registration

| Column | Type | Nullable | Default | Extra |
|---|---|---|---|---|
| id | bigint | NO | — | auto_increment |
| registration_code | varchar(40) | NO | — | — |
| event_id | bigint | NO | — | — |
| student_id | bigint | NO | — | — |
| team_id | bigint | YES | — | — |
| status | varchar(30) | NO | PENDING | — |
| source | varchar(30) | NO | WEBSITE | — |
| notes | text | YES | — | — |
| rejection_reason | varchar(500) | YES | — | — |
| notify_student | tinyint(1) | NO | 1 | — |
| override_by_user_id | bigint | YES | — | — |
| override_reason | text | YES | — | — |
| email_sent | tinyint(1) | NO | 0 | — |
| confirmed_at | datetime(6) | YES | — | — |
| cancelled_at | datetime(6) | YES | — | — |
| created_at | datetime(6) | NO | — | — |
| updated_at | datetime(6) | NO | — | — |
| version | bigint | NO | 0 | — |
| form_answers | text | YES | — | — |
| prelims_score | int | YES | — | — |
| finals_score | int | YES | — | — |
| winner_place | int | YES | — | — |

- Index `fk_reg_override_by (override_by_user_id)`
- Index `idx_entry_queue (event_id,status,created_at)`
- Index `idx_reg_event_status (event_id,status)`
- Index `idx_reg_status (status)`
- Index `idx_reg_student_status (student_id,status)`
- Index `idx_reg_team (team_id)`
- Primary `PRIMARY (id)`
- Unique `uk_event_winner_place (event_id,winner_place)`
- Unique `uk_registrations_code (registration_code)`
- FK `event_id` → `events.id` on delete CASCADE
- FK `override_by_user_id` → `users.id` on delete SET NULL
- FK `student_id` → `students.id` on delete CASCADE
- FK `team_id` → `teams.id` on delete SET NULL

### `results` · Result

| Column | Type | Nullable | Default | Extra |
|---|---|---|---|---|
| id | bigint | NO | — | auto_increment |
| attempt_id | bigint | NO | — | — |
| test_id | bigint | NO | — | — |
| student_id | bigint | NO | — | — |
| score | int | NO | 0 | — |
| total_marks | int | NO | 0 | — |
| correct_count | int | NO | 0 | — |
| wrong_count | int | NO | 0 | — |
| unanswered_count | int | NO | 0 | — |
| passed | tinyint(1) | YES | — | — |
| created_at | datetime(6) | NO | — | — |

- Index `fk_results_test (test_id)`
- Index `idx_results_student_test (student_id,test_id)`
- Primary `PRIMARY (id)`
- Unique `uk_results_attempt (attempt_id)`
- FK `attempt_id` → `attempts.id` on delete CASCADE
- FK `student_id` → `students.id` on delete CASCADE
- FK `test_id` → `tests.id` on delete CASCADE

### `roles` · Role

| Column | Type | Nullable | Default | Extra |
|---|---|---|---|---|
| id | bigint | NO | — | auto_increment |
| name | varchar(30) | NO | — | — |

- Primary `PRIMARY (id)`
- Unique `uk_roles_name (name)`

### `rounds` · Round

| Column | Type | Nullable | Default | Extra |
|---|---|---|---|---|
| id | bigint | NO | — | auto_increment |
| event_id | bigint | NO | — | — |
| round_type | varchar(20) | NO | — | — |
| round_date | date | NO | — | — |
| start_time | time | NO | — | — |
| end_time | time | NO | — | — |
| venue_id | bigint | NO | — | — |
| created_at | datetime(6) | NO | — | — |

- Index `idx_rounds_venue_date (venue_id,round_date,start_time,end_time)`
- Primary `PRIMARY (id)`
- Unique `uk_rounds_event_type (event_id,round_type)`
- FK `event_id` → `events.id` on delete CASCADE
- FK `venue_id` → `venues.id` on delete NO ACTION

### `student_event` · StudentEvent

| Column | Type | Nullable | Default | Extra |
|---|---|---|---|---|
| id | bigint | NO | — | auto_increment |
| student_id | bigint | NO | — | — |
| event_id | bigint | NO | — | — |
| registration_id | bigint | NO | — | — |
| team_id | bigint | YES | — | — |
| status | varchar(30) | NO | PENDING | — |
| qualified | tinyint(1) | NO | 0 | — |
| qualified_at | datetime(6) | YES | — | — |
| qualified_by_user_id | bigint | YES | — | — |
| created_at | datetime(6) | NO | — | — |
| updated_at | datetime(6) | NO | — | — |
| checked_in | tinyint(1) | NO | 0 | — |
| checked_in_at | datetime(6) | YES | — | — |
| checked_in_by_user_id | bigint | YES | — | — |

- Index `fk_se_checked_in_by (checked_in_by_user_id)`
- Index `fk_se_qualified_by (qualified_by_user_id)`
- Index `fk_se_registration (registration_id)`
- Index `idx_se_checked_in (event_id,checked_in)`
- Index `idx_se_event_status (event_id,status)`
- Index `idx_se_student_status (student_id,status)`
- Index `idx_se_team (team_id)`
- Primary `PRIMARY (id)`
- Unique `uk_student_event (student_id,event_id)`
- FK `checked_in_by_user_id` → `users.id` on delete SET NULL
- FK `event_id` → `events.id` on delete CASCADE
- FK `qualified_by_user_id` → `users.id` on delete SET NULL
- FK `registration_id` → `registrations.id` on delete CASCADE
- FK `student_id` → `students.id` on delete CASCADE
- FK `team_id` → `teams.id` on delete SET NULL

### `students` · Student

| Column | Type | Nullable | Default | Extra |
|---|---|---|---|---|
| id | bigint | NO | — | auto_increment |
| register_no | varchar(40) | NO | — | — |
| name | varchar(120) | NO | — | — |
| department | varchar(100) | NO | — | — |
| college | varchar(180) | YES | — | — |
| year | varchar(20) | NO | — | — |
| email | varchar(150) | NO | — | — |
| phone | varchar(25) | NO | — | — |
| created_at | datetime(6) | NO | — | — |
| user_id | bigint | YES | — | — |
| archived | tinyint(1) | NO | 0 | — |

- Primary `PRIMARY (id)`
- Unique `uk_students_email (email)`
- Unique `uk_students_register_no (register_no)`
- Unique `uk_students_user (user_id)`
- FK `user_id` → `users.id` on delete NO ACTION

### `team_members` · TeamMember

| Column | Type | Nullable | Default | Extra |
|---|---|---|---|---|
| id | bigint | NO | — | auto_increment |
| team_id | bigint | NO | — | — |
| student_id | bigint | NO | — | — |
| is_leader | tinyint(1) | NO | 0 | — |
| joined_at | datetime(6) | NO | — | — |

- Index `fk_tm_student (student_id)`
- Primary `PRIMARY (id)`
- Unique `uk_team_member (team_id,student_id)`
- FK `student_id` → `students.id` on delete NO ACTION
- FK `team_id` → `teams.id` on delete CASCADE

### `teams` · Team

| Column | Type | Nullable | Default | Extra |
|---|---|---|---|---|
| id | bigint | NO | — | auto_increment |
| team_code | varchar(40) | NO | — | — |
| access_token | varchar(64) | NO | — | — |
| team_name | varchar(150) | NO | — | — |
| leader_student_id | bigint | NO | — | — |
| created_at | datetime(6) | NO | — | — |
| archived | tinyint(1) | NO | 0 | — |

- Index `fk_teams_leader (leader_student_id)`
- Primary `PRIMARY (id)`
- Unique `uk_teams_code (team_code)`
- Unique `uk_teams_token (access_token)`
- FK `leader_student_id` → `students.id` on delete NO ACTION

### `test_questions` · TestQuestion

| Column | Type | Nullable | Default | Extra |
|---|---|---|---|---|
| id | bigint | NO | — | auto_increment |
| test_id | bigint | NO | — | — |
| question_id | bigint | NO | — | — |
| question_order | int | NO | 1 | — |

- Index `fk_tq_question (question_id)`
- Primary `PRIMARY (id)`
- Unique `uk_test_question (test_id,question_id)`
- FK `question_id` → `questions.id` on delete NO ACTION
- FK `test_id` → `tests.id` on delete CASCADE

### `tests` · ExamTest

| Column | Type | Nullable | Default | Extra |
|---|---|---|---|---|
| id | bigint | NO | — | auto_increment |
| event_id | bigint | NO | — | — |
| question_bank_id | bigint | NO | — | — |
| title | varchar(180) | NO | — | — |
| description | text | YES | — | — |
| test_mode | varchar(20) | NO | LIVE | — |
| duration_minutes | int | NO | 30 | — |
| total_marks | int | NO | 0 | — |
| passing_marks | int | NO | 0 | — |
| max_violations | int | NO | 3 | — |
| active | tinyint(1) | NO | 0 | — |
| start_time | datetime(6) | YES | — | — |
| end_time | datetime(6) | YES | — | — |
| created_by_user_id | bigint | NO | — | — |
| created_at | datetime(6) | NO | — | — |
| status | varchar(30) | NO | READY | — |
| exam_date | date | YES | — | — |
| scheduled_start_at | datetime(6) | YES | — | — |
| actual_start_at | datetime(6) | YES | — | — |
| paused_at | datetime(6) | YES | — | — |
| total_paused_seconds | bigint | NO | 0 | — |
| ended_at | datetime(6) | YES | — | — |
| ended_by_user_id | bigint | YES | — | — |
| results_published | tinyint(1) | NO | 0 | — |
| proctoring_enabled | tinyint(1) | NO | 1 | — |
| capacity | int | YES | — | — |

- Index `fk_tests_creator (created_by_user_id)`
- Index `fk_tests_ended_by (ended_by_user_id)`
- Index `fk_tests_qb (question_bank_id)`
- Index `idx_tests_event_active (event_id,active)`
- Index `idx_tests_status (status)`
- Primary `PRIMARY (id)`
- FK `created_by_user_id` → `users.id` on delete NO ACTION
- FK `ended_by_user_id` → `users.id` on delete SET NULL
- FK `event_id` → `events.id` on delete CASCADE
- FK `question_bank_id` → `question_banks.id` on delete NO ACTION

### `users` · User

| Column | Type | Nullable | Default | Extra |
|---|---|---|---|---|
| id | bigint | NO | — | auto_increment |
| username | varchar(80) | NO | — | — |
| email | varchar(150) | NO | — | — |
| password_hash | varchar(255) | YES | — | — |
| role_id | bigint | YES | — | — |
| active | tinyint(1) | NO | 1 | — |
| must_change_password | tinyint(1) | NO | 0 | — |
| created_at | datetime(6) | NO | — | — |
| updated_at | datetime(6) | YES | — | — |
| otp_consumed | tinyint(1) | NO | 0 | — |
| full_name | varchar(120) | YES | — | — |
| phone | varchar(25) | YES | — | — |
| department | varchar(100) | YES | — | — |
| staff_code | varchar(40) | YES | — | — |
| token_version | int | NO | 0 | — |
| otp_hash | varchar(100) | YES | — | — |
| otp_expires | datetime(6) | YES | — | — |
| otp_requested | datetime(6) | YES | — | — |
| otp_errors | int | NO | 0 | — |
| login_mail_at | datetime(6) | YES | — | — |
| login_mail_state | varchar(20) | YES | — | — |
| otp_locked_until | datetime(6) | YES | — | — |

- Index `fk_users_role (role_id)`
- Primary `PRIMARY (id)`
- Unique `uk_users_email (email)`
- Unique `uk_users_username (username)`
- FK `role_id` → `roles.id` on delete NO ACTION

### `venues` · Venue

| Column | Type | Nullable | Default | Extra |
|---|---|---|---|---|
| id | bigint | NO | — | auto_increment |
| name | varchar(150) | NO | — | — |
| building | varchar(120) | YES | — | — |
| capacity | int | NO | 60 | — |
| created_at | datetime(6) | NO | — | — |

- Primary `PRIMARY (id)`
- Unique `uk_venues_name (name)`

### `violations` · Violation

| Column | Type | Nullable | Default | Extra |
|---|---|---|---|---|
| id | bigint | NO | — | auto_increment |
| attempt_id | bigint | NO | — | — |
| violation_type | varchar(40) | NO | — | — |
| details | varchar(255) | YES | — | — |
| created_at | datetime(6) | NO | — | — |

- Index `idx_viol_attempt_time (attempt_id,created_at)`
- Primary `PRIMARY (id)`
- FK `attempt_id` → `attempts.id` on delete CASCADE
