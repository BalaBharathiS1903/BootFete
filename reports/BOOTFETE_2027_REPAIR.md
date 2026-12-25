# BOOTFETE 2027 | Repair and verification • 21 December 2026

**PARTIAL**. Local Java and Docker are running. The live Google integration, real email delivery and full browser workflows with live sign-in remain unverified.

## Diagnosis and changes

GitHub's default branch `main`, local HEAD and `origin/main` all pointed to [779c32d](https://github.com/BalaBharathiS1903/BootFete/commit/779c32d8feff4ca68d72a36dea7b5414b9cddce8). The local working branch `codex/agentix-otp` already had 74 modified tracked files and 24 untracked files. They included local UI, OTP, Docker, seeding, dependency and migration changes. No branch switch, pull, commit or push was performed.

The old Docker image reported latest available migration **13** against schema **23**, then failed Hibernate validation on `events.staff_coordinator_user_id`. V10 introduced the account link. V21 retired obsolete roles, dropped its foreign key and column and retained `staff_coordinator_name` as text. The checked-out source already implements Admin, Event Head (the team lead portal) and Student sign-in. No active staff login, entity relationship or route remained to remove. No changes to migrations, validation, controller contracts or roles were needed.

* Restored the previous BOOTFETE settings in ignored `backend/.env` after comparing administrator and database settings. The local Maven file uses port 8080, the existing MySQL app account, Redis, and Spring Mail with SMTP authentication and required STARTTLS on port 587. A private backup of the superseded local file is under `backend/.local-backups/`.
* Created the required ignored root `.env` from existing settings, supplying the missing admin inbox and selecting the existing `bfcheck16` project and overrides. The base Compose file contains no extra DB or mail service. Removed both unwanted standalone containers after backing up the two databases. No volume was removed. The retired DB has **18 registrations**, retained separately on volume `386d10ef8f8d1a22392108398732a81277723fef75518eec4db6e5ebfbd9e1e6` and in the private backup. No records were merged. The temporary mail catcher had no persistent mount.
* Updated `DataSeeder.java` so an absent nickname cannot trigger orphan deletion or overwrite an existing schedule. The published 11 slots apply to newly seeded schedules. The existing 15 rounds stay authoritative. Added a regression in `PrivateSeedTest.java` and an upload authorization and duplicate regression in `RoleAccessAndWorkflowTest.java`.
* Corrected `README.md` for local setup, Docker recovery and Apps Script properties. Renamed the untracked historical verification note to `docs/PORTAL_VERIFICATION.md` and removed its obsolete operational references. The festival acronym on the home page and its explanation in the note are branding, independent of the containers. The local branch name and ignored historical backups were preserved.
* No changes by this repair to dependency manifests, locks, Dockerfiles, Compose YAML, Nginx, frontend source or Flyway SQL. No application packages or services were added.

## Runtime inventory

| Component | Configuration and evidence |
| --- | --- |
| Local | Default Java 25.0.2. Used installed JDK 17 and Maven wrapper. Port 8080 had no listener initially. Verified java.exe PID 14652 on loopback 8080 and existing Vite on localhost 5173. Left the unrelated Windows MySQL80 service on 3306 alone. |
| mysql | MySQL 8.0.46, `bootfeet_db`, `bootfeet_app`, internal 3306, loopback 13316, volume `bfcheck16_mysql_data`. The application checks the database with SELECT 1. |
| redis | Redis 7, internal 6379, loopback 16386. Shared public caches. |
| backend-1, backend-2, backend-3 | Spring Boot 3.3.5, Java 17, prod profile, internal 8080. Spring Web, JPA, Security, Validation, JJWT, Mail, Redis cache, MySQL Connector/J, Flyway, POI, Google Auth and springdoc. H2 is test-only. |
| frontend | React 18, React Router, Axios, Vite, Tailwind, HeroUI and the existing isolated React 19 OTP bundle. Static resources served by Nginx. |
| nginx | Nginx 1.27, internal 80, loopback 18081. Least-connections proxy with three upstreams. Preserves /api paths. |

**Local deployment detail.** The existing overrides are `backend/target/bfcheck16/check.yml` and `backend/target/bfcheck16/integrations/local.yml`. A Maven clean would erase these files and the installed Newman runner. Preserve them before cleaning. The ignored local environment and private head CSV must stay out of Git. From the root, use `docker compose config --quiet`, `docker compose build backend-1 frontend` and `docker compose up -d --no-build`. All three replicas use one image tag. The local Java and Docker stacks share the same persistent data. Do not run synthetic writes against either.

## Verification

* Java 17 Maven offline package with RUN_BROWSER and RUN_POSTMAN enabled passed 36 of 37 tests, zero failures. The optional MySQL V9 guard requires an empty test schema and was skipped. H2 migration guard, V20 upgrade, event, registration and identity checks ran. The extra workflow test was added after packaging. Reran RoleAccessAndWorkflowTest with the CSV upload regression. All 17 passed, including preview, import, duplicate rejection and cross-event access denial. An asynchronous H2 users-table lock timeout occurred while recording a mocked OTP mail outcome (EmailService.java line 185). This can leave delivery status stale. It was absent from the initial full package run. The local Java log also recorded a Hikari scheduling delay during concurrent builds.
* Newman passed 37 assertions across 15 requests on the ephemeral Spring test server. The browser smoke test used mock SMTP, exercised team registration, validation, Admin and Event Head sign-in and dashboard navigation, and checked browser exceptions. A client disconnect appeared in the smoke-test server log, with no failed test.
* 12 Node and 2 Jest tests passed. ESLint, TypeScript and Vite production build succeeded. Playwright's expected bundled Chromium was absent. After switching to installed Chrome, all 7 experience tests passed. Browser checks on local Vite covered events, schedule, login and three protected redirects. The separate four-case portal suite expects an isolated stack on 18027 and a test inbox for its privileged cases. It was not run against the populated database.
* In Spring tests, Admin GET requests to `/api/admin/users`, `/api/admin/conflicts` and `/api/messages/admin/all` returned 200. Admin POST to `/api/admin/import/google-sheet` produced the expected 400 missing sheet ID. Event Head requests to all four returned 403. All four returned 401 without credentials locally. No replacement API was created.
* Existing tests covered event selection, duplicates, persistence, manual and website registration, event edits, users, role restrictions, messages, CSV import, conflicts, practice and live attempts, review, grading, submission and results. Backend checks verified two warnings then disqualification on the third violation. Admin and student logins in tests used test credentials. No live delivery test was attempted.
* Payment tracking was removed by V10. Prices remain on events and confirmation messages. No on-spot payment status or payment association exists to exercise.
* Apps Script ran locally with stubbed Google services for all eight fields, headers, repeat delivery ID, HTTP conflict and missing secret handling. Spring tests exercised webhook authorization, duplicate handling, preview, import, persistence and conflict counts. No live Google Form or Sheets import ran. The sheet ID and reader token were absent. Spring's mail connection check passed with the restored settings. No message was sent to verify delivery.
* Compose validation and both image builds passed after retrying a Maven Central connection refusal. Started frontend and backend-1, then backend-2 and backend-3, then refreshed Nginx without recreating MySQL or Redis. Each replica validated 23 migrations, initialized JPA, finished seeding and returned UP for application, database and Redis. Nginx configuration passed. Through port 18081, health, events and schedule returned 200, the four protected endpoints returned 401 anonymously, empty OTP verification returned 400 and a webhook without its secret returned 401. No schema or upstream errors appeared in the final 200-line log checks. Both local and Docker Chrome checks loaded events, schedule and login with the expected anonymous portal redirects and no recorded console or page errors. Authenticated API checks ran on the isolated Spring server, not on the persistent deployment.
* MySQL retained the same container ID and named volume. Before and after counts were 25 users, 8 events, 1 student, 1 registration and 15 rounds. SQL data rows for rounds, students and registrations matched the backup exactly. All eight event nicknames were initialized. No staff login column or index remains.

## Defensive checks

| Severity | Finding |
| --- | --- |
| High, resolved | The incompatible image stopped all three replicas. Startup could also remove saved rounds. The deployment and seed guard address these failures. |
| Medium, open | npm audit reported 18 moderate package findings in the frontend Jest, glob, minimatch and coverage dependency tree. No dependency changes were authorized. |
| Medium, open | Browser tokens reside in localStorage. The gateway uses HTTP on loopback and relies on external TLS for public deployment. Keep credentials, SQL backups and the private CSV confined to the local machine. |
| Low, open | npm audit reported one low finding for esbuild in the OTP bundle. The root lockfile had zero findings. |
| Informational | Checked role guards, JWT subject, active role and token version, admin identity, CORS origin, OTP lockouts, event ownership, parameter binding, upload handling and log configuration. Multipart limit is 5 MB. CSV and Excel imports parse application data. These checks do not constitute exhaustive security testing. |

CodeRabbit and Snyk commands were present. No remote CodeRabbit review was submitted. No Snyk token or local Snyk configuration was available. Semgrep, standalone SpotBugs, JaCoCo, Dependency-Check and Postman CLI were not on PATH. Used the existing local Newman, ESLint, Jest and Playwright installations. No complete Java advisory scan was performed.

## Evidence and Git inventory

Local evidence in ignored `backend/target/` includes `audit-suite.log`, `audit-roles.log`, `audit-chrome.log`, `portal-smoke.log`, `audit-local.log` and `audit-retry-build.log`. These files can contain private runtime details. Keep them local.

The final Git inventory includes pre-existing work and this new report. M means modified from HEAD. ?? means untracked. No tracked files were deleted. The repair-specific files are identified above. Git diff whitespace check passed.

```text
 M .gitignore
 M README.md
 M backend/src/main/java/com/bhc/bootfeet/config/CacheConfig.java
 M backend/src/main/java/com/bhc/bootfeet/config/DataSeeder.java
 M backend/src/main/java/com/bhc/bootfeet/config/SecurityConfig.java
 M backend/src/main/java/com/bhc/bootfeet/controller/AuthController.java
 M backend/src/main/java/com/bhc/bootfeet/controller/PublicEventController.java
 M backend/src/main/java/com/bhc/bootfeet/dto/EventDto.java
 M backend/src/main/java/com/bhc/bootfeet/entity/Event.java
 M backend/src/main/java/com/bhc/bootfeet/entity/EventInformation.java
 M backend/src/main/java/com/bhc/bootfeet/entity/RoundType.java
 M backend/src/main/java/com/bhc/bootfeet/entity/User.java
 M backend/src/main/java/com/bhc/bootfeet/repository/EventRepository.java
 M backend/src/main/java/com/bhc/bootfeet/service/AuthService.java
 M backend/src/main/java/com/bhc/bootfeet/service/CompetitionService.java
 M backend/src/main/java/com/bhc/bootfeet/service/EmailService.java
 M backend/src/main/java/com/bhc/bootfeet/service/EventScheduleService.java
 M backend/src/main/java/com/bhc/bootfeet/service/FormDeliveryService.java
 M backend/src/main/java/com/bhc/bootfeet/service/ImportService.java
 M backend/src/main/java/com/bhc/bootfeet/service/RegistrationValidationService.java
 M backend/src/main/resources/application.yml
 M backend/src/main/resources/event-sources.json
 M backend/src/test/java/com/bhc/bootfeet/PrivateSeedTest.java
 M backend/src/test/java/com/bhc/bootfeet/RegistrationValidationTest.java
 M backend/src/test/java/com/bhc/bootfeet/RoleAccessAndWorkflowTest.java
 M docker-compose.yml
 M docs/API_DOCUMENTATION.md
 M docs/ARCHITECTURE_AND_FLOWS.md
 M docs/BOOTFETE_HANDOFF.md
 M docs/DATABASE_SCHEMA.md
 M frontend/Dockerfile
 M frontend/eslint.config.js
 M frontend/index.html
 M frontend/package-lock.json
 M frontend/package.json
 M frontend/qa/experience.spec.js
 M frontend/qa/portal.spec.js
 M frontend/qa/smoke.mjs
 M frontend/src/api/client.js
 M frontend/src/api/client.test.js
 M frontend/src/components/admin/AdminLayout.jsx
 M frontend/src/components/common/Busy.jsx
 M frontend/src/components/common/PortalShell.jsx
 M frontend/src/components/common/Standings.jsx
 M frontend/src/components/landing/AboutSection.jsx
 M frontend/src/components/landing/CtaSection.jsx
 M frontend/src/components/landing/EventsSection.jsx
 M frontend/src/components/landing/HeroSection.jsx
 M frontend/src/components/landing/HighlightsSection.jsx
 M frontend/src/components/landing/ScheduleSection.jsx
 M frontend/src/data/eventConfig.js
 M frontend/src/pages/EventDetailPage.jsx
 M frontend/src/pages/EventsPage.jsx
 M frontend/src/pages/LandingPage.jsx
 M frontend/src/pages/RegisterPage.jsx
 M frontend/src/pages/SchedulePage.jsx
 M frontend/src/pages/StatusPage.jsx
 M frontend/src/pages/TeamLeadPage.jsx
 M frontend/src/pages/admin/AdminDashboardPage.jsx
 M frontend/src/pages/admin/AdminEventsPage.jsx
 M frontend/src/pages/admin/AdminParticipantsPage.jsx
 M frontend/src/pages/admin/HeadAccess.jsx
 M frontend/src/pages/auth/LoginPage.jsx
 M frontend/src/pages/eventlead/EventLeadDashboardPage.jsx
 M frontend/src/pages/eventlead/EventLeadQuestionsPage.jsx
 M frontend/src/pages/eventlead/EventLeadRegistrationsPage.jsx
 M frontend/src/pages/registrationAnswers.js
 M frontend/src/pages/student/studentRounds.test.js
 M frontend/src/pages/workflows.test.js
 M frontend/tsconfig.json
 M nginx/nginx.conf
 M package.json
 M postman/BOOTFETE.postman_collection.json
 M postman/README.md
?? backend/src/main/java/com/bhc/bootfeet/config/FestivalProgram.java
?? backend/src/main/java/com/bhc/bootfeet/service/OtpRateLimit.java
?? backend/src/main/resources/db/migration/V22__event_nicknames.sql
?? backend/src/main/resources/db/migration/V23__otp_limits.sql
?? backend/src/main/resources/festival.json
?? docs/PORTAL_VERIFICATION.md
?? frontend/Dockerfile.dockerignore
?? frontend/otp-ui/Login.jsx
?? frontend/otp-ui/login.d.ts
?? frontend/otp-ui/package-lock.json
?? frontend/otp-ui/package.json
?? frontend/public/assets/home/avatar1.webp
?? frontend/public/assets/home/avatar2.webp
?? frontend/public/assets/home/avatar3.webp
?? frontend/public/assets/home/logo.webp
?? frontend/public/assets/home/students-small.avif
?? frontend/public/assets/home/students-small.webp
?? frontend/public/assets/home/students.webp
?? frontend/src/components/landing/FestivalBackdrop.jsx
?? frontend/src/components/landing/FestivalEvents.jsx
?? frontend/src/components/landing/home.css
?? frontend/src/components/landing/homeData.js
?? frontend/src/pages/auth/login.css
?? package-lock.json
?? reports/BOOTFETE_2027_REPAIR.md
```
