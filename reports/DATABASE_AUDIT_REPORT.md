# BOOTFEET — MySQL & JPA/Hibernate Database Audit Report

**Audit Date:** 2026-12-16  
**Scope:** `application.yml`, `docker-compose.yml`, Flyway `V1`–`V9`, 24 `@Entity` classes (+ 3 enums), 23 `JpaRepository` interfaces, and service-layer query/transaction patterns  
**Live DB Check:** `SKIPPED` (`mysql.exe` installed, but no read-only target/credentials provided; zero destructive or write queries run)

---

## 1. Schema, Migration & Configuration Summary

- **Engine & Pool:** MySQL `8.0` (`--max_connections=250`, `InnoDB`, `utf8mb4`), HikariCP `maximum-pool-size: 25` (3 replicas = 75 max connections).
- **Flyway Migrations (`V1`–`V9`):** 24 tables (`admins`, `events`, `students`, `registrations`, `registration_events`, `roles`, `users`, `team_leads`, `notifications`, `audit_logs`, `team_lead_events`, `student_verifications`, `approval_messages`, `question_banks`, `questions`, `options`, `question_upload_history`, `question_approval_history`, `tests`, `test_questions`, `attempts`, `answers`, `results`, `violations`).
- **Hibernate Config (`application.yml:23-24`):** `ddl-auto: validate` (`PASSED`), `open-in-view: false` (`PASSED`).
- **SQL Injection Check:** `PASSED` — Zero string-concatenated native SQL or JPQL queries in any repository.

---

## 2. Database Findings

### `DB-01` — Widespread `FetchType.EAGER` Associations Causing N+1 Queries
- **Category:** JPA/Hibernate Fetching & N+1 Risk | **Status:** `Confirmed issue`
- **Severity:** **High**
- **Affected Files:** `Question.java:52`, `TestQuestion.java:22`, `Answer.java:23`, `Attempt.java:14,18`, `Result.java:18,22`, `StudentVerification.java:23,27`, `ExamTest.java:15`, `QuestionBank.java:14`, `TeamLeadEvent.java:23`, `ApprovalMessage.java:18`, `User.java:23`, `QuestionApprovalHistory.java:18`
- **Description:** 11 entity associations use `FetchType.EAGER` while derived repository queries lack `@EntityGraph` or `JOIN FETCH`.
- **Impact:** Every list query triggers N+1 `SELECT` statements; loading `Answer`/`TestQuestion` eagerly pulls `Question` and all `QuestionOption` rows.
- **Recommended Fix:** Switch associations to `FetchType.LAZY` and add `@EntityGraph` / `JOIN FETCH` on queries that need them.

### `DB-02` — Unbounded `findAll()` Calls & N+1 Sync Loop (Zero Pagination)
- **Category:** Query Performance / Missing Pagination | **Status:** `Confirmed issue`
- **Severity:** **High**
- **Affected Files:** `VerificationService.java:62-75,79,95,98`, `EmailService.java:85,93,101`, `QuestionBankService.java:70`, all 23 repositories (0 `Pageable` usages)
- **Description:** `VerificationService.ensureVerificationsSynced()` executes `registrationEventRepository.findAll()` and queries `findByRegistrationIdAndEventId` in a loop on every `GET`; `EmailService.broadcastEmail()` loads entire tables via `findAll()` and filters in Java.
- **Impact:** Full table scans, O(N) queries, and high JVM heap pressure as registrations grow.
- **Recommended Fix:** Sync verifications at registration time (or via a single `INSERT IGNORE ... SELECT`), and add `Pageable` + JPQL projections.

### `DB-03` — External Network I/O Inside `@Transactional` Boundaries
- **Category:** Transaction & Connection Pool Risk | **Status:** `Confirmed issue`
- **Severity:** **High**
- **Affected Files:** `RazorpayService.java:45-83`, `EmailService.java:69-131,142-160`, `VerificationService.java:163-289`
- **Description:** `RazorpayService.createOrder()` (`@Transactional`) performs HTTPS calls to Razorpay, and `EmailService.broadcastEmail()` (`@Transactional(readOnly = true)`) loops over `mailSender.send(...)`.
- **Impact:** Slow network/SMTP calls hold HikariCP connections (`max 25`), risking pool exhaustion.
- **Recommended Fix:** Execute Razorpay HTTP and SMTP calls outside `@Transactional`.

### `DB-04` — Race Conditions on `LIVE` Exam Attempt Creation & Answer Upsert
- **Category:** Concurrency / Missing Locking & Constraints | **Status:** `Confirmed issue`
- **Severity:** **High**
- **Affected Files:** `V6__tests_attempts_results.sql:35-48`, `ExamService.java:405-430,482-487`
- **Description:** `attempts` has non-unique `idx_attempts_student_test (student_id, test_id)`, and `startOrResumeAttempt` uses check-then-insert (`existsByStudentIdAndTestId` -> `save`) without locking; `saveAnswer` uses `findByAttemptIdAndQuestionId` + `save` against `uk_attempt_question`.
- **Impact:** Concurrent requests can create duplicate `LIVE` attempts or throw `DataIntegrityViolationException` on auto-save.
- **Recommended Fix:** Add pessimistic locking on `LIVE` attempt creation and handle `DataIntegrityViolationException` / `ON DUPLICATE KEY UPDATE` in `saveAnswer`.

### `DB-05` — Missing Indexes on Filtered Columns & `IgnoreCase` Lookups
- **Category:** Missing Indexes | **Status:** `Confirmed issue`
- **Severity:** **Medium**
- **Affected Files:** `V1__baseline.sql:37,50`, `V4__student_verifications.sql:17`, `V5__question_banks.sql:13`, `V6__tests_attempts_results.sql:18`, `V9__exam_control.sql:1`, `UserRepository.java:9-12`, `StudentRepository.java:8`, `RegistrationRepository.java:14`
- **Description:** `registrations.payment_status`, `students.email`, `student_verifications.admin_status`, `student_verifications.team_lead_status`, `tests.status`, and `question_banks.status` lack standalone indexes; `IgnoreCase` queries emit `LOWER(...)` bypassing B-tree indexes.
- **Recommended Fix:** Add Flyway `V10` indexes and normalize email/username to lowercase on write.

### `DB-06` — Missing Foreign Keys on Control Columns, Denormalized `admins`, & JPQL Enum Literal
- **Category:** Schema Integrity | **Status:** `Confirmed issue`
- **Severity:** **Medium**
- **Affected Files:** `V9__exam_control.sql:8`, `V3__team_lead_events.sql:5`, `V1__baseline.sql:1-11`, `RegistrationRepository.java:17`
- **Description:** `tests.ended_by_user_id` and `team_lead_events.assigned_by` lack FKs to `users(id)`; `admins` duplicates `users` auth columns; `RegistrationRepository.sumPaidRevenue()` compares `r.paymentStatus = 'PAID'` as a string literal.
- **Recommended Fix:** Add FKs, use `PaymentStatus.PAID` in JPQL, and deprecate duplicate `admins` columns.

### `DB-07` — Production JDBC URL Uses `useSSL=false` as `root`
- **Category:** Datasource Security | **Status:** `Confirmed issue`
- **Severity:** **Medium**
- **Affected Files:** `docker-compose.yml:22-24`, `application.yml:15-17`
- **Recommended Fix:** Use a least-privilege MySQL user, remove `createDatabaseIfNotExist=true`, and enable TLS.

### `DB-08` — Missing `equals`/`hashCode` & Local-Timezone `@PrePersist` Timestamps
- **Category:** JPA Best Practices | **Status:** `Confirmed (Potential issue if Set/multi-TZ used)`
- **Severity:** **Low**
- **Affected Files:** All 24 `@Entity` classes
- **Recommended Fix:** Implement Hibernate-safe `equals`/`hashCode` if `Set`s are used; consider `Instant` (UTC) for future timestamps.
