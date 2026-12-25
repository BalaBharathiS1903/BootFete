# Phase 0 Test Inventory, Execution Results & Verification Plan — BOOTFETE 2K27

**Owner:** Agent 4 (QA and Security Auditor — `phase0-qa-security-auditor`, verified by Agent 1)  
**Working Tree Integrity:** `git status --porcelain` recorded **176** entries before and **176** entries after all Phase 0 runs (`git diff --check` exited `0`). Zero source, test, or config files were created or modified.

---

## 1. Executed Checks & Tool Availability (This Session)

| Check / Tool | Exact Command | Status | Exit Code | Observed Result / Counts |
|---|---|---|---:|---|
| Java 17 | `$env:JAVA_HOME = 'C:\Program Files\Java\jdk-17'; & "$env:JAVA_HOME\bin\java.exe" -version` | `PASS` | `0` | `java version "17" 2021-09-14 LTS` |
| Node / npm | `node -v; npm -v` | `PASS` | `0` | Node `v25.9.0`, npm `11.14.1` |
| Frontend `node --test` | `npm --prefix frontend test` | `PASS` | `0` | **16 tests: 16 passed, 0 failed, 0 skipped** (6556.9 ms) |
| Frontend TypeScript | `npm --prefix frontend run typecheck` (`tsc --noEmit`) | `PASS` | `0` | 0 diagnostics (`tsconfig.json` excludes `ChangePasswordPage.jsx`) |
| Frontend ESLint | `npm --prefix frontend run lint` | `PASS` | `0` | 0 errors, 0 warnings (`src`, `otp-ui/Login.jsx`) |
| Frontend Format Check | `npm --prefix frontend run format:check` | `PASS` | `0` | 0 errors |
| Frontend Jest | `npm --prefix frontend run jest` | `PASS` | `0` | **1 suite: 2 passed, 0 failed, 0 skipped** (`qa/controls.jest.mjs`) |
| Frontend `otp-ui` test | `npm --prefix frontend/otp-ui test` | `FAIL` | `1` | `Missing script: "test"` in `frontend/otp-ui/package.json` |
| Frontend `npm audit` | `npm --prefix frontend audit --json` | `BLOCKED` | `1` | `403 Forbidden` (sandbox/network blocked) |
| Playwright E2E | `npx --prefix frontend playwright --version`; `playwright install --dry-run` | `NOT RUN` | `0` | Playwright `1.66.0` CLI present; `%LOCALAPPDATA%\ms-playwright` empty; browsers `NOT_INSTALLED` |
| Backend Maven Suite (H2) | `Set-Location backend; $env:JAVA_HOME = 'C:\Program Files\Java\jdk-17'; .\mvnw.cmd test -B` | `PASS` (3 skipped) | `0` | **47 tests run, 0 failures, 0 errors, 3 skipped** (01:39 min; H2 `MODE=MySQL`, mocked `JavaMailSender`) |
| Maven `quality` / `sca` | Inspected `backend/pom.xml:162-201` | `NOT RUN` | — | Profiles exist (`jacoco:0.8.16`, `spotbugs:4.10.5.0`, `dependency-check:13.1.0`); skipped in Phase 0 |
| MySQL / Docker / Redis | `Get-Command docker`, `Test-NetConnection`, `Get-CimInstance` | `BLOCKED` / `NOT RUN` | `1` | Port `3306` listening locally (`TcpTestSucceeded=True`), MySQL `8.0.46` client present; Docker/CIM service checks blocked or hung |
| Postman / Newman | Inspected `postman/BOOTFETE.postman_collection.json`, `postman/run.cjs` | `NOT RUN` | — | Requires live loopback backend + `RUN_POSTMAN=true` |
| `semgrep` / `trivy` / `sonar` / `k6` / `newman` / `gradle` | `Get-Command` checks | `NOT_INSTALLED` | — | Not globally installed on PATH |

### Backend Surefire Per-Class Results (`backend/target/surefire-reports/*.txt`)
- `GlobalExceptionHandlerTest`: **2 run, 0 failed, 0 errors, 0 skipped** (0.537 s)
- `LegacyMigrationGuardTest`: **5 run, 0 failed, 0 errors, 1 skipped** (8.478 s — skipped `stopsBeforeDroppingLegacyRecordsOnLocalMySql`, needs `BOOTFETE_GUARD_SCHEMA`)
- `PrivateSeedTest`: **4 run, 0 failed, 0 errors, 1 skipped** (35.10 s — skipped `portalSmoke`, needs `RUN_BROWSER=true`)
- `RegistrationValidationTest`: **14 run, 0 failed, 0 errors, 0 skipped** (10.61 s)
- `RoleAccessAndWorkflowTest`: **22 run, 0 failed, 0 errors, 1 skipped** (31.26 s — skipped `localPostmanCollection`, needs `RUN_POSTMAN=true`)

---

## 2. Existing Test Inventory & Coverage Gaps

### Inventory
- **Backend (`backend/src/test/java/com/bhc/bootfeet/`):** 47 declared `@Test` methods across 5 files using H2 `MODE=MySQL` + `MockMvc` + `@MockBean JavaMailSender`.
- **Frontend Node/Jest (`18` active unit tests):** `client.test.js` (4), `ProtectedRoute.test.js` (1), `workflows.test.js` (5), `answerQueue.test.js` (2), `focusLoss.test.js` (1), `studentRounds.test.js` (1), `qa/google-form.test.mjs` (2), `qa/controls.jest.mjs` (2).
- **Frontend Browser Specs (unexecuted in Phase 0):** `qa/experience.spec.js` (mocked API UI specs — 7 tests, `8` cited previously across describe blocks), `qa/portal.spec.js` (4 live backend+Mailpit E2E tests), `qa/smoke.mjs`.
- **API Collection:** `postman/BOOTFETE.postman_collection.json` (15 requests, 37 assertions covering Public health/events/schedule, Admin auth/users/conflicts/messages/sheet, Google Form webhook).

### Critical Testing Gaps
1. **No Real MySQL 8 Concurrency/Migration Tests:** `pom.xml` has no Testcontainers (`testcontainers-mysql`). H2 `MODE=MySQL` does not prove InnoDB gap/row locking (`SELECT ... FOR UPDATE`), `OtpRateLimit` concurrency, or MySQL DDL safety (`V1–V24` + future `V25+`).
2. **Weak Concurrency Assertion (`RegistrationValidationTest:408-466`):** Accepts any exception as slot rejection and allows 1 or 2 successes without verifying exact failure causes or zero deadlocks.
3. **Zero React Component/DOM Unit Tests:** Interactive pages (`RegisterPage`, `StudentExamPage`, `AdminTestsPage`, `AdminParticipantsPage`, `EventLeadRegistrationsPage`, `Directory`, `otp-ui/Login.jsx`) lack React Testing Library DOM/event tests; `otp-ui` has no test script.
4. **Suite Exclusion (`frontend/package.json:17`):** `npm run e2e` executes only `qa/portal.spec.js`, silently omitting `qa/experience.spec.js`.
5. **Untested Backend/Security Paths:** `/api/admin/auth/login` denial, `/api/auth/logout` `tokenVersion` revocation, `StartupSecurityValidator`, `overrideRules=true`, `Marketing` uniqueness, `ImportService.syncGoogleSheet`, `PushController`, `AdminDirectoryController`, `EventLeadController.cancel`, formula injection, and strict JSON DTO field allowlists across all roles.

---

## 3. Aligned Phase 1–12 Verification & Test Strategy

| Phase | Test Scope & Strategy (Agent 4) |
|---|---|
| **Phase 1 (Existing Bugs)** | Write failing regression tests first for each approved bug (`BE-01–19`, `F01–16`, `N01–05`, `QA-01`, `SEC-04–08`) in `RoleAccessAndWorkflowTest`, `RegistrationValidationTest`, `LegacyMigrationGuardTest`, `client.test.js`, `workflows.test.js`, `answerQueue.test.js`, and new `staff-workflows.spec.js`; verify minimal fixes pass without breaking existing suites. |
| **Phase 2 (College/Shift/Dept/Unit)** | `CollegeImportTest` + unit/MockMvc tests: valid CSV (`college,district,type,source`), duplicate skipping, malformed rows, UTF-8/bad encoding handling, idempotent repeat imports, disabled shift/dept/college rejection on new selections, unique `(college, shift, department)` constraint. |
| **Phase 3 (Dept Lead OTP & Lifecycle)** | `DepartmentLeadWorkflowTest`: OTP valid, invalid, expired, replayed, resent (old code invalidated), cooldown, attempt limit, IP rate limit; lifecycle `PENDING_OTP -> OTP_VERIFIED -> PENDING_APPROVAL -> APPROVED\|REJECTED`; 2nd active lead blocked by transaction + DB unique key; lead replacement revoking old JWT/account while keeping unit, members, registrations, scores, and audit trail. |
| **Phase 4 (Members & Registration)** | `MemberRegistrationTest`: case-insensitive email dedup within unit, duplicate displays existing record, cross-unit member rejection, mandatory `VEG/NON_VEG` (no default), Marketing 3–5 members + 1 team/unit, radio team-lead selection, solo auto-leader, structured block reasons (`2-event`, `clash`, `unavailable`, `other-unit`, `duplicate`, `capacity`). |
| **Phase 5 (Rules & Concurrency)** | **MySQL Testcontainers (`RegistrationConcurrencyMySqlTest`):** Flyway `V1–V28` clean run on MySQL 8; 10th entry accepted, 11th rejected, rejection releases space, admin limit change respected; simultaneous submissions racing last unit slot, simultaneous cross-unit 2-event submissions for same normalized email, prelims+mains overlap checks, schedule-change clash flagging without deletion; Event Head unit-code manual entry + full approval history. |
| **Phase 6 (Food Dashboard & CSV)** | `FoodReportTest`: normalized-email deduplication, latest preference wins, `NOT_SELECTED` historical fallback, all-rejected exclusion, Approved vs Pending precedence, multi-filter combinations, UTF-8 CSV quoting + formula-injection (`=,+,-,@,\t,\r`) escaping, non-admin `403` enforcement. |
| **Phase 7 (Anonymous Results & DTOs)** | `ResultVisibilityTest`: secure random `unitCode`/`teamCode` collision handling, mains-only `normalized = mains / max * 100`, prelims/rejected team exclusion, max-marks validation, duplicate/protected score edit rejection, approved championship/tie-break verification, and **JSON field-level serialization tests** verifying zero identity leak to Public/Judge/Event Head (including nested DTOs). |
| **Phase 8 (Frontend & A11y)** | React Testing Library unit/component suite + Playwright cross-viewport (`320, 768, 1024, 1440px`) checks for zero horizontal overflow, form validation, loading/empty/error/success states, modal focus trap/Escape/return focus, keyboard navigation, labels, contrast, and zero console errors. |
| **Phase 9 (Security & Code Quality)** | Full OWASP ASVS/Top 10 verification, SpotBugs + FindSecBugs + JaCoCo (`-Pquality`), OWASP Dependency-Check (`-Psca`), `npm audit`, `eslint`, `tsc`, `Semgrep`/`Trivy` where supported; propose CI workflow extensions without auto-deploy. |
| **Phase 10 (Full Testing & Regression)** | Full backend (JUnit + MockMvc + MySQL Testcontainers), frontend (Node + Jest + RTL), Postman/Newman (expanded all-role collection), and end-to-end Playwright journey (CSV import -> shifts/depts -> dept lead apply/OTP/approve -> login -> members/food -> register -> approve/reject -> food totals/CSV -> Event Head unit-code entry -> Judge marks -> anonymous results -> Admin full view + DB assertions) + regression of exams, retests, messaging, legacy auth, and Google Forms. Report exact line, branch, and function/method coverage. |
| **Phase 11 (Performance)** | Isolated `k6` concurrency/load benchmarks + Lighthouse audits across login, OTP, dropdowns, members, registration, approval, food dashboard, and public results (real measured avg/P95/P99/RPS/errors/pool/slow queries only). |
| **Phase 12 (Final Verification)** | Clean end-to-end command execution of all builds, Flyway validation, tests, scans, coverage, perf, producing final 7 `docs/audit/*_REPORT.md` release gate reports. |
