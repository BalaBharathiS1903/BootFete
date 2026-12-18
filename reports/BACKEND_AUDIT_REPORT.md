# BOOTFEET — Backend Audit Report (Java Spring Boot)

**Audit Date:** 2026-12-16  
**Scope:** `D:\BHC College\BOOTFEET\backend\` (15 controllers, 11 services, 6 security classes, 4 config classes, DTOs, `pom.xml`)  
**Mode:** Strict Read-Only

---

## 1. Tooling & Architecture Summary

- **Build System:** Maven (`backend/pom.xml`, wrappers `mvnw` / `mvnw.cmd`).
- **Stack:** Java `17`, Spring Boot `3.3.5`, Spring Web, Spring Data JPA, Spring Security (stateless JWT via `jjwt` `0.12.6`), Spring Validation, Spring Mail, Razorpay Java SDK `1.4.6`, Apache POI `5.3.0`.
- **SpotBugs Status:** `NOT_INSTALLED` / `NOT_CONFIGURED` (`spotbugs-maven-plugin` absent from `pom.xml`).
- **JaCoCo Status:** `NOT_INSTALLED` / `NOT_CONFIGURED` (`jacoco-maven-plugin` absent from `pom.xml`).
- **Architecture:** `controller/` (15) -> `service/` (11) -> `repository/` (20) -> `entity/` (24). Three controllers (`PublicEventController`, `AdminEventController`, `AdminRegistrationController`) bypass the service layer and inject repositories directly.

---

## 2. Backend Findings

### `BE-01` — Unhandled Exception Handler Leaks Internal Error Messages
- **Category:** Exception Handling / Information Disclosure | **Status:** `Confirmed issue`
- **Severity:** **High**
- **Affected File:** [GlobalExceptionHandler.java](file:///D:/BHC%20College/BOOTFEET/backend/src/main/java/com/bhc/bootfeet/config/GlobalExceptionHandler.java#L33-L38)
- **Description:** `handleGeneric(Exception ex)` returns `ex.getMessage()` in HTTP `500` responses and does not log the exception.
- **Evidence:** `GlobalExceptionHandler.java:37`: `Map.of("error", ex.getMessage() != null ? ex.getMessage() : "Internal server error")`.
- **Impact:** Internal SQL/JPA/classpath details can leak to clients, and unexpected 500s leave no server-side stack trace.
- **Recommended Fix:** Log `ex` at `ERROR` level via SLF4J and return a generic `"Internal server error"` message.

### `BE-02` — `DataSeeder` Overwrites Admin Password on Every Startup
- **Category:** Authentication / Configuration | **Status:** `Confirmed issue`
- **Severity:** **High**
- **Affected Files:** [DataSeeder.java](file:///D:/BHC%20College/BOOTFEET/backend/src/main/java/com/bhc/bootfeet/config/DataSeeder.java#L59-L76), [application.yml](file:///D:/BHC%20College/BOOTFEET/backend/src/main/resources/application.yml#L55-L58)
- **Description:** `DataSeeder.run()` unconditionally resets the admin's `passwordHash` and `mustChangePassword` on every application startup.
- **Evidence:** `DataSeeder.java:61-76` (`orElseGet(User::new)` followed by unconditional `setPasswordHash(encodedPassword)`).
- **Impact:** Password changes via `/api/auth/change-password` are lost on restart.
- **Recommended Fix:** Seed the default admin account only when no `ADMIN` user exists.

### `BE-03` — Public `/uploads/**` Exposes `upi-settings.properties` & Image Upload Validates Only `Content-Type`
- **Category:** File Storage / Access Control | **Status:** `Confirmed issue`
- **Severity:** **High**
- **Affected Files:** [FileStorageService.java](file:///D:/BHC%20College/BOOTFEET/backend/src/main/java/com/bhc/bootfeet/service/FileStorageService.java#L17-L19,L111-L120), [SecurityConfig.java](file:///D:/BHC%20College/BOOTFEET/backend/src/main/java/com/bhc/bootfeet/config/SecurityConfig.java#L50), [WebMvcConfig.java](file:///D:/BHC%20College/BOOTFEET/backend/src/main/java/com/bhc/bootfeet/config/WebMvcConfig.java#L13-L17)
- **Description:** `upi-settings.properties` is stored inside `uploads/` (which is `permitAll()`), and `validateImageAndGetExt` checks only `file.getContentType()`.
- **Impact:** Unauthenticated access to UPI settings and student payment screenshots; arbitrary files can be uploaded with a spoofed `Content-Type`.
- **Recommended Fix:** Move `upi-settings.properties` out of `uploads/`, gate screenshots behind `ROLE_ADMIN`, and validate image magic bytes / `ImageIO.read(...)`.

### `BE-04` — `ExamService.saveAnswer` Does Not Verify Question Belongs to Attempt's Test
- **Category:** Business Logic / Exam Integrity | **Status:** `Confirmed issue`
- **Severity:** **High**
- **Affected File:** [ExamService.java](file:///D:/BHC%20College/BOOTFEET/backend/src/main/java/com/bhc/bootfeet/service/ExamService.java#L474-L487)
- **Description:** `saveAnswer` loads `Question` by `req.questionId()` without verifying it belongs to `attempt.getTest()`.
- **Evidence:** `ExamService.java:476-487`.
- **Impact:** Students can submit answers for arbitrary `questionId`s outside their assigned test.
- **Recommended Fix:** Verify `testQuestionRepository.existsByTestIdAndQuestionId(test.getId(), q.getId())` before saving.

### `BE-05` — External Network I/O Inside `@Transactional` & `@Async` Fired Before Commit
- **Category:** Transaction & Concurrency | **Status:** `Confirmed issue`
- **Severity:** **High**
- **Affected Files:** `RazorpayService.java:45-83`, `VerificationService.java:163-245,247-289`, `EmailService.java:69-139`, `RegistrationService.java:114-118`, `AdminRegistrationController.java:206-208,235-237`
- **Description:** Synchronous Razorpay HTTPS and SMTP calls run inside `@Transactional` methods (holding HikariCP connections), while `@Async` email methods are invoked before the outer transaction commits.
- **Impact:** Connection pool exhaustion under load and intermittent missed emails from uncommitted reads.
- **Recommended Fix:** Move external HTTP/SMTP calls outside `@Transactional` and trigger `@Async` emails via `afterCommit` / `@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)`.

### `BE-06` — `JwtAuthFilter` Does Not Check `User.isActive()`
- **Category:** Security / Authentication | **Status:** `Confirmed issue`
- **Severity:** **Medium**
- **Affected File:** [JwtAuthFilter.java](file:///D:/BHC%20College/BOOTFEET/backend/src/main/java/com/bhc/bootfeet/security/JwtAuthFilter.java#L36-L52)
- **Description:** `JwtAuthFilter` authenticates any validly signed JWT without verifying `User.isActive()`.
- **Impact:** Deactivated `ADMIN` or `STUDENT` accounts can continue using issued JWTs until 24h expiry.
- **Recommended Fix:** Check user `active` status (or `tokenVersion` claim) in `JwtAuthFilter`.

### `BE-07` — Plaintext `tempPassword` Returned in Admin Verification Responses
- **Category:** Sensitive Data Exposure | **Status:** `Confirmed issue`
- **Severity:** **High**
- **Affected File:** [VerificationService.java](file:///D:/BHC%20College/BOOTFEET/backend/src/main/java/com/bhc/bootfeet/service/VerificationService.java#L241-L243,L282)
- **Description:** `adminApprove` and `resendCredentials` include `tempPassword` in JSON responses even when email succeeded.
- **Recommended Fix:** Omit `tempPassword` from HTTP responses when `emailSent` is `true`.

### `BE-08` — Race Conditions on Payment Idempotency, `LIVE` Attempts, and Registration Codes
- **Category:** Concurrency | **Status:** `Confirmed issue`
- **Severity:** **High**
- **Affected Files:** `RazorpayService.java:153-167`, `ExamService.java:417-430`, `RegistrationService.java:205-212`
- **Description:** Check-then-insert/update patterns without pessimistic locking (`@Lock(PESSIMISTIC_WRITE)`) allow concurrent webhook+verify duplicate emails, duplicate `LIVE` exam attempts, and code collisions in the 9,000-code space.
- **Recommended Fix:** Use pessimistic locking / `@Version` on `Registration` and `ExamTest` attempt creation, and expand registration code entropy.

### `BE-09` — `PaymentController.webhook` Throws `IllegalArgumentException` (HTTP 500)
- **Category:** Exception Handling / HTTP Semantics | **Status:** `Confirmed issue`
- **Severity:** **Medium**
- **Affected File:** [PaymentController.java](file:///D:/BHC%20College/BOOTFEET/backend/src/main/java/com/bhc/bootfeet/controller/PaymentController.java#L36-L38)
- **Description:** Missing `X-Razorpay-Signature` header throws `IllegalArgumentException`, returning HTTP `500` instead of `400`.
- **Recommended Fix:** Throw `ResponseStatusException(HttpStatus.BAD_REQUEST, ...)`.

### `BE-10` — Missing `@Valid` and Unvalidated `Map` Request Bodies
- **Category:** Input Validation | **Status:** `Confirmed issue`
- **Severity:** **Medium**
- **Affected Files:** `AdminRegistrationController.java:186,216,257`, `AuthController.java:35`, `AdminTeamLeadController.java:165`, `PublicRegistrationController.java:40`, `AdminVerificationController.java:34,49,64`, `TeamLeadVerificationController.java:72,80,88,103`, `AdminQuestionBankController.java:50,58,66`, `VerificationDto.java:33-35`, `QuestionBankDto.java:88`, `ParticipantUpdateRequest.java:8`
- **Description:** Raw `Map<String, String>` bodies and unannotated DTOs bypass Spring Bean Validation.
- **Recommended Fix:** Replace `Map` parameters with typed `@Valid` record DTOs.

### `BE-11` — Windows-Only `cmd.exe` Invocation in `GoogleSheetSyncService`
- **Category:** Portability / Runtime Bug | **Status:** `Confirmed issue`
- **Severity:** **Medium**
- **Affected File:** [GoogleSheetSyncService.java](file:///D:/BHC%20College/BOOTFEET/backend/src/main/java/com/bhc/bootfeet/service/GoogleSheetSyncService.java#L171-L174)
- **Description:** Private sheet fallback invokes `new ProcessBuilder("cmd.exe", "/c", "gsheets", ...)`, which fails inside Linux Docker containers (`backend/Dockerfile`).
- **Recommended Fix:** Remove the `cmd.exe` CLI fallback and use Google Sheets API with a service account / OAuth token.

### `BE-12` — Layered Architecture Bypass & In-Memory `findAll()` Filtering
- **Category:** Architecture & Performance | **Status:** `Confirmed issue`
- **Severity:** **Medium**
- **Affected Files:** `AdminEventController.java:19-84`, `AdminRegistrationController.java:40-310`, `VerificationService.java:62-75`, `ExamService.java:301-340,709-742`
- **Description:** Controllers call repositories directly, `filterRegistrations` uses `findAll()` + Java stream filtering, and `ensureVerificationsSynced()` queries in a loop on every `GET`.
- **Recommended Fix:** Move logic to services, use JPA Specifications + `Pageable`, and create `StudentVerification` records at registration time.

### `BE-13` — Duplicate Filter Registration for `JwtAuthFilter` & `FormSecretFilter`
- **Category:** Configuration | **Status:** `Confirmed issue`
- **Severity:** **Low**
- **Affected Files:** `SecurityConfig.java:60-61`, `JwtAuthFilter.java:18`, `FormSecretFilter.java:16`
- **Description:** `@Component` `OncePerRequestFilter` beans added to `SecurityFilterChain` register twice (servlet chain + security chain).
- **Recommended Fix:** Disable servlet auto-registration via `FilterRegistrationBean` or remove `@Component`.

### `BE-14` — Duplicate `parseCsvLine` Logic
- **Category:** Code Smell / Duplication | **Status:** `Confirmed issue`
- **Severity:** **Low**
- **Affected Files:** `GoogleSheetSyncService.java:206-228`, `QuestionBankService.java:477-499`
- **Recommended Fix:** Extract to a shared CSV utility.

### `BE-15` — Email PII Passed in `GET` Query Parameter
- **Category:** Privacy / Logging | **Status:** `Confirmed issue`
- **Severity:** **Informational**
- **Affected File:** `PublicRegistrationController.java:48-54`
- **Recommended Fix:** Deprecate `GET /api/public/registrations/history?email=...` in favor of the `POST` endpoint.
