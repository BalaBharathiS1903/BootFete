# BOOTFEET — Full Stack Audit Report

**Audit Date:** 2026-12-16  
**Target Workspace:** `D:\BHC College\BOOTFEET\`  
**Plugin Used:** `full-stack-guardian` v1.0.0 (`C:\Users\Asus-2026\.gemini\config\plugins\full-stack-guardian\`)  
**Audit Mode:** **Strict Read-Only** (zero application source files, dependencies, configs, or database records were modified)

---

## 1. Executive Summary

A coordinated, multi-agent read-only audit of **BOOTFEET** (Bishop Heber College — MCA Event Registration & Online Examination System) was conducted across its React.js frontend, Java Spring Boot backend, MySQL 8.0 / Flyway database layer, REST API contracts, security posture, and end-to-end workflows.

### Overall Quality Assessment
- **Architecture & Feature Completeness:** **Strong foundation.** The application cleanly implements a multi-role platform (`ADMIN`, `TEAM_LEAD`, `STUDENT`, and public registration/payment) with Flyway `V1`–`V9` migrations, stateless JWT authentication, `BCrypt` password hashing, server-side Razorpay signature/amount verification, and `ddl-auto: validate` + `open-in-view: false`.
- **Production Readiness:** **Not yet production-ready without remediation.** The audit identified **2 Critical** security configuration issues (hardcoded fallback secrets in `docker-compose.yml`/`application.yml` and `DataSeeder` overwriting the admin password on every startup), **10+ High** findings across security, JPA/Hibernate fetching (`EAGER` N+1, network I/O inside `@Transactional`, live exam attempt/saveAnswer race conditions), exception leakage (`GlobalExceptionHandler`), frontend exam auto-submit (`handleSubmit` inside `setRemaining` state updater), and API validation error-shape handling.
- **Automated Tooling & Test Execution:** Static analysis and E2E tools (`ESLint`, `Playwright`, `SpotBugs`, `JaCoCo`, `Snyk`, `Semgrep`, `OWASP Dependency-Check`) are `NOT_INSTALLED` / `NOT_CONFIGURED`. Live Maven test execution (`.\mvnw.cmd test`) was `BLOCKED` in the sandboxed shell (hung/timed out after 120s), and local servers (`localhost:8080`, `localhost:5173`) were `UNREACHABLE` from the sandbox. Historical Surefire reports on disk (`FullSystemWorkflowTest`: 1 test, `Phase2AuthSecurityTest`: 5 tests) are documented separately as non-session artifacts.

---

## 2. Detected Stack & Architecture

| Layer | Technology / Details | Source |
|---|---|---|
| **Frontend** | React `18.3.1`, Vite (`@vitejs/plugin-react` `4.3.4`), `react-router-dom` `6.28.0`, `axios` `1.7.7`, `framer-motion` `11.11.17`, `lucide-react` `0.460.0`, Tailwind CSS `3.4.15` | [frontend/package.json](file:///D:/BHC%20College/BOOTFEET/frontend/package.json) |
| **Backend** | Java `17`, Spring Boot `3.3.5` (Maven Wrapper `mvnw.cmd`), Web, Data JPA, Security, Validation, Mail, `jjwt` `0.12.6`, `razorpay-java` `1.4.6`, `poi-ooxml` `5.3.0` | [backend/pom.xml](file:///D:/BHC%20College/BOOTFEET/backend/pom.xml) |
| **Database** | MySQL `8.0` (`24` tables, Flyway `V1`–`V9`), Hibernate `ddl-auto: validate`, `open-in-view: false`, HikariCP (`maximum-pool-size: 25`) | [application.yml](file:///D:/BHC%20College/BOOTFEET/backend/src/main/resources/application.yml) |
| **Infrastructure** | Docker Compose (`mysql`, 3x `backend`, `frontend`, `nginx:1.27-alpine`), H2 test profile | [docker-compose.yml](file:///D:/BHC%20College/BOOTFEET/docker-compose.yml), [nginx.conf](file:///D:/BHC%20College/BOOTFEET/nginx/nginx.conf) |

---

## 3. Tool Availability & Execution Matrix

| Tool | Category | Status | Details / Notes |
|---|---|---|---|
| **Java / Javac** | Runtime | `AVAILABLE` | `C:\Program Files\Common Files\Oracle\Java\javapath\java.exe` |
| **Node.js / npm / npx** | Runtime | `AVAILABLE` | `node` v25.9.0 |
| **Maven Wrapper (`mvnw.cmd`)** | Build / Test | `BLOCKED` | Wrapper exists in `backend/`; `mvnw.cmd test` hung in sandboxed shell |
| **MySQL CLI** | Database | `AVAILABLE` (`SKIPPED`) | `mysql.exe` present; live DB check skipped (no read-only target/creds) |
| **ESLint** | Frontend Lint | `NOT_INSTALLED` | Not in `frontend/package.json` or `node_modules/.bin` |
| **Playwright** | E2E Testing | `NOT_INSTALLED` | Not in `frontend/package.json` or `node_modules/.bin` |
| **Vitest / Jest** | Frontend Test | `NOT_INSTALLED` | No test script or runner in `frontend/package.json` |
| **SpotBugs** | Java Static | `NOT_INSTALLED` | `spotbugs-maven-plugin` not configured in `backend/pom.xml` |
| **JaCoCo** | Java Coverage | `NOT_INSTALLED` | `jacoco-maven-plugin` not configured in `backend/pom.xml` |
| **Snyk** | Security SCA | `NOT_INSTALLED` | `snyk` not on `PATH` |
| **Semgrep** | Security SAST | `NOT_INSTALLED` | `semgrep` not on `PATH` |
| **OWASP Dependency-Check** | Security SCA | `NOT_INSTALLED` | Not on `PATH` and not in `backend/pom.xml` |

---

## 4. Critical & High-Priority Issues Summary

> Full details (Description, Evidence, Impact, Recommended Fix) for every finding are in the domain reports linked in Section 6.

### Critical
1. **`SEC-01`** (`Critical` | Confirmed): Hardcoded fallback `JWT_SECRET` and `DB_PASSWORD` in `docker-compose.yml:7,24-25` and `application.yml:53`.
2. **`SEC-02`** (`Critical` | Confirmed): `DataSeeder.java:59-76` unconditionally overwrites the admin password on every startup, combined with hardcoded default passwords in `application.yml:58`, `.env.example:11`, and `AdminTeamLeadController.java:75-77`.

### High
3. **`SEC-03` / `BE-03`** (`High` | Confirmed): `uploads/upi-settings.properties` and `uploads/screenshots/` are publicly exposed under `/uploads/**` (`permitAll()`), and image upload validation relies solely on client `Content-Type`.
4. **`SEC-04` / `BE-07`** (`High` | Confirmed): `VerificationService.java:241-243,280-288` returns plaintext `tempPassword` in HTTP JSON responses.
5. **`SEC-05`** (`High` | Confirmed): JWTs and user session data are stored in `localStorage` (`frontend/src/api/client.js:6-44`), exposing tokens to any future XSS.
6. **`SEC-06`** (`High` | Confirmed): Weak rate limiting in `nginx.conf:14,27-34` (`30r/s`, `burst=60` only on `/api/auth/login`) and unauthenticated email/code registration lookups (`PublicRegistrationController.java:34-54`).
7. **`BE-01`** (`High` | Confirmed): `GlobalExceptionHandler.java:33-38` returns raw `ex.getMessage()` in HTTP `500` responses without logging.
8. **`BE-04`** (`High` | Confirmed): `ExamService.java:474-487` (`saveAnswer`) does not verify that `questionId` belongs to the attempt's `ExamTest`.
9. **`DB-01`** (`High` | Confirmed): Widespread `FetchType.EAGER` associations across 11 entity fields (`Question`, `TestQuestion`, `Answer`, `Attempt`, `Result`, `StudentVerification`, `ExamTest`, `QuestionBank`, `TeamLeadEvent`, `ApprovalMessage`, `QuestionApprovalHistory`) causing N+1 queries.
10. **`DB-02`** (`High` | Confirmed): Unbounded `findAll()` calls and N+1 sync loop (`VerificationService.ensureVerificationsSynced`, `EmailService.broadcastEmail`, zero `Pageable` usage).
11. **`DB-03` / `BE-05`** (`High` | Confirmed): External Razorpay HTTPS and SMTP calls inside `@Transactional` boundaries, plus `@Async` emails fired before outer transaction commit.
12. **`DB-04` / `BE-08`** (`High` | Confirmed): Race conditions on `LIVE` exam attempt creation (`ExamService.startOrResumeAttempt`) and `saveAnswer` upsert.
13. **`FE-01`** (`High` | Confirmed): `StudentExamPage.jsx:37-50` calls async `handleSubmit()` inside `setRemaining` state updater without `try/catch` or double-submit guard.
14. **`FE-02`** (`High` | Confirmed): `client.js:61-65` attaches stale `Authorization: Bearer` tokens to `/admin/auth/login` and `/auth/request-otp`.
15. **`API-01`** (`High` | Confirmed): Error shape mismatch — `GlobalExceptionHandler.handleValidation` returns `{ error, fields }`, while frontend catch blocks only read `err.response?.data?.error` and drop field-level messages.

---

## 5. Medium, Low & Informational Summary

- **Medium:** `FE-03` (`Date.now()` QR cache-buster in render), `FE-04` (missing `try/catch` & in-flight states in 10 admin/team-lead/student pages), `FE-05` (oversized components & duplicated modals/lists), `FE-06` (unrevoked `URL.createObjectURL`), `FE-07` (missing 404 route, Error Boundary, `React.lazy`), `FE-08` (`scheduledStartAt` `:00` append bug), `BE-06` (`JwtAuthFilter` skips `User.isActive()` check), `BE-09` (`PaymentController.webhook` throws `IllegalArgumentException` -> 500), `BE-10` (missing `@Valid` / raw `Map` bodies), `BE-11` (Windows-only `cmd.exe` in `GoogleSheetSyncService`), `BE-12` (controller-to-repository bypass), `DB-05` (missing indexes on `payment_status`, `status`, `email`), `DB-06` (missing FKs on `ended_by_user_id` / `assigned_by`, enum literal in JPQL), `DB-07` (`useSSL=false` + `root` DB user), `API-03` (missing `multipart/form-data` override in `AdminDashboardPage` QR upload), `WF-01` (`LIVE` exam score shown immediately before `publish-results`), `WF-05` (zero frontend test suite).
- **Low / Informational:** `FE-09` (dead `launchRazorpay` code), `FE-10` (missing `useEffect` dep in `PayLinkPage`), `FE-11` (hardcoded `'admin'` label & inconsistent `/auth/logout`), `FE-12` (a11y gaps on icon buttons/labels), `BE-13` (duplicate filter registration), `BE-14` (duplicate `parseCsvLine`), `BE-15` (email PII in `GET` query param), `DB-08` (missing `equals`/`hashCode` & local-timezone timestamps), `SEC-10` (no JWT denylist on logout), `SEC-11` (missing root `.gitignore`), `API-06`/`API-07` (10 unused/external backend endpoints).

---

## 6. Generated Audit Reports

1. [FULL_STACK_AUDIT_REPORT.md](file:///D:/BHC%20College/BOOTFEET/reports/FULL_STACK_AUDIT_REPORT.md)
2. [SECURITY_AUDIT_REPORT.md](file:///D:/BHC%20College/BOOTFEET/reports/SECURITY_AUDIT_REPORT.md)
3. [FRONTEND_AUDIT_REPORT.md](file:///D:/BHC%20College/BOOTFEET/reports/FRONTEND_AUDIT_REPORT.md)
4. [BACKEND_AUDIT_REPORT.md](file:///D:/BHC%20College/BOOTFEET/reports/BACKEND_AUDIT_REPORT.md)
5. [API_TEST_REPORT.md](file:///D:/BHC%20College/BOOTFEET/reports/API_TEST_REPORT.md)
6. [DATABASE_AUDIT_REPORT.md](file:///D:/BHC%20College/BOOTFEET/reports/DATABASE_AUDIT_REPORT.md)
7. [TEST_COVERAGE_REPORT.md](file:///D:/BHC%20College/BOOTFEET/reports/TEST_COVERAGE_REPORT.md)
8. [RECOMMENDATIONS.md](file:///D:/BHC%20College/BOOTFEET/reports/RECOMMENDATIONS.md)
