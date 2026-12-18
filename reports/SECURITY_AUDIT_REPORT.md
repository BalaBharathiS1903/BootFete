# BOOTFEET — Security Audit Report

**Audit Date:** 2026-12-16  
**Mode:** Strict Read-Only Static Security Audit (no exploits, no destructive tests, no external code uploads)

---

## 1. Security Tool Status

| Tool | Status | Notes |
|---|---|---|
| **Snyk** | `NOT_INSTALLED` | `snyk` not found on `PATH` |
| **Semgrep** | `NOT_INSTALLED` | `semgrep` not found on `PATH` |
| **OWASP Dependency-Check** | `NOT_INSTALLED` | Not on `PATH`; `org.owasp:dependency-check-maven` not in `backend/pom.xml` |

---

## 2. Authentication & Authorization Architecture

- **Authentication:** Stateless JWT (`jjwt` `0.12.6`) via `SecurityConfig.java` (`SessionCreationPolicy.STATELESS`) and `BCryptPasswordEncoder`. `JwtUtil.java:22-28` enforces >= 32-byte HMAC-SHA secret and 24h expiration (`86400000` ms).
- **RBAC:** `SecurityConfig.java:47-59` restricts `/api/admin/**` to `ROLE_ADMIN`, `/api/team-lead/**` to `ROLE_TEAM_LEAD`, `/api/student/**` to `ROLE_STUDENT`, and `/api/auth/**` to `authenticated()`.
- **Object-Level Guards:** `EventAccessGuard` (team-lead event assignment), `StudentAccessGuard` (approved student verification), `ExamService.findAttemptOwnedOrThrow` (attempt ownership), `FormSecretFilter` (constant-time `MessageDigest.isEqual` on `X-FORM-SECRET`), and `RazorpayService` (server-side `totalAmount` calculation + HMAC signature verification).

---

## 3. Security Findings

### `SEC-01` — Hardcoded Fallback `JWT_SECRET` and `DB_PASSWORD` in Compose / Config
- **Category:** Secrets & Configuration | **Status:** `Confirmed issue`
- **Severity:** **Critical**
- **Affected Files:** `docker-compose.yml:7,24-25`, `backend/src/main/resources/application.yml:53`
- **Description:** `JWT_SECRET` and `DB_PASSWORD` declare hardcoded fallback defaults. If environment variables are omitted at runtime, containers start with publicly committed secrets.
- **Evidence:**
  - `docker-compose.yml:25`: `JWT_SECRET: ${JWT_SECRET:-prod-jwt-secret-key-...}` *(redacted)*
  - `docker-compose.yml:7,24`: `MYSQL_ROOT_PASSWORD` / `DB_PASSWORD` fallback `${DB_PASSWORD:-bootfeet_...}` *(redacted)*
  - `application.yml:53`: `secret: ${JWT_SECRET:dev-only-secret-key-...}` *(redacted)*
- **Impact:** Complete JWT forgery for any role (`ADMIN`, `TEAM_LEAD`, `STUDENT`) and database compromise.
- **Recommended Fix:** Remove fallback values for `JWT_SECRET` and `DB_PASSWORD` in `docker-compose.yml` and production `application.yml` so startup fails fast if unset.

### `SEC-02` — `DataSeeder` Overwrites Admin Password on Every Startup + Hardcoded Default Passwords
- **Category:** Authentication & Secrets | **Status:** `Confirmed issue`
- **Severity:** **Critical**
- **Affected Files:** `backend/src/main/java/com/bhc/bootfeet/config/DataSeeder.java:59-76`, `backend/src/main/resources/application.yml:58`, `.env.example:11`, `backend/src/main/java/com/bhc/bootfeet/controller/AdminTeamLeadController.java:75-77`
- **Description:** `DataSeeder.run()` unconditionally resets `adminUser.setPasswordHash(...)`, `admin.setPasswordHash(...)`, and `mustChangePassword(false)` on every boot. Default passwords are also present in `application.yml:58`, `.env.example:11`, and `AdminTeamLeadController.java:77` (fallback team-lead password).
- **Evidence:** `DataSeeder.java:61-76` mutates the existing admin user on every startup; `.env.example:11` and `application.yml:58` set a non-placeholder default password *(redacted)*.
- **Impact:** Admin password changes via `/api/auth/change-password` are wiped on every server restart.
- **Recommended Fix:** Seed the default admin only when no `ADMIN` user exists (`countByRoleName == 0`), replace committed passwords with placeholders, and require explicit or `SecureRandom` passwords for new Team Leads.

### `SEC-03` — Public `/uploads/**` Exposes `upi-settings.properties` & Payment Screenshots
- **Category:** Sensitive Data Exposure & Access Control | **Status:** `Confirmed issue`
- **Severity:** **High**
- **Affected Files:** `backend/src/main/java/com/bhc/bootfeet/service/FileStorageService.java:17-19`, `backend/src/main/java/com/bhc/bootfeet/config/WebMvcConfig.java:13-17`, `backend/src/main/java/com/bhc/bootfeet/config/SecurityConfig.java:50`, `nginx/nginx.conf:44-47`
- **Description:** `upi-settings.properties` is written inside `uploads/`, and `/uploads/**` is `permitAll()` in `SecurityConfig` and proxied publicly by Nginx.
- **Evidence:** `FileStorageService.java:19` (`Paths.get("uploads", "upi-settings.properties")`), `SecurityConfig.java:50` (`.requestMatchers("/uploads/**").permitAll()`).
- **Impact:** Unauthenticated users can download `/uploads/upi-settings.properties` and enumerate student payment screenshots.
- **Recommended Fix:** Move `upi-settings.properties` outside `uploads/` (or into MySQL) and serve payment screenshots through an authenticated `ROLE_ADMIN` endpoint.

### `SEC-04` — Plaintext Temporary Password Returned in HTTP Response
- **Category:** Sensitive Data Exposure | **Status:** `Confirmed issue`
- **Severity:** **High**
- **Affected Files:** `backend/src/main/java/com/bhc/bootfeet/service/VerificationService.java:241-243,280-288`
- **Description:** `adminApprove` and `resendCredentials` put `"tempPassword"` into the JSON HTTP response even when email delivery succeeds.
- **Evidence:** `VerificationService.java:242` (`result.put("tempPassword", tempPassword);`), `VerificationService.java:282`.
- **Impact:** Plaintext student credentials are exposed in browser network logs, proxy logs, and admin UI memory.
- **Recommended Fix:** Deliver credentials exclusively via email and omit `tempPassword` from HTTP responses (or return only when `!emailSent` as an explicit fallback).

### `SEC-05` — JWT & Session State Stored in `localStorage`
- **Category:** Session / Token Security | **Status:** `Confirmed issue`
- **Severity:** **High**
- **Affected Files:** `frontend/src/api/client.js:6-44`
- **Description:** `bootfeet_token`, `bootfeet_admin_token`, and `bootfeet_user` are stored in `localStorage`.
- **Evidence:** `client.js:25-28` (`localStorage.setItem(TOKEN_KEY, data.token)`).
- **Impact:** Any future XSS vector can exfiltrate active `ADMIN`, `TEAM_LEAD`, or `STUDENT` JWTs.
- **Recommended Fix:** Migrate JWT transport to `HttpOnly; Secure; SameSite=Strict` cookies with CSRF protection.

### `SEC-06` — Weak Rate Limiting & Unauthenticated PII Registration Lookup
- **Category:** Brute Force & Broken Access Control | **Status:** `Confirmed issue`
- **Severity:** **High**
- **Affected Files:** `nginx/nginx.conf:14,27-34`, `backend/src/main/java/com/bhc/bootfeet/controller/PublicRegistrationController.java:34-54`, `backend/src/main/java/com/bhc/bootfeet/service/AuthService.java:127-164`
- **Description:** Nginx rate-limits only `/api/auth/login` at `30r/s` (`burst=60`), leaving `/api/admin/auth/login`, `/api/auth/request-otp`, `/api/public/registrations/**`, and `/api/payments/**` unlimited. `GET/POST /api/public/registrations/history` and `GET /api/public/registrations/pay/{code}` expose student PII (`registerNo`, UTR, screenshot URL) without authentication.
- **Evidence:** `nginx/nginx.conf:14,27-28`; `PublicRegistrationController.java:34-54`.
- **Impact:** Enables brute-force login/OTP attacks, OTP email bombing, and email-based PII enumeration.
- **Recommended Fix:** Tighten Nginx rate limits (`5r/m`–`10r/m`), add per-account/IP lockout in `AuthService`, and gate registration history behind OTP or signed lookup tokens.

### `SEC-07` — Unhandled Exception Message Leakage in HTTP 500 Responses
- **Category:** Information Disclosure | **Status:** `Confirmed issue`
- **Severity:** **Medium**
- **Affected Files:** `backend/src/main/java/com/bhc/bootfeet/config/GlobalExceptionHandler.java:33-38`, `RazorpayService.java:81,115`, `AuthService.java:160`
- **Description:** `handleGeneric` returns `ex.getMessage()` directly in HTTP `500` JSON responses without logging.
- **Evidence:** `GlobalExceptionHandler.java:37` (`Map.of("error", ex.getMessage() != null ? ...)`).
- **Impact:** Internal SQL/JPA/gateway details may be leaked to clients.
- **Recommended Fix:** Log exceptions server-side with SLF4J and return a generic `"Internal server error"` message.

### `SEC-08` — Image Upload Validation Relies Only on Client `Content-Type`
- **Category:** File Upload Security | **Status:** `Confirmed issue`
- **Severity:** **Medium**
- **Affected Files:** `backend/src/main/java/com/bhc/bootfeet/service/FileStorageService.java:111-120`
- **Description:** `validateImageAndGetExt` inspects only `file.getContentType()` without checking magic bytes or decoding via `ImageIO`.
- **Evidence:** `FileStorageService.java:115-119`.
- **Impact:** Arbitrary non-image files can be uploaded with a spoofed `Content-Type: image/png` and served from `/uploads/**`.
- **Recommended Fix:** Verify magic bytes / decode with `ImageIO.read(...)` and serve uploads with `X-Content-Type-Options: nosniff`.

### `SEC-09` — Missing Nginx Security Headers, TLS, and Least-Privilege DB User
- **Category:** Infrastructure & Transport Security | **Status:** `Confirmed issue`
- **Severity:** **Medium**
- **Affected Files:** `nginx/nginx.conf:23-53`, `docker-compose.yml:22-23`, `application.yml:15-16`
- **Description:** Nginx listens on HTTP port 80 without `X-Frame-Options`, `X-Content-Type-Options`, `Content-Security-Policy`, `Referrer-Policy`, or `HSTS`; backend connects to MySQL as `root` with `useSSL=false&allowPublicKeyRetrieval=true`.
- **Evidence:** `nginx/nginx.conf:23-53`; `docker-compose.yml:22-23`.
- **Impact:** Clickjacking/MIME-sniffing exposure and excessive DB privileges if backend is compromised.
- **Recommended Fix:** Add security headers & TLS termination in Nginx; create a least-privilege MySQL application user.

### `SEC-10` — No JWT Revocation on Logout & `JwtAuthFilter` Skips `active` Check
- **Category:** Session Management | **Status:** `Confirmed issue`
- **Severity:** **Medium**
- **Affected Files:** `backend/src/main/java/com/bhc/bootfeet/security/JwtAuthFilter.java:36-52`, `backend/src/main/java/com/bhc/bootfeet/service/AuthService.java:89-124`
- **Description:** `JwtAuthFilter` does not check `User.isActive()`, and `logout()` only rotates student OTPs without revoking active `ADMIN`/`TEAM_LEAD` JWTs.
- **Evidence:** `JwtAuthFilter.java:36-52`; `AuthService.java:89-124`.
- **Impact:** Deactivated or logged-out accounts retain valid JWTs until 24h expiration.
- **Recommended Fix:** Check user `active` status (or `tokenVersion` claim) in `JwtAuthFilter`.

### `SEC-11` — Missing Root `.gitignore`
- **Category:** Configuration Hygiene | **Status:** `Confirmed issue`
- **Severity:** **Low**
- **Affected Files:** `D:\BHC College\BOOTFEET\.gitignore` (missing)
- **Description:** No root `.gitignore` exists, increasing risk of committing `.env` or `uploads/` artifacts.
- **Impact:** Accidental secret or PII exposure in VCS.
- **Recommended Fix:** Add root `.gitignore` ignoring `.env`, `.env.*` (except `.env.example`), `uploads/`, `target/`, `node_modules/`.

### `SEC-12` — Static SQLi, XSS & Dependency Inventory Summary
- **Category:** Code & Dependency Hygiene | **Status:** `Confirmed (Clean on static SQLi/XSS; SCA Not Tested)`
- **Severity:** **Informational**
- **Affected Files:** `backend/src/main/java/com/bhc/bootfeet/repository/`, `frontend/src/`, `backend/pom.xml`, `frontend/package.json`
- **Description:** No string-concatenated SQL/JDBC statements found; no `dangerouslySetInnerHTML`, `innerHTML`, `eval()`, or `javascript:` URLs found in `frontend/src/`. Automated CVE scanning (`Snyk`, `OWASP Dependency-Check`) was `NOT_INSTALLED`.
- **Recommended Fix:** Add `dependency-check-maven` / `npm audit` / `Semgrep` to CI.
