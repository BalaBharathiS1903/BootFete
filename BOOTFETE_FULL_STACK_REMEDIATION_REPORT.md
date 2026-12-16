# BOOTFETE 2027 – Full-Stack Security Audit & Remediation Report

**Repository:** `https://github.com/BalaBharathiS1903/BootFete`  
**Audit & Remediation Branch:** `security/bootfete-audit-remediation` (from base commit `7f2199c`)  
**Scope:** Backend (`Java 17` / `Spring Boot 3.3.5` / `Flyway` / `JPA`), Frontend (`React 18` / `Vite`), Infrastructure (`Docker`, `Docker Compose`, `Nginx`), Dependency Analysis, Automated Testing, and End-to-End Backend Workflow Validation.

---

## A. Executive Summary

### Overall Application Status
The BOOTFETE 2027 platform has undergone comprehensive source-code remediation across authentication, authorization, secret management, payment screenshot storage and verification, examination lifecycle/concurrency controls, database persistence/query efficiency, React frontend session handling, and Docker/Nginx hardening.

All **11** backend Spring Boot automated integration and security tests (`FullSystemWorkflowTest`, `Phase2AuthSecurityTest`, `SecurityAndWorkflowRemediationTest`) pass against H2 with Flyway migrations `V1`–`V10`, and the React production bundle compiles cleanly via `vite build`. Live container runtime checks (`docker compose build`, live `mysql:8.0` container migration, and `nginx -t`) remain **NOT VERIFIED** because the Docker Desktop daemon was not running on the audit host.

### Critical Issues Identified & Remediated
1. **Hardcoded Production Secrets & Exposed Developer Identifiers (`SEC-001`):** Fallback admin credentials, personal email/UPI identifiers, Google Sheet IDs, and weak fallback JWT secrets were embedded in `application.yml`, `docker-compose.yml`, `AdminDashboardPage.jsx`, `eventConfig.js`, and `README.md`.
2. **Destructive Admin Credential Reset on Startup (`SEC-002`):** `DataSeeder` overwrote existing admin passwords and emails and reset `mustChangePassword` on every application restart.
3. **Public Unauthenticated Access to Payment Screenshots (`SEC-003`):** Uploaded screenshots under `/uploads/**` were permitted without authentication in `SecurityConfig` and served statically via `WebMvcConfig` and `nginx/nginx.conf`, while unauthenticated payment lookup exposed screenshot paths.
4. **Weak JWT Validation & Missing Token Revocation (`SEC-004`):** JWT tokens lacked `iss`/`aud`/`jti`/`tokenVersion` validation, accepted stale tokens after logout/password-change/deactivation, and `JwtAuthFilter` relied solely on token payload claims rather than live account status.
5. **Command Execution & Injection Risks (`SEC-008`):** `GoogleSheetSyncService` invoked `cmd.exe` via `ProcessBuilder` rather than direct HTTP calls; webhook/map URL validation gaps existed on payment and event endpoints.

### High-Severity Issues Identified & Remediated
- **Incomplete Backend RBAC & Ownership Enforcement (`SEC-005`):** Several controller endpoints relied on broad route configuration without `@PreAuthorize` defense-in-depth, and `AdminTeamLeadController` defaulted team lead passwords to a hardcoded constant while `VerificationService` returned `tempPassword` in JSON API responses.
- **Duplicate Exam Submissions & Proctoring / Answer Race Conditions (`SEC-006`):** Concurrent exam starts, answer writes, violation recordings, and auto-submit/manual-submit calls could create duplicate attempts, conflicting results, or lost updates without pessimistic locks, `@Version` optimistic locking, and active attempt database constraints.
- **Insecure Payment Webhook / Duplicate Submission Handling (`SEC-009`):** Missing Razorpay webhook signature returned bad request without rejecting early, unauthenticated failed webhooks flipped pending state, and manual UPI payment lacked cross-registration UTR uniqueness checks or pessimistic locking.
- **Unrestricted File Upload Content Validation (`SEC-010`):** Screenshot, QR, and Excel uploads relied on weak extension checks rather than size limits, magic-byte / `ImageIO` content validation, UUID filenames, and canonical path traversal guards.
- **Frontend Stale JWT Attachment & Exam Timer Side-Effects (`SEC-011`):** Public `/auth/*` requests attached expired bearer tokens, protected screenshots rendered via unauthenticated `<img src>` URLs, `StudentExamPage` called auto-submit during React state updates, and `react-router-dom@6.30.6` carries upstream npm advisories.

### Main Improvements Completed
- Eliminated hardcoded credentials from application code, templates, and infrastructure configs; added `StartupSecurityValidator` and `application-prod.yml` to enforce strong secrets and non-root DB configuration in production.
- Implemented Flyway `V10__security_and_integrity_constraints.sql` adding `token_version`, `@Version` optimistic locking columns, `active_guard` unique constraint on active exam attempts, and query indexes.
- Added authenticated screenshot retrieval endpoints for Admin and Student ownership, moved uploads out of static web paths into `app.storage.base-dir`, and updated React UI with `ProtectedScreenshotModal`.
- Replaced `cmd.exe` process spawning in `GoogleSheetSyncService` with bounded `java.net.http.HttpClient` calls and sheet ID validation.
- Hardened `docker-compose.yml` (least-privilege MySQL user, `internal_net`/`edge_net` segmentation, `no-new-privileges`, health checks, mandatory env vars), non-root `backend/Dockerfile`, hardened `frontend/Dockerfile`, and TLS 1.2/1.3 `nginx/nginx.conf`.

### Remaining Risks
1. **Git History Secret Exposure:** Previously committed real passwords, email addresses, UPI IDs, fallback JWT secrets, and sheet IDs exist in repository Git history prior to this branch; immediate rotation and history purge are required if the repository was ever public.
2. **Transitive & Upstream Library Advisories:** `npm audit` reports 2 advisories in `react-router`/`react-router-dom@6.30.6` (patching requires major upgrade to `react-router-dom@7.18.7`); `com.razorpay:razorpay-java:1.4.6` transitively includes older `org.json:json:20180130` and `org.apache.commons:commons-text:1.3`.
3. **Unverified Container Runtime & External Integrations:** Docker image builds, live MySQL 8 container migrations, Nginx TLS runtime tests (`nginx -t`), Playwright browser E2E tests, Snyk/Semgrep/OWASP Dependency-Check scans, and live SMTP/Razorpay callbacks remain unexecuted in this environment.

---

## B. Security Findings

| ID | Finding | Severity | File | Status | Verification |
|---|---|---|---|---|---|
| `SEC-001` | Hardcoded secrets, credentials, personal UPI/email, Sheet ID, and weak JWT fallbacks | Critical | `backend/src/main/resources/application.yml`, `docker-compose.yml`, `.env.example`, `README.md`, `frontend/src/pages/admin/AdminDashboardPage.jsx`, `frontend/src/data/eventConfig.js`, `backend/src/main/java/com/bhc/bootfeet/service/GoogleSheetSyncService.java` | Fixed | Zero matches in `git grep` secret check across working tree; `StartupSecurityValidator` enforces secret entropy & rejects weak defaults (`mvn test` pass) |
| `SEC-002` | Destructive admin password/email overwrite on application restart | Critical | `backend/src/main/java/com/bhc/bootfeet/config/DataSeeder.java` | Fixed | Verified via `SecurityAndWorkflowRemediationTest` + code inspection: seeds initial admin only when no `ADMIN` role exists |
| `SEC-003` | Unauthenticated public `/uploads/**` access to payment screenshots and leaked URLs in public lookup | Critical | `backend/src/main/java/com/bhc/bootfeet/config/SecurityConfig.java`, `WebMvcConfig.java`, `RegistrationService.java`, `PayLookupResponse.java`, `nginx/nginx.conf` | Fixed | Removed `/uploads/**` handlers & permitted routes; `Phase2AuthSecurityTest` verifies unauth `401` and student `403` cross-user screenshot denial |
| `SEC-004` | Weak JWT validation, missing `iss`/`aud`/`jti`/`tokenVersion`, no server-side revocation, `UserDetailsService` generated password warning | High | `JwtUtil.java`, `JwtAuthFilter.java`, `AuthService.java`, `User.java`, `BootfeetApplication.java`, `AuthController.java` | Fixed | `Phase2AuthSecurityTest` verifies `401` on invalid/revoked tokens, logout & password-change revocation, and `403` when `mustChangePassword` is pending |
| `SEC-005` | Missing method-level RBAC (`@PreAuthorize`), question/team-lead ownership gaps, hardcoded Team Lead password fallback, temporary password leaked in API JSON | High | `Admin*Controller.java`, `TeamLead*Controller.java`, `StudentExamController.java`, `QuestionBankService.java`, `VerificationService.java`, `AdminTeamLeadController.java` | Fixed | Added `@PreAuthorize` across controllers, strict ownership checks in `QuestionBankService`/`VerificationService`, removed `tempPassword` from JSON responses, tested in `Phase2AuthSecurityTest` |
| `SEC-006` | Duplicate exam submissions, concurrent attempt creation, answer lost updates, and proctoring violation burst race conditions | High | `ExamService.java`, `Attempt.java`, `ExamTest.java`, `Answer.java`, `V10__security_and_integrity_constraints.sql`, `StudentExamPage.jsx` | Fixed | Added `PESSIMISTIC_WRITE` locks, `@Version`, `active_guard` unique constraint (`V10`), 2s violation burst dedup, idempotent submit; verified by `SecurityAndWorkflowRemediationTest` |
| `SEC-007` | Database EAGER fetching, N+1 query loops, missing indexes, unbounded participant list queries, and unversioned entities | Medium | `backend/src/main/java/com/bhc/bootfeet/entity/*.java`, `repository/*.java`, `RegistrationRepository.java`, `AdminRegistrationController.java`, `EmailService.java`, `V10__security_and_integrity_constraints.sql` | Fixed | Replaced `EAGER` associations with `LAZY`, added `JOIN FETCH`/batch count queries, pagination on `/admin/registrations`, and `V10` indexes (`mvn test` pass) |
| `SEC-008` | Shell invocation (`cmd.exe`) in Google Sheet sync and unvalidated event `mapLink` scheme | High | `GoogleSheetSyncService.java`, `AdminEventController.java` | Fixed | Replaced `ProcessBuilder` shell call with validated `HttpClient` request + sheet ID regex; restricted `mapLink` to `http`/`https` (`mvn compile` & tests pass) |
| `SEC-009` | Razorpay webhook integrity & unauthenticated status tamper risk; missing duplicate UTR check across registrations | High | `RazorpayService.java`, `PaymentController.java`, `RegistrationService.java` | Fixed | Webhook requires valid signature (`401` if absent), validates amount/currency, avoids flipping `PENDING` to `FAILED` on invalid unauth calls; UTR uniqueness enforced with pessimistic lock |
| `SEC-010` | Weak upload file validation, web-root storage path exposure, path traversal risks, and unvalidated Excel question rows silently discarded | High | `FileStorageService.java`, `QuestionBankService.java` | Fixed | Enforced 5MB image limit, extension + magic bytes + `ImageIO.read`, UUID filenames, canonical path checks, and strict Excel header/row/marks/difficulty validation |
| `SEC-011` | Frontend stale JWT on login/OTP requests, missing client `exp` check, unauthenticated `<img src>` screenshot fetches, exam timer React render side-effect | Medium | `frontend/src/api/client.js`, `ProtectedRoute.jsx`, `ProtectedScreenshotModal.jsx`, `PayLinkPage.jsx`, `StudentExamPage.jsx`, `Admin*.jsx`, `TeamLead*.jsx` | Fixed | Stripped auth header on public endpoints, enforced JWT `exp` decode, blob image fetches, `sessionStorage` answer recovery & retry, `vite build` passes cleanly |
| `SEC-012` | Docker containers running as root or MySQL `root`, missing health checks, default weak compose credentials, Nginx HTTP-only & exposing `/uploads/` | High | `backend/Dockerfile`, `frontend/Dockerfile`, `docker-compose.yml`, `nginx/nginx.conf`, `nginx/Dockerfile`, `nginx/99-ensure-certs.sh` | Fixed | Added non-root backend user, least-privilege MySQL user, `internal_net`/`edge_net`, required env vars (`:?`), TLS 1.2/1.3 & HSTS; `docker compose --profile prod config --quiet` exits `0` |
| `SEC-013` | Public leakage of live unpublished exam scores and stack trace/detail leaks via exceptions | Medium | `ExamService.java`, `ExamDto.java`, `StudentExamPage.jsx`, `GlobalExceptionHandler.java` | Fixed | Gated numeric score/correct count until `resultsPublished` is true; sanitized `GlobalExceptionHandler` responses (`application-prod.yml` disables error stacktraces) |
| `SEC-014` | Upstream vulnerability advisories in `react-router` / `react-router-dom@6.30.6` and legacy transitive Razorpay SDK deps (`org.json`, `commons-text`) | Medium | `frontend/package-lock.json`, `backend/pom.xml` (`com.razorpay:razorpay-java:1.4.6`) | Pending (Manual Review) | Observed via `npm audit --prefix frontend` (1 moderate, 1 high; upgrade to `react-router-dom@7.18.7` is breaking) and `mvn dependency:tree`; no non-breaking v6 patch available |

---

## C. Code Changes

Every modified and newly created file across branch `security/bootfete-audit-remediation` (`96` files in total prior to this report commit) is documented below.

### C.1 Configuration, Secrets, Build & Startup Hardening

1. **`.env.example`**  
   - **Original Problem:** Encouraged insecure defaults or lacked explicit secret strength, JWT issuer/audience, storage dir, and production guard toggles.  
   - **Root Cause:** Template predated least-privilege DB, JWT claim validation, and mandatory production secret checks.  
   - **Changes Made:** Replaced values with non-secret placeholders (`MYSQL_ROOT_PASSWORD`, `DB_USERNAME=bootfeet_app`, `DB_PASSWORD`, `JWT_SECRET`, `ADMIN_DEFAULT_*`, `APP_STORAGE_DIR`, `REQUIRE_STRONG_SECRETS`, `DISALLOW_ROOT_DB`, `FRONTEND_URL`).  
   - **Reason:** Document safe production environment configuration without leaking credentials.  
   - **Verification:** Validated interpolation via `docker compose --profile prod config --quiet` (exit code `0`) and secret `git grep` check.

2. **`.gitignore`**  
   - **Original Problem:** Did not exclude private upload `storage/` directory or generated `nginx/certs/` keys/certificates.  
   - **Root Cause:** Incomplete ignore rules for new non-public storage and TLS certificate artifacts.  
   - **Changes Made:** Added ignores for storage directories, TLS cert artifacts (`nginx/certs/*.crt`, `*.key`, `*.pem`), and local env files.  
   - **Reason:** Prevent accidental commits of runtime payment images or TLS private keys.  
   - **Verification:** `git status --short` confirms `frontend/node_modules`, `frontend/dist`, and `backend/target` remain untracked/ignored.

3. **`README.md`**  
   - **Original Problem:** Documented hardcoded initial administrator password directly in repository documentation.  
   - **Root Cause:** Operational convenience snippet committed plaintext credential to repo.  
   - **Changes Made:** Replaced plaintext credential references with instructions pointing to `ADMIN_DEFAULT_PASSWORD` and initial login password rotation.  
   - **Reason:** Eliminate exposed credential reuse risk in docs.  
   - **Verification:** `git grep` confirms zero instances of prior hardcoded password remain.

4. **`backend/pom.xml`**  
   - **Original Problem:** `spring-boot-starter-test` transitively pulled `com.vaadin.external.google:android-json`, conflicting with standard `org.json` warnings during tests.  
   - **Root Cause:** Missing exclusion on Spring Boot test starter.  
   - **Changes Made:** Excluded `com.vaadin.external.google:android-json` under `spring-boot-starter-test`.  
   - **Reason:** Clean test classpath resolution without duplicate `org.json` classes.  
   - **Verification:** `mvn -f backend\pom.xml dependency:tree` and `mvn clean test` succeeded (`BUILD SUCCESS`).

5. **`backend/src/main/java/com/bhc/bootfeet/BootfeetApplication.java`**  
   - **Original Problem:** Default `UserDetailsServiceAutoConfiguration` generated and logged a random Spring Security password at startup.  
   - **Root Cause:** Custom JWT filter used DB lookups directly without excluding unused default in-memory `UserDetailsService`.  
   - **Changes Made:** Added `exclude = { UserDetailsServiceAutoConfiguration.class }` on `@SpringBootApplication`.  
   - **Reason:** Prevent noisy/misleading generated password log lines on boot.  
   - **Verification:** Verified in `mvn clean test` startup logs (zero generated security password printed).

6. **`backend/src/main/resources/application.yml`**  
   - **Original Problem:** Contained weak fallback `JWT_SECRET`, hardcoded `DB_PASSWORD`, personal email/UPI/Google Sheet defaults, exposed `/uploads` config, and unguarded error disclosure settings.  
   - **Root Cause:** Development shortcuts left active in shared base configuration.  
   - **Changes Made:** Removed sensitive fallbacks, moved uploads path to `app.storage.base-dir`, added `app.jwt.issuer`/`audience`, added `app.security.require-strong-secrets` and `disallow-root-db`, disabled error stacktrace exposure.  
   - **Reason:** Ensure secure defaults across environments and parameterize JWT/security flags.  
   - **Verification:** Verified during H2 Spring context startup in `mvn clean test`.

7. **`backend/src/main/resources/application-prod.yml` *(New)***  
   - **Original Problem:** Production profile lacked explicit enforcement overriding permissive defaults.  
   - **Root Cause:** No dedicated `prod` configuration file existed.  
   - **Changes Made:** Created `application-prod.yml` enabling `app.security.require-strong-secrets: true`, `app.security.disallow-root-db: true`, `spring.jpa.open-in-view: false`, and suppression of HTTP error stacktrace/message fields.  
   - **Reason:** Enforce fail-fast security guarantees in Docker/production deployments.  
   - **Verification:** Referenced by `docker-compose.yml` (`SPRING_PROFILES_ACTIVE: prod`); validated via `StartupSecurityValidator` inspection.

8. **`backend/src/test/resources/application-test.yml`**  
   - **Original Problem:** Test profile needed strong test JWT secret and isolated storage/issuer/audience settings matching updated validator and filter rules.  
   - **Root Cause:** Test config used old secret/property structure.  
   - **Changes Made:** Configured compliant test JWT secret, issuer/audience, storage path, and H2 MySQL-mode datasource settings.  
   - **Reason:** Allow isolated deterministic integration tests without bypassing security validators.  
   - **Verification:** Executed cleanly across all 11 JUnit tests in `mvn clean test`.

9. **`backend/src/main/java/com/bhc/bootfeet/config/StartupSecurityValidator.java` *(New)***  
   - **Original Problem:** Application started silently with weak JWT secrets, placeholder strings, empty DB password, or MySQL `root` user.  
   - **Root Cause:** Missing `@PostConstruct` startup configuration guard.  
   - **Changes Made:** Added validation rejecting weak/placeholder or `<32`-byte/low-diversity `app.jwt.secret`, rejecting `root` DB user when `disallow-root-db=true`, and rejecting blank DB password outside local H2 tests.  
   - **Reason:** Guarantee fail-closed startup in production environments.  
   - **Verification:** Compiled (`106` source files) and active during `mvn clean test` Spring Boot context boot.

### C.2 Authentication, RBAC, Admin Seeding & Core Security Services

10. **`backend/src/main/java/com/bhc/bootfeet/entity/User.java`** & **`backend/src/main/java/com/bhc/bootfeet/repository/UserRepository.java`**  
    - **Original Problem:** No per-user token revocation counter (`tokenVersion`) and no role existence query for safe admin initialization.  
    - **Root Cause:** Stateless JWT tokens remained valid after password change, logout, or credential reset.  
    - **Changes Made:** Added `tokenVersion` integer field to `User` (backed by Flyway `V10`) and `existsByRoleName(String roleName)` to `UserRepository`.  
    - **Reason:** Enable server-side token invalidation and idempotent admin seeding.  
    - **Verification:** Verified via Flyway `V10` migration + `Phase2AuthSecurityTest`.

11. **`backend/src/main/java/com/bhc/bootfeet/config/DataSeeder.java`**  
    - **Original Problem:** On every startup, `DataSeeder` updated the existing admin user's email/password back to defaults and reset `mustChangePassword`.  
    - **Root Cause:** Seeder looked up username `"admin"` and overwrote credentials unconditionally.  
    - **Changes Made:** Changed seeder to check `existsByRoleName("ADMIN")`, skip modification if an admin already exists, catch multi-replica `DataIntegrityViolationException`, require configured credentials outside test/dev, and never log plaintext passwords.  
    - **Reason:** Prevent silent password resets across restarts and multi-replica races.  
    - **Verification:** Verified by `SecurityAndWorkflowRemediationTest` + startup log (`Provisioned initial administrator account 'admin'`).

12. **`backend/src/main/java/com/bhc/bootfeet/config/SecurityConfig.java`**  
    - **Original Problem:** Permitted unauthenticated `/uploads/**`, lacked JSON `401` `AuthenticationEntryPoint` / `403` `AccessDeniedHandler`, lacked tightened security headers, and relied on loose CORS settings.  
    - **Root Cause:** Initial MVP security config left upload paths open and relied on default exception handling.  
    - **Changes Made:** Removed `/uploads/**` `permitAll`, restricted public endpoints to explicit allowlist (`/api/public/health`, auth login/OTP, registration, public QR/lookup, Razorpay webhook), added JSON 401/403 handlers, configured HTTP security headers, enabled `@EnableMethodSecurity`, and tightened CORS to `app.frontend-url`.  
    - **Reason:** Enforce strict default-deny backend authorization and protect sensitive routes.  
    - **Verification:** Verified by `Phase2AuthSecurityTest` (unauthenticated requests return `401`, wrong role returns `403`).

13. **`backend/src/main/java/com/bhc/bootfeet/config/GlobalExceptionHandler.java`**  
    - **Original Problem:** Returned inconsistent error shapes and could leak internal exception details or unhandled concurrency conflicts.  
    - **Root Cause:** Missing mappings for optimistic locking, access denied, upload limit, and generic error sanitization.  
    - **Changes Made:** Added structured handlers returning `400`/`403`/`404`/`409`/`413`/`500` JSON without stack traces or internal file paths.  
    - **Reason:** Prevent information disclosure and surface meaningful errors to the frontend.  
    - **Verification:** Exercised across exception assertions in `Phase2AuthSecurityTest` and `SecurityAndWorkflowRemediationTest`.

14. **`backend/src/main/java/com/bhc/bootfeet/security/JwtUtil.java`** & **`backend/src/main/java/com/bhc/bootfeet/security/JwtAuthFilter.java`**  
    - **Original Problem:** Tokens lacked `iss`, `aud`, `jti`, and `tv` (token version); `JwtAuthFilter` trusted token role claims without verifying live DB active status, current role, `tokenVersion`, or `mustChangePassword`.  
    - **Root Cause:** Pure claim-based stateless filter design with no DB revocation check.  
    - **Changes Made:** Updated `JwtUtil` to embed/verify issuer, audience, `jti`, and `tv` claims and derive signing key robustly; updated `JwtAuthFilter` to load user state from `UserRepository`, verify active flag, role match, and `tokenVersion`, enforce `mustChangePassword` restriction to password-change/logout/me routes, and skip token parsing on public auth login/OTP endpoints.  
    - **Reason:** Prevent expired, revoked, malformed, deactivated, or pre-password-rotation tokens from accessing APIs.  
    - **Verification:** Verified in `Phase2AuthSecurityTest`.

15. **`backend/src/main/java/com/bhc/bootfeet/service/AuthService.java`**, **`backend/src/main/java/com/bhc/bootfeet/controller/AuthController.java`**, & **`backend/src/main/java/com/bhc/bootfeet/controller/PublicHealthController.java` *(New)***  
    - **Original Problem:** Logout was a no-op; password changes didn't bump `tokenVersion`; OTP login could enable user enumeration or bypass throttling; no lightweight public health route existed without DB-heavy data.  
    - **Root Cause:** Missing token revocation on logout/password-change and missing throttled OTP guard.  
    - **Changes Made:** Incremented `tokenVersion` on logout and password change (issuing fresh JWT on password change); throttled `requestOtp` with non-enumerating response; added `/api/public/health` endpoint via `PublicHealthController`.  
    - **Reason:** Enforce session invalidation and reliable Docker health probes.  
    - **Verification:** Verified via `Phase2AuthSecurityTest` (7/7 tests passed).

16. **`backend/src/main/java/com/bhc/bootfeet/service/EmailService.java`**  
    - **Original Problem:** Broadcast email loaded full entity graphs (`@Entity` lists) and async credential dispatch could not report immediate delivery status for temporary credential rotation when no password was returned in API JSON.  
    - **Root Cause:** Missing projection queries and missing synchronous return status for credential emails.  
    - **Changes Made:** Added `sendStaffCredentialsSync`, switched `broadcastEmail` to lightweight student email projections (`findApprovedStudentEmails*`), marked `sendPaymentLinkEmail` `@Transactional(readOnly = true)`, and safely skipped SMTP when credentials aren't configured.  
    - **Reason:** Avoid N+1 queries and stop exposing generated credentials in HTTP responses.  
    - **Verification:** Verified via test suite logs (`MAIL_USERNAME/MAIL_PASSWORD not configured; skipping credentials email...`).

17. **`backend/src/main/java/com/bhc/bootfeet/controller/AdminTeamLeadController.java`**, **`AdminEventController.java`**, **`AdminVerificationController.java`**, **`TeamLeadVerificationController.java`**, **`service/VerificationService.java`**, & **`service/GoogleSheetSyncService.java`**  
    - **Original Problem:** Team Lead creation defaulted to hardcoded `"BhcLead@2027"`; `VerificationService` returned `tempPassword` in JSON; `AdminEventController` accepted unvalidated `mapLink` URLs (`javascript:`/arbitrary URI risk); `GoogleSheetSyncService` executed `cmd.exe` via `ProcessBuilder` and hardcoded a live Google Sheet ID.  
    - **Root Cause:** Missing validation, missing `@PreAuthorize` annotations, insecure secret fallbacks, and shell invocation in Java service.  
    - **Changes Made:** Added `@PreAuthorize` annotations across Admin and Team Lead controllers; removed `"BhcLead@2027"` fallback (requiring >=8 char password or auto-emailing random password); stripped `tempPassword` from `VerificationService` JSON responses and bumped `tokenVersion` on password reset/toggle; restricted `AdminEventController` `mapLink` to `http`/`https`; rewrote `GoogleSheetSyncService` using `java.net.http.HttpClient` with regex validation on `sheetId` and timeouts.  
    - **Reason:** Eliminate command execution, privilege escalation, credential leakage, and unsafe link injection.  
    - **Verification:** Verified via `Phase2AuthSecurityTest`, `FullSystemWorkflowTest`, and Maven compilation.

### C.3 Payment Security, File Storage, Examination & Database Layer

18. **`backend/src/main/resources/db/migration/V10__security_and_integrity_constraints.sql` *(New)***  
    - **Original Problem:** Schema lacked `users.token_version`, Hibernate optimistic `@Version` columns on mutable exam tables, active-attempt DB uniqueness guard, and composite query indexes.  
    - **Root Cause:** Migrations `V1`–`V9` did not enforce concurrent attempt uniqueness or versioning at DB level.  
    - **Changes Made:** Added `token_version` (`users`), `version` (`tests`, `attempts`, `answers`), `active_guard` + `UNIQUE uk_attempts_guard (test_id, student_id, active_guard)`, and query performance indexes.  
    - **Reason:** Enforce data integrity under multi-replica/concurrent load without dropping or altering existing records.  
    - **Verification:** Validated and applied by Flyway during `mvn clean test` (`Successfully applied 10 migrations to schema "public", now at version v10`).

19. **`backend/src/main/java/com/bhc/bootfeet/config/WebMvcConfig.java`** & **`backend/src/main/java/com/bhc/bootfeet/service/FileStorageService.java`**  
    - **Original Problem:** `WebMvcConfig` mapped `/uploads/**` directly to disk without authentication; `FileStorageService` saved files using predictable names inside static paths without magic-byte/`ImageIO` content validation or path canonicalization checks.  
    - **Root Cause:** Direct static resource exposure and trusting client extensions/Content-Type.  
    - **Changes Made:** Removed `/uploads/**` resource handler in `WebMvcConfig`; moved base directory to `app.storage.base-dir`; enforced 5MB file cap, allowed extension whitelist, magic-byte + `ImageIO.read` verification (PNG/JPEG/WEBP), UUID filenames, canonical path traversal prevention, and `loadQrImage()`/`loadScreenshot()` helpers.  
    - **Reason:** Block malicious uploads, path traversal, and unauthorized screenshot scraping.  
    - **Verification:** Verified via `Phase2AuthSecurityTest` and `SecurityAndWorkflowRemediationTest`.

20. **`backend/src/main/java/com/bhc/bootfeet/service/RegistrationService.java`**, **`RazorpayService.java`**, **`dto/PayLookupResponse.java`**, **`dto/AdminRegistrationDto.java`**, **`controller/PublicRegistrationController.java`**, **`AdminRegistrationController.java`**, & **`PaymentController.java`**  
    - **Original Problem:** Short predictable payment codes; public `/api/public/pay/{code}` leaked `paymentScreenshotUrl`; duplicate UTRs were unchecked across registrations; Razorpay webhook lacked signature `401` guard and `amount`/`currency` checks; missing automatic `StudentVerification` creation and participant pagination.  
    - **Root Cause:** Unsecured lookup DTOs, un-locked payment submission path, and unbounded `/admin/registrations` fetch.  
    - **Changes Made:** Generated 8-char `BF-2027-XXXXXXXX` codes; masked UTR and replaced `paymentScreenshotUrl` with `screenshotUploaded` boolean in `PayLookupResponse`; added pessimistic lock & cross-registration duplicate UTR check; added `GET /api/public/payment-qr`, Admin-only `GET /api/admin/registrations/{id}/screenshot`, paginated/filtered `/admin/registrations`, idempotent approve/cash-paid with audit logs, and synced `User.email` edits; hardened `RazorpayService` & `PaymentController` webhook validation.  
    - **Reason:** Protect PII/payment screenshots, prevent duplicate payment tampering, and scale participant tables cleanly.  
    - **Verification:** Verified in `FullSystemWorkflowTest`, `Phase2AuthSecurityTest`, and `SecurityAndWorkflowRemediationTest`.

21. **`backend/src/main/java/com/bhc/bootfeet/controller/StudentExamController.java`**, **`AdminQuestionBankController.java`**, **`AdminTestController.java`**, & **`TeamLeadQuestionController.java`**  
    - **Original Problem:** Lacked explicit `@PreAuthorize` method guards and Student endpoints to list registrations or fetch their own payment screenshot safely.  
    - **Root Cause:** Access relied on URL path rules without student screenshot/registration endpoints.  
    - **Changes Made:** Added `@PreAuthorize` on all four controllers and added `STUDENT`-owned `GET /api/student/registrations` and `GET /api/student/registrations/{id}/screenshot`.  
    - **Reason:** Allow students to view only their own payment proof while blocking cross-student IDOR.  
    - **Verification:** `Phase2AuthSecurityTest` proves Student A receives `403` attempting to fetch Student B's screenshot.

22. **`backend/src/main/java/com/bhc/bootfeet/service/QuestionBankService.java`**, **`ExamService.java`**, & **`dto/ExamDto.java`**  
    - **Original Problem:** Team leads could access/modify unauthorized question banks or locked banks; Excel import could silently skip bad rows or allow unsafe parameters; concurrent `startTest`, `saveAnswer`, `submitAttempt`, `recordViolation`, and `endTest` risked duplicate attempts/results, race conditions, or lost answers; live scores leaked before result publication.  
    - **Root Cause:** Absence of pessimistic/optimistic locking, weak Excel validation, unverified `TestQuestion` membership when saving answers, and un-gated result DTOs.  
    - **Changes Made:** Enforced ownership and lock checks in `QuestionBankService`, strict file signature/header/row/`negativeMarks`/difficulty validation, and batch question counts; added `PESSIMISTIC_WRITE` locks on `Student` (start) and `Attempt` (save/submit/violation/end/cancel), `testQuestionRepository.existsByTestIdAndQuestionId` verification, 2s violation burst deduplication + type validation, server deadline checks in `getAttemptStatus`, idempotent submit/publish/end/start, and `resultsPublished` gating on `ResultItem` in `ExamDto`/`ExamService`.  
    - **Reason:** Guarantee exam integrity, concurrency safety, and strict Team Lead/Student authorization.  
    - **Verification:** Verified across `FullSystemWorkflowTest`, `Phase2AuthSecurityTest`, and `SecurityAndWorkflowRemediationTest`.

23. **Entities (`backend/src/main/java/com/bhc/bootfeet/entity/*.java`)**  
    - Modified: `Answer.java`, `ApprovalMessage.java`, `Attempt.java`, `ExamTest.java`, `Question.java`, `QuestionApprovalHistory.java`, `QuestionBank.java`, `Result.java`, `StudentVerification.java`, `TeamLeadEvent.java`, `TestQuestion.java`.  
    - **Original Problem:** Multiple `@ManyToOne` associations defaulted to `FetchType.EAGER`, triggering N+1 loads; `ExamTest`, `Attempt`, and `Answer` lacked optimistic `@Version` locking; `Attempt` lacked `activeGuard` column.  
    - **Root Cause:** Default JPA EAGER fetch annotations and unversioned entities.  
    - **Changes Made:** Switched `ManyToOne` mappings to `FetchType.LAZY`, added `@Version` on `ExamTest`, `Attempt`, and `Answer`, and mapped `activeGuard` on `Attempt`.  
    - **Reason:** Prevent N+1 cascade fetching and lost updates while enforcing unique active exam attempts.  
    - **Verification:** Schema validated cleanly against Hibernate & Flyway `V10` in `mvn clean test`.

24. **Repositories (`backend/src/main/java/com/bhc/bootfeet/repository/*.java`)**  
    - Modified: `ApprovalMessageRepository.java`, `AttemptRepository.java`, `ExamTestRepository.java`, `QuestionApprovalHistoryRepository.java`, `QuestionBankRepository.java`, `QuestionRepository.java`, `RegistrationEventRepository.java`, `RegistrationRepository.java`, `ResultRepository.java`, `StudentRepository.java`, `StudentVerificationRepository.java`, `TeamLeadEventRepository.java`, `TeamLeadRepository.java`, `TestQuestionRepository.java`, `ViolationRepository.java`.  
    - **Original Problem:** Queries loaded entity collections piecemeal without `JOIN FETCH` or batch group counts, lacked `PESSIMISTIC_WRITE` methods, and `/admin/registrations` fetched unbounded tables into memory.  
    - **Root Cause:** Derived queries relied on lazy loops or full table scans.  
    - **Changes Made:** Added `JOIN FETCH` queries, batch group-count projections, `PESSIMISTIC_WRITE` locks on attempts/tests/students/registrations, `existsByTestIdAndQuestionId`, `findFilteredRegistrationIds` paginated query, student email projections for `EmailService`, and `findUnverifiedRegistrationEvents`.  
    - **Reason:** Eliminate N+1 bottlenecks and enforce transactional locks for concurrency safety.  
    - **Verification:** All 23 Spring Data JPA repositories bootstrapped cleanly and executed in `mvn clean test`.

25. **Backend Tests (`backend/src/test/java/com/bhc/bootfeet/`)**  
    - Modified: `FullSystemWorkflowTest.java`, `Phase2AuthSecurityTest.java`. New: `SecurityAndWorkflowRemediationTest.java`.  
    - **Original Problem:** Existing tests assumed old `/uploads/**` static URLs and old response fields, and lacked coverage for restart-safe `DataSeeder`, Team Lead question ownership/locked-bank denial, unpublished result gating, concurrent exam starts/submits, and proctoring violation burst auto-submission.  
    - **Root Cause:** Incomplete regression test coverage.  
    - **Changes Made:** Updated existing workflow and security tests to verify protected screenshot endpoints & password-change JWT rotation, and created `SecurityAndWorkflowRemediationTest` testing concurrency, proctoring burst dedup/auto-submit, Team Lead RBAC, and `DataSeeder` preservation.  
    - **Reason:** Provide automated regression verification for critical security & exam invariants.  
    - **Verification:** `mvn -f backend\pom.xml -o clean test` passed `11/11` tests (`0` failures, `0` errors, `0` skipped).

### C.4 Frontend Remediation (`frontend/src/`)

26. **`frontend/src/api/client.js`** & **`frontend/src/components/admin/ProtectedRoute.jsx`**  
    - **Original Problem:** Request interceptor attached stale JWT tokens even to public `/auth/login`, `/auth/request-otp`, and `/admin/auth/login` calls; client-side route guard did not inspect JWT `exp`; axios had no request timeout.  
    - **Root Cause:** Unconditional token header injection and missing JWT expiry helper.  
    - **Changes Made:** Skipped `Authorization` attachment for public auth/registration/lookup URLs; added base64url JWT `exp` expiry check (`isTokenExpired`/`getStoredUser`); added 30s timeout and `401`/forced password-change handling; cleared expired sessions in `ProtectedRoute.jsx`.  
    - **Reason:** Stop stale JWT failures on public endpoints and expire invalid frontend sessions promptly.  
    - **Verification:** Bundled cleanly via `npm run build --prefix frontend`.

27. **`frontend/src/components/common/ProtectedScreenshotModal.jsx` *(New)***  
    - **Original Problem:** Admin modals loaded payment screenshots via direct unauthenticated `<img src="${BACKEND_ORIGIN}${url}">` tags, incompatible with authenticated screenshot endpoints.  
    - **Root Cause:** Old design relied on public static `/uploads/**`.  
    - **Changes Made:** Created modal component fetching the protected image endpoint via axios `responseType: 'blob'`, creating/revoking `URL.createObjectURL`, and displaying loading/error states cleanly.  
    - **Reason:** Allow authorized admins to view student payment proofs securely without exposing public image URLs.  
    - **Verification:** Bundled cleanly in `vite build`.

28. **`frontend/src/components/admin/AdminLayout.jsx`**, **`frontend/src/components/teamlead/TeamLeadLayout.jsx`**, & **`frontend/src/pages/auth/ChangePasswordPage.jsx`**  
    - **Original Problem:** Sign-out cleared `localStorage` without calling `POST /api/auth/logout` to revoke server `tokenVersion`; `ChangePasswordPage` did not persist refreshed JWT returned on password change.  
    - **Root Cause:** Client-only logout and incomplete response handling after password rotation.  
    - **Changes Made:** Called `/api/auth/logout` on Admin, Team Lead, and `ChangePasswordPage` sign-out; saved newly rotated JWT returned by `/auth/change-password`.  
    - **Reason:** Guarantee immediate server-side JWT revocation on logout and seamless continuation after password rotation.  
    - **Verification:** Bundled cleanly in `vite build`.

29. **`frontend/src/data/eventConfig.js`** & **`frontend/src/pages/admin/AdminDashboardPage.jsx`**  
    - **Original Problem:** Contained hardcoded personal UPI ID, personal sender Gmail address, and generated QR preview URIs even when no UPI ID was set.  
    - **Root Cause:** Personal test values committed to initial codebase.  
    - **Changes Made:** Removed hardcoded personal UPI ID/email from `eventConfig.js` and `AdminDashboardPage.jsx`; rendered fallback message when UPI ID is unset.  
    - **Reason:** Eliminate leaked personal identifiers in compiled frontend JS bundles.  
    - **Verification:** Compiled bundle built cleanly; `git grep` shows zero exposed email/UPI values.

30. **`frontend/src/pages/PayLinkPage.jsx`**  
    - **Original Problem:** Read unauthenticated `paymentScreenshotUrl`, used raw fetch/unvalidated size check, and allowed submitting without checking upload limits clearly.  
    - **Root Cause:** Coupled to public upload URL exposure and weak client validation.  
    - **Changes Made:** Switched status rendering to `screenshotUploaded` boolean + masked UTR without fetching unauthenticated screenshot URLs, and enforced client 5MB PNG/JPEG/WEBP file validation.  
    - **Reason:** Align payment lookup UX with protected screenshot endpoints and upload restrictions.  
    - **Verification:** Compiled in `vite build`.

31. **`frontend/src/pages/student/StudentExamPage.jsx`**  
    - **Original Problem:** Countdown `setInterval` triggered `handleSubmit` inside a React `setState` updater; transient network drops lost unsaved answers; tab-switch/blur listeners fired bursts of redundant violation calls; numeric scores rendered even before results publication.  
    - **Root Cause:** Side-effect inside state updater and missing client cooldown/recovery state.  
    - **Changes Made:** Fixed timer expiry via ref/effect outside state updaters; added `sessionStorage` local answer backup & retry sync on reconnect; added 2.5s proctoring violation cooldown; gated score display behind `resultsPublished`.  
    - **Reason:** Prevent double-submit bugs, answer loss on hiccups, and false violation cascades.  
    - **Verification:** Compiled in `vite build`.

32. **Remaining Admin & Team Lead Pages (`frontend/src/pages/admin/AdminParticipantsPage.jsx`, `AdminEventDetailsPage.jsx`, `AdminEventsPage.jsx`, `AdminTeamLeadsPage.jsx`, `AdminTestsPage.jsx`, `AdminVerificationsPage.jsx`, `frontend/src/pages/teamlead/TeamLeadQuestionsPage.jsx`, `TeamLeadVerificationsPage.jsx`)**  
    - **Original Problem:** Multiple mutation handlers lacked `try/catch` error notifications; `AdminParticipantsPage` & `AdminEventDetailsPage` used public `<img src>` screenshot modals and lacked pagination (`AdminParticipantsPage`); `AdminTeamLeadsPage` hinted at `"BhcLead@2027"`; `AdminVerificationsPage` displayed `tempPassword` in admin UI toasts.  
    - **Root Cause:** Optimistic UI calls without failure paths, legacy password hints, and unpaginated participant table.  
    - **Changes Made:** Added `try/catch` error toast/banner handling across mutations; switched screenshot previews to `ProtectedScreenshotModal`; added pagination controls on `AdminParticipantsPage`; removed hardcoded password hint in `AdminTeamLeadsPage`; removed `tempPassword` toast rendering in `AdminVerificationsPage`.  
    - **Reason:** Harden UI feedback, remove credential exposure in DOM/toasts, and improve scalability.  
    - **Verification:** `npm run build --prefix frontend` succeeded (`dist/` generated in `18.03s`).

### C.5 Docker & Nginx Infrastructure (`docker-compose.yml`, `Dockerfile`, `nginx/`)

33. **`backend/Dockerfile`**  
    - **Original Problem:** Container ran Java process as `root`, stored uploads in `/app/uploads`, and lacked container `HEALTHCHECK`.  
    - **Root Cause:** Default single-user JRE image setup.  
    - **Changes Made:** Created dedicated non-root `bootfeet` user/group, provisioned `/app/storage` ownership, dropped to `USER bootfeet`, and added `HEALTHCHECK` probing `/api/public/health`.  
    - **Reason:** Follow least-privilege container runtime practices and expose container health state.  
    - **Verification:** Inspected Dockerfile syntax (`docker` daemon unavailable for image build).

34. **`frontend/Dockerfile`**  
    - **Original Problem:** Minimal inline Nginx config leaked `server_tokens`, lacked security headers and static cache headers, and lacked `HEALTHCHECK`.  
    - **Root Cause:** Bare static SPA Nginx snippet.  
    - **Changes Made:** Disabled `server_tokens`, added `X-Content-Type-Options` & `X-Frame-Options`, added immutable cache policy under `/assets/`, and added `HEALTHCHECK`.  
    - **Reason:** Harden internal frontend static container.  
    - **Verification:** Inspected config; container build pending live Docker daemon.

35. **`docker-compose.yml`**  
    - **Original Problem:** Ran backend using MySQL `root` credentials, embedded weak default `JWT_SECRET`/`MYSQL_ROOT_PASSWORD`, lacked health checks / `service_healthy` dependencies, placed all services on one flat network, lacked `restart: unless-stopped` & `no-new-privileges`, and named volume `uploads_data` mapped to `/app/uploads`.  
    - **Root Cause:** Development-centric Compose definition.  
    - **Changes Made:** Provisioned non-root `MYSQL_USER` (`bootfeet_app`), required sensitive env vars with `:?` syntax, enabled `SPRING_PROFILES_ACTIVE: prod`, `REQUIRE_STRONG_SECRETS: "true"`, `DISALLOW_ROOT_DB: "true"`, split `internal_net` (internal-only) & `edge_net`, added `restart: unless-stopped`, `no-new-privileges:true`, healthchecks, `storage_data:/app/storage`, TLS port `443`, and `prod` profile on `nginx` while preserving 3 backend replicas.  
    - **Reason:** Enforce least-privilege DB access, network isolation, fail-closed env validation, and container readiness ordering.  
    - **Verification:** `docker compose --profile prod config --quiet` passed (exit code `0`) with supplied env vars.

36. **`nginx/nginx.conf`**, **`nginx/Dockerfile` *(New)***, & **`nginx/99-ensure-certs.sh` *(New)***  
    - **Original Problem:** Served HTTP port `80` only without TLS, routed `/uploads/` to backend, omitted security headers and proxy timeouts, and set permissive login rate limits (`30r/s`, burst `60`).  
    - **Root Cause:** Unencrypted reverse-proxy setup with legacy static upload route.  
    - **Changes Made:** Configured HTTP->HTTPS redirect (retaining `/api/public/health`), TLS 1.2/1.3 + HSTS + security headers, `return 404` on `/uploads/`, stricter rate limits on login/OTP (`10r/s`, burst `20`) and public write endpoints (`20r/s`, burst `30`), `client_max_body_size 6M`, proxy timeouts & `proxy_next_upstream` across 3 backend replicas, plus `nginx/Dockerfile` & `99-ensure-certs.sh` fallback cert bootstrap.  
    - **Reason:** Protect transport confidentiality, mitigate brute-force/upload DoS, and block legacy upload paths at the edge.  
    - **Verification:** Mounted in `docker compose --profile prod config`; live `nginx -t` pending running Docker daemon (`nginx` not installed locally).

---

## D. Testing Results

| Test | Result | Details |
|---|---|---|
| Backend compilation | **PASS** | `mvn -f backend\pom.xml -o clean test` compiled `106` main `.java` source files and `3` test `.java` files on Java 17 (`BUILD SUCCESS`). |
| Backend tests | **PASS** | `mvn -f backend\pom.xml -o clean test` (with `-DargLine=-javaagent:...\byte-buddy-agent-1.14.19.jar` for Windows sandbox pipe restriction): `Tests run: 11, Failures: 0, Errors: 0, Skipped: 0` (`FullSystemWorkflowTest`: 1, `Phase2AuthSecurityTest`: 7, `SecurityAndWorkflowRemediationTest`: 3). Flyway validated & applied `V1`–`V10` on H2. |
| Frontend build | **PASS** | `npm ci --prefix frontend` installed `159` packages (`exit 0`); `npm run build --prefix frontend` built `dist/` (`vite v7.3.8`, `2025` modules, `dist/assets/index-CiruiQ1e.js` `548.13 kB`, `built in 18.03s`, `exit 0`). |
| Frontend tests | **NOT CONFIGURED / SKIPPED** | `frontend/package.json` defines only `dev`, `build`, `preview`. `eslint` and `playwright` are `NOT_INSTALLED`, and no Vitest/Jest unit suite is configured. |
| Security scans | **PARTIAL / MIXED** | `npm audit --prefix frontend` executed: found **2** advisories on `react-router` / `react-router-dom@6.30.6` (`1 moderate`, `1 high`; upgrade to `react-router-dom@7.18.7` flagged as breaking change). `snyk` CLI (`snyk.ps1`) returned `BLOCKED / Authentication error (SNYK-0005, 401 Unauthorized)`. `semgrep`, `dependency-check`, `eslint`, and `playwright` are `NOT_INSTALLED`. `mvn -f backend\pom.xml dependency:tree` executed cleanly (`BUILD SUCCESS`), surfacing transitive `com.razorpay:razorpay-java:1.4.6` deps `org.json:json:20180130` and `org.apache.commons:commons-text:1.3`. |
| Docker build | **PARTIAL / BLOCKED** | `Docker version 29.8.2`, `Docker Compose version v5.5.1`: `docker compose --profile prod config --quiet` exited `0` (valid syntax/schema). Image builds & live container health checks are **BLOCKED** because Docker Desktop engine pipe (`npipe:////./pipe/dockerDesktopLinuxEngine`) is not running. |
| Nginx validation | **NOT VERIFIED** | Native `nginx` is `NOT_INSTALLED_LOCALLY` and Docker Desktop daemon is offline, so `nginx -t` inside container could not run. Compose mount & syntax updated cleanly in `nginx/nginx.conf`. |
| End-to-end workflows | **PASS (Backend) / NOT RUN (Browser)** | Backend registration, payment upload/approval/rejection, RBAC cross-role isolation, Team Lead question bank ownership & locking, exam start/save/proctoring-burst/submit idempotency, and result gating verified in `11/11` MockMvc Spring Boot tests. Real browser Playwright E2E and live MySQL 8 container runtime were not executed (`playwright` `NOT_INSTALLED`, Docker offline). |

---

## E. Remaining Issues

### 1. Unresolved Dependency & Code Advisories
- **`react-router` / `react-router-dom@6.30.6` (`npm audit`):** 1 high and 1 moderate upstream advisory (including backslash/tab open-redirect normalization bypasses and `matchPath`/`matchRoutes` ReDoS; BootFete does not use SSR hydration `deserializeErrors`). Resolving via `npm audit fix --force` installs `react-router-dom@7.18.7`, a major breaking upgrade from v6 that requires route/future-flag regression testing before applying.
- **Transitive Maven Dependencies via `com.razorpay:razorpay-java:1.4.6`:** Pulls `org.json:json:20180130` and `org.apache.commons:commons-text:1.3`. Upgrading/testing Razorpay SDK compatibility or explicitly overriding safe transitive versions should be evaluated if Razorpay gateway is enabled in production.

### 2. Missing Security & QA Tooling
- **`snyk`**: Installed, unauthenticated (`SNYK-0005`). Authenticate via `snyk auth` to run full vulnerability scanning on `backend/pom.xml` and `frontend/package-lock.json`.
- **`semgrep`**, **`dependency-check` (OWASP)**, **`eslint`**, **`playwright`**: `NOT_INSTALLED` on the environment; static SAST, CVE NVD backend scanning, frontend linting, and browser E2E automation remain gaps until installed in CI or workstation.

### 3. Checks Not Executed Here
- `docker compose --profile prod build` and `docker compose --profile prod up -d` (blocked by inactive Docker Desktop daemon).
- Live `mysql:8.0` Flyway migration execution (Flyway `V1`–`V10` passed against H2 in MySQL compatibility mode; verify `V10` indexes/columns cleanly against MySQL 8 on staging or pre-production backup before cutover).
- `nginx -t` syntax test inside the Nginx Alpine container and TLS handshake verification.
- Live SMTP email delivery (`spring-boot-starter-mail`) and signed live Razorpay webhook event replay.

### 4. Required Environment Variables Before Production Startup
Production containers and `StartupSecurityValidator` require:
- `MYSQL_ROOT_PASSWORD` (strong MySQL root password)
- `DB_USERNAME` (non-root MySQL user, default `bootfeet_app`) & `DB_PASSWORD` (strong app DB password)
- `JWT_SECRET` (minimum 32 characters, high entropy, non-placeholder)
- `ADMIN_DEFAULT_EMAIL` & `ADMIN_DEFAULT_PASSWORD` (only used on fresh database with zero `ADMIN` accounts; paired with `ADMIN_FORCE_PASSWORD_CHANGE=true`)
- `FRONTEND_URL` (exact canonical origin, e.g. `https://bootfete.example.edu.in`)
- Optional integrations when enabled: `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `RAZORPAY_KEY_ID`, `RAZORPAY_KEY_SECRET`, `RAZORPAY_WEBHOOK_SECRET`, `UPI_ID`, `UPI_NAME`, `GOOGLE_FORM_SECRET`, `GOOGLE_SHEET_ID`.

### 5. Mandatory Credential Rotations
Because hardcoded secrets and personal identifiers existed in prior Git commits on `main`, **treat all previously committed values as compromised**:
1. Rotate the initial administrator password immediately in any deployed database and rotate any `ADMIN_DEFAULT_PASSWORD` stored in deployment notes.
2. Rotate any reused Gmail app passwords / SMTP credentials or Google Apps Script webhook URLs (`GOOGLE_FORM_SECRET` / sheet access) previously exposed in config files.
3. Generate a completely fresh >=256-bit `JWT_SECRET` (invalidating all previously signed tokens).
4. Rotate any personal/institution UPI configurations if desired and scrub prior Git commits (`git filter-repo`) before keeping the repository public.

### 6. Manual Deployment Actions & Business Clarifications
- **TLS Certificates:** Mount CA-signed `server.crt` and `server.key` into `./nginx/certs/` in production instead of relying on the container's fallback self-signed certificate generator (`nginx/99-ensure-certs.sh`).
- **Nginx Startup Profile:** Start Nginx in production using `docker compose --profile prod up -d --build` after configuring `.env`.
- **Business Sign-Off Needed:** Confirm whether to schedule a `react-router-dom` v6 -> v7 upgrade window and confirm production deployment TLS termination (Nginx container directly vs external reverse proxy / Cloudflare).

---

## F. Production Readiness Checklist

| Category | Item | Classification | Evidence / Notes |
|---|---|---|---|
| **Code & Build** | Backend compiles on Java 17 & passes tests | **READY** | `mvn -f backend\pom.xml -o clean test`: `11/11` passed (`BUILD SUCCESS`) |
| **Code & Build** | Frontend Vite bundle compiles cleanly | **READY** | `npm run build --prefix frontend`: `dist/` built cleanly (`exit 0`) |
| **Secrets & Auth** | Hardcoded secrets removed & startup guard added | **READY** | `StartupSecurityValidator`, `application-prod.yml`, zero matches in secret grep |
| **Secrets & Auth** | Credential rotation & Git history scrub completed | **NEEDS MANUAL ACTION** | Prior commits on `main` retain historical hardcoded secrets |
| **Payments** | Private screenshot storage, magic-byte check, RBAC ownership | **READY** | Verified in `Phase2AuthSecurityTest` & `FileStorageService` |
| **Examination** | Pessimistic/optimistic locks, active attempt guard, result gating | **READY** | Verified in `FullSystemWorkflowTest` & `SecurityAndWorkflowRemediationTest` |
| **Database** | Flyway `V10` validated on H2 | **READY (H2)** | `V1`–`V10` applied on H2; **NOT VERIFIED** against live MySQL 8 container |
| **Dependencies** | Frontend & Maven transitive CVEs audited | **NOT READY (Minor)** | `npm audit` flags `react-router-dom@6.30.6`; `snyk`/OWASP scans incomplete |
| **Infrastructure** | Compose config syntax & least-privilege wiring | **READY (Config)** | `docker compose --profile prod config --quiet` passed (`exit 0`) |
| **Infrastructure** | Docker image builds, live startup health, Nginx `-t`, real TLS certs | **NOT VERIFIED / NEEDS MANUAL ACTION** | Docker daemon offline on audit host; CA TLS certs must be provisioned |
| **QA / E2E** | Automated frontend unit tests & Playwright browser E2E | **NOT VERIFIED** | Frontend test harness & Playwright `NOT_INSTALLED` |

---

## G. Git Summary

- **Current Branch:** `security/bootfete-audit-remediation` (base branch `main` at `7f2199c` left untouched)
- **Total Code/Config Files Modified/Added:** `96` files (`+3485 / -784` lines across Commits 1–5), plus this final report (`BOOTFETE_FULL_STACK_REMEDIATION_REPORT.md`)
- **Commit IDs:**
  - `c77ef88` — `chore(security): remove hardcoded secrets and harden startup config` (`9` files)
  - `be08386` — `fix(auth): harden JWT validation, RBAC, and safe admin seeding` (`17` files)
  - `56ceb74` — `fix(payment,exam,db): secure storage, idempotent exams, Flyway V10, and tests` (`46` files)
  - `dba2ee9` — `fix(frontend): enforce auth expiry, protected uploads, and exam stability` (`18` files)
  - `525d086` — `chore(infra): harden Docker Compose, non-root runtime, and TLS Nginx` (`6` files)
  - `28b7cbd` — `docs(audit): add BOOTFETE full-stack remediation report` (`1` file; followed by this Git summary sync commit)
- **Pushed to Remote:** **Yes** — pushed to `origin/security/bootfete-audit-remediation` (`https://github.com/BalaBharathiS1903/BootFete.git`).
- **Pull Request Created:** **No** — ready for review and PR creation via `https://github.com/BalaBharathiS1903/BootFete/pull/new/security/bootfete-audit-remediation`.
