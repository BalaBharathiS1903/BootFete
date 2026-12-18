# BOOTFEET — Prioritized Recommendations & Remediation Roadmap

**Audit Date:** 2026-12-16  
**Note:** No fixes have been applied yet (Read-Only Audit Mode). Approve specific items before implementation.

---

## Priority 0 — Critical Security Fixes (Immediate)

1. **`SEC-01` Remove Hardcoded Fallback Secrets:** Remove fallback values for `JWT_SECRET` and `DB_PASSWORD` in `docker-compose.yml:7,24-25` and `application.yml:53` so missing env vars fail fast.
2. **`SEC-02` Stop Overwriting Admin Password on Startup:** Update `DataSeeder.java:59-76` to seed the admin account only when no `ADMIN` exists (`countByRoleName == 0`), replace committed default passwords in `application.yml:58` and `.env.example:11` with placeholders, and require explicit or `SecureRandom` passwords in `AdminTeamLeadController.java:75-77`.

---

## Priority 1 — High-Impact Security, Data Integrity & Stability Fixes

3. **`SEC-03` / `BE-03` Protect `/uploads/**` & Harden Image Uploads:** Move `upi-settings.properties` out of `uploads/`, serve payment screenshots via an authenticated `ROLE_ADMIN` endpoint, and validate uploaded images with `ImageIO.read(...)` / magic bytes.
4. **`SEC-04` / `BE-07` Stop Returning Plaintext `tempPassword` in HTTP Responses:** Omit `tempPassword` from `VerificationService.adminApprove` and `resendCredentials` JSON responses when email delivery succeeds.
5. **`BE-01` / `SEC-07` Fix Exception Leakage:** Log `Exception` in `GlobalExceptionHandler.handleGeneric` via SLF4J and return a generic `"Internal server error"` message.
6. **`BE-04` Enforce Question Ownership in `ExamService.saveAnswer`:** Verify `testQuestionRepository.existsByTestIdAndQuestionId(test.getId(), q.getId())` before saving answers.
7. **`FE-01` Fix `StudentExamPage` Auto-Submit & Double-Submit:** Move `handleSubmit()` out of `setRemaining` into a `useEffect`, add a `submitting` guard, and wrap in `try/catch`.
8. **`FE-02` Fix Stale Token Attachment in `client.js`:** Exclude `/admin/auth/login` and `/auth/request-otp` from `needsAuth`.
9. **`API-01` Display Field-Level Validation Errors on Frontend:** Update `client.js` / page `catch` blocks to surface `err.response?.data?.fields` alongside `error`.
10. **`DB-01` / `DB-02` / `DB-03` / `DB-04` Fix JPA Performance & Concurrency:**
    - Switch `FetchType.EAGER` associations to `LAZY` + `@EntityGraph` / `JOIN FETCH`.
    - Replace `VerificationService.ensureVerificationsSynced()` and `EmailService.broadcastEmail()` `findAll()` loops with targeted queries + `Pageable`.
    - Move Razorpay HTTPS and SMTP calls outside `@Transactional`, and fire `@Async` emails via `AFTER_COMMIT`.
    - Add pessimistic locking for `LIVE` exam attempt creation and `DataIntegrityViolationException` handling in `saveAnswer`.
11. **`SEC-05` / `SEC-06` Session & Rate-Limit Hardening:** Tighten Nginx rate limits on `/api/auth/*`, `/api/admin/auth/*`, and `/api/public/registrations/*`; plan migration from `localStorage` JWTs to `HttpOnly; Secure; SameSite=Strict` cookies.

---

## Priority 2 — Medium Reliability, API & Database Improvements

12. **`API-02` / `BE-09`:** Return `400 BAD_REQUEST` instead of `500` on missing `X-Razorpay-Signature` in `PaymentController.webhook`.
13. **`API-03`:** Fix `multipart/form-data` header handling in `AdminDashboardPage.jsx:64` / `client.js`.
14. **`FE-04` / `FE-05` / `FE-06` / `FE-07` / `FE-08`:** Add `try/catch` + disabled states to all admin/team-lead/student handlers, extract duplicated modals/lists, revoke `URL.createObjectURL`, add 404 route + Error Boundary + `React.lazy`, and fix `scheduledStartAt` `:00` check.
15. **`WF-01`:** Mask `LIVE` exam scores in `submitAttempt` / `getAttemptStatus` and `StudentExamPage` until `resultsPublished == true`.
16. **`DB-05` / `DB-06` / `DB-07`:** Add Flyway `V10` indexes (`payment_status`, `students.email`, `admin_status`, `team_lead_status`, `tests.status`, `question_banks.status`), add missing FKs, and use a least-privilege MySQL user with TLS.
17. **`BE-06` / `BE-10` / `BE-11` / `BE-12`:** Enforce `User.isActive()` in `JwtAuthFilter`, replace raw `Map` bodies with `@Valid` DTOs, remove Windows-only `cmd.exe` in `GoogleSheetSyncService`, and move repository logic out of controllers.

---

## Priority 3 — Tooling, Testing & Code Quality (Missing Tools Setup)

18. **Add Backend Static Analysis & Coverage:** Configure `jacoco-maven-plugin` and `spotbugs-maven-plugin` in `backend/pom.xml`, and run `.\mvnw.cmd test` outside the sandbox to verify current H2 suite + coverage.
19. **Add Frontend Linting & Testing:**
    - `npm install --save-dev eslint` in `frontend/`
    - `npm install --save-dev vitest @testing-library/react @playwright/test` in `frontend/`
20. **Add Security Scanning in CI:** Integrate `Semgrep`, `Snyk` (or `npm audit`), and `OWASP Dependency-Check` (`org.owasp:dependency-check-maven`) in GitHub Actions.
21. **Cleanup:** Add root `.gitignore`, remove dead `launchRazorpay` (or wire it into `PayLinkPage`), fix accessibility `aria-label` / `htmlFor` attributes, and extract duplicate `parseCsvLine`.
