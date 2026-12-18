# BOOTFETE 2027 handoff

This version retains the existing BOOTFETE design, crest, animations and eight event illustrations. See [six Mermaid diagrams](ARCHITECTURE_AND_FLOWS.md) and the [API guide](API_DOCUMENTATION.md). Earlier audit and test reports describe older releases.

## Configuration and startup

Use JDK 17, Node 20 or later, MySQL 8 and an SMTP account with STARTTLS. Use Redis for multiple replicas. The single-instance development cache can use `CACHE_TYPE=simple`.

1. From the project root, install the frontend and create a private development configuration if missing.

```powershell
npm ci --prefix frontend
if (!(Test-Path backend/.env)) { Copy-Item .env.example backend/.env }
```

2. Edit `backend/.env` locally. The Maven wrapper loads it as Java properties. Use unquoted values. Keep credentials out of Git. Supply the following settings from [.env.example](../.env.example).

| Setting | Use |
| --- | --- |
| `HEAD_SEED_PATH=heads.private.csv` | New application setting. Relative to the backend working directory. CSV header is `name,email,event,number,phone`. The supplied six-row file is ignored by Git and excluded from the Docker build context. |
| `ADMIN_DEFAULT_USERNAME`, `ADMIN_EMAIL` | The single Admin is seeded by email. The requested address is in the ignored local `backend/.env`. Set the same value in the Docker environment. Changing this setting transfers administrative access on restart, revokes previous sessions and replaces the previous admin mailbox. An address already owned by a different role stops startup. |
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | MySQL schema and application account. Keep `MYSQL_ROOT_PASSWORD` confined to Docker database setup. |
| `JWT_SECRET`, `JWT_EXPIRATION_MS` | Shared signing key and expiry. Use at least 32 random bytes for a new key. |
| `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `FRONTEND_URL` | Required for delivered OTPs, invitations and links. For local development use `http://localhost:5173` as the frontend origin. |
| `CACHE_TYPE`, `REDIS_HOST`, `REDIS_PORT`, `REDIS_PASSWORD` | Cache configuration. Size `HIKARI_MAX_POOL` per replica within the database connection limit. |
| `GOOGLE_FORM_SECRET`, `GOOGLE_SHEET_ID`, `GOOGLE_SHEETS_ACCESS_TOKEN`, `GOOGLE_SHEET_RANGE` | Configure the Apps Script webhook or optional Sheets import. See the [integration setup](../README.md#google-form-integration-setup). |

The application no longer uses `ADMIN_DEFAULT_PASSWORD`, `ADMIN_FORCE_PASSWORD_CHANGE` or `SEED_STAFF_PASSWORD`. SMTP and database credentials are separate from user authentication.

3. Back up an existing database. Run a single backend instance first for migrations and seeding. Start in the project root.

```powershell
Set-Location backend
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-17'
.\mvnw.cmd spring-boot:run
```

Flyway runs automatically. V18 adds OTP state, makes the old login hash optional and revokes old sessions. V19 adds archive flags and queue indexes. V20 supports team archival. V21 replaces the old review flow and introduces the three roles ADMIN, EVENT_HEAD and STUDENT. It drops the obsolete committee tables and user assignments, anonymizes retired accounts without breaking historical references, normalizes legacy audit labels, invalidates earlier sessions and returns outstanding reviews to PENDING. It adds the coordinator text, default price and retest request fields. Back up the database and rehearse V21 on a copy first. For rollback, restore the backup together with the earlier app version. Keep existing migrations unchanged. The legacy schema guard may stop an unsafe upgrade. Investigate that condition before migrating.

Startup loads the event data and private CSV. New head accounts use the first name in lowercase plus `_2027`. Collisions append the last three registration digits and, if still necessary, a sequence. The seed reuses accounts by email without overwriting manually edited events, active assignments or unrelated roles. Review existing assignments after upgrades. Missing private data leaves accounts unassigned. On another machine supply the file privately. Docker Compose mounts `backend/heads.private.csv` read-only at `/run/bootfete/heads.csv` and uses a separate root `.env`. A header-only file permits startup without personal data.

4. In another terminal from the project root run `npm --prefix frontend run dev`. Open [events](http://localhost:5173/events) or [admin login](http://localhost:5173/admin/login). The API defaults to port 8080. For Docker, configure the root environment, check `docker compose config --quiet` and launch with `docker compose up --build -d`.

## Operational checks

- **Users & Roles** manages event head accounts and assignments. The coordinator is a text field on each event. Anyone who manages a registration must be the assigned Event Head or Admin. Students can edit or cancel their own pending entry.
- **Event Head Access → Edit** lets Admin assign an available head or create and assign one for Connection or AI Event. A pending head cannot sign in until assigned an account. The unchanged `/event-lead` route requires EVENT_HEAD. This dashboard includes registration approval and rejection, teams, attendance, messaging, test results and retest requests.
- Each successful registration submission sends Admin one summary of its entries. An Event Head approval immediately confirms the registration and emails each participant their User ID, price and schedule. Admin can override with a reason. Reinstating a released entry checks eligibility and availability again. Failed deliveries trigger a separate admin email without the original content or OTP. An alert failure is recorded without recursive alerts.
- In **Event Head Access** check six confirmed rows and two pending rows for Connection and AI Event. Select **Send login mail** or **Send to all** when the recipients are ready. Startup does not send invitations. Check the last-sent time, Retry and audit outcome. Invitations last ten minutes. Signing in with **Resend OTP** issues a five-minute code after the 60-second cooldown. Five wrong submissions invalidate it.
- In **Events** check round venues and edit the coordinator name, assigned head, price, category and rules. The default ₹150 is display only. There is no collection or payment workflow. Debugging has no supplied rules. AI staffing remains unconfirmed. The inherited date is 20 January 2027. Debugging and Web Design share CS Lab 4 at 10:30–12:00. The inherited 50-minute finals for Personality and Connection are shorter than the supplied 60- and 70-minute programs. Resolve these schedule conflicts before publication. Existing event edits are preserved on restart.
- Register through the website, Event Head desk and a test Forms submission. Select overlapping rounds and try a third event. Confirm rejection even through the API. Verify team links from receipts, masked phone numbers, pending edits, cross-event denials, cancellation, directory changes and audit entries. Confirm a team and inspect the individual confirmation messages.
- Run both test modes. Check fullscreen exit and two further distinct violations, the warning count, preserved answers, blocked restart and timeline. As the Event Head, request a retest with a reason. Check the admin inbox and the review queue. As Admin, approve one replacement, retry approval to check duplicate prevention, and reject a different request. For a closed sitting use reassignment to an eligible session. Browser shortcut interception and developer-tools detection are best effort.
- Test slow and failed requests. The overlay should clear and the page should display an error. Check roster pagination and a filtered Excel export. Some directories and event-specific views still load full lists. Validate capacity and SQL query counts under representative load before deployment.

## Verification on 18 December 2026

| Check | Result |
| --- | --- |
| Java 17 Maven package including Flyway, H2, browser and Postman integrations | 28 passed, zero failures, one opt-in MySQL legacy guard test skipped |
| Node tests and Jest | 11 and 2 passed |
| Vite production build, ESLint, TypeScript | Passed |
| Newman integration | 15 requests, 37 assertions passed |
| Head invitation and seeding | Six confirmed and two pending after repeated seeding. A simulated transient SMTP failure retried once, then the code authenticated an Event Head. Tests verified the admin inbox for delivery failures, registration summaries and retest requests. No external email was sent. |
| Headless Chrome | Both Admin and Event Head OTP sign-in passed. The run covered 390/768/1440 px layouts, pricing, conflicts, coordinator text, Connection assignment form, user/student directories, roster, results and retest views. A request disconnected while navigating between pages. All browser assertions passed. |
| Docker Compose model | Validated using temporary environment values. Configure ADMIN_EMAIL, DB_PASSWORD, MYSQL_ROOT_PASSWORD and JWT_SECRET in the Compose environment. No services were deployed. |

A migration rehearsal upgraded a populated V20 H2 schema and verified the three roles, retired account, default price, coordinator name and preserved pending work. Both safe override and scheduling conflict cases passed.

No live database migration, real SMTP delivery, external Sheets sync, load test or full MySQL and Mailpit browser suite was run. The standalone Playwright suite passed a JavaScript syntax check. Environment and setup instructions follow.

## Reproduce checks

From the root, with frontend dependencies installed, run the following PowerShell commands. The default backend tests use H2 in MySQL compatibility mode and mocked mail. Use the optional variables for the browser and Newman integration suites. These commands assume Chrome at the path shown and a populated Maven cache for offline builds. Omit `-o` on an initial dependency download.

```powershell
npm --prefix frontend test
npm --prefix frontend run jest
npm --prefix frontend run lint
npm --prefix frontend run typecheck
npm --prefix frontend run build
npm install --prefix backend/target/postman-runner --no-save --ignore-scripts --no-audit --no-fund newman@6
Set-Location backend
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-17'
$env:RUN_POSTMAN = 'true'
$env:RUN_BROWSER = 'true'
$env:CHROMIUM_PATH = 'C:\Program Files\Google\Chrome\Application\chrome.exe'
.\mvnw.cmd -o package
```

Chrome smoke checks use a temporary Spring server, a mock inbox and Vite on 5187. The separate `npm --prefix frontend run e2e` suite requires a disposable backend on 18027, a seeded admin named admin, `ADMIN_EMAIL`, and SMTP routed to a loopback Mailpit with its API on 8025. Never run that suite against production.

## Cleanup pending approval

No cleanup files or data were deleted. The old password routes are disconnected. No active payment handler or page was found. Historical migration files preserve the upgrade sequence. The scan found references for every frontend runtime dependency. No package removal is proposed. Test fixtures are profile-gated.

| File, route or data | Why it looks unused | Risk if removed |
| --- | --- | --- |
| `frontend/src/pages/auth/ChangePasswordPage.jsx` | Unrouted legacy form, excluded from type checking | Low. Update the exclusion at the same time |
| `backend/src/main/java/com/bhc/bootfeet/dto/ChangePasswordRequest.java` | No active controller accepts it | Low. Verify compilation and API inventory |
| `frontend/src/components/common/StatusBadge.jsx` | Importers use the shared UI badge directly | Low. Check any downstream imports |
| `frontend/src/components/landing/ReviewsSection.jsx` | Landing page has no import | Low. Could be reserved for testimonials |
| `frontend/public/assets/bhc-logo.webp` | No application reference found | Medium. External direct links might exist |
| `backend/src/main/resources/application-test.yml` | Maven excludes this copy. Tests use the test resources copy | Medium. Check IDE launch settings |
| `reports/debug/` | Historical diagnostics outside the running application | Medium. May be useful audit evidence |
| `users.password_hash`, `must_change_password`, `otp_consumed` | Retained compatibility fields unused by OTP sign-in | High. Review retention and rollback needs before a separate migration |

## Changed files

Paths are relative to the project root. The two lists compare this patch with the previous build and the cumulative implementation with the initial workspace. Build products, transient test logs and unrelated existing edits are excluded. The local backend environment file and head seed are ignored by Git.

### Role and price update

96 added or modified files and 9 removed files.

<details>
<summary>Show file list</summary>

- `.env.example`
- `README.md`
- `backend/.env`
- `backend/src/main/java/com/bhc/bootfeet/config/CacheConfig.java`
- `backend/src/main/java/com/bhc/bootfeet/config/DataSeeder.java`
- `backend/src/main/java/com/bhc/bootfeet/config/SecurityConfig.java`
- `backend/src/main/java/com/bhc/bootfeet/controller/AdminDirectoryController.java`
- `backend/src/main/java/com/bhc/bootfeet/controller/AdminRegistrationController.java`
- `backend/src/main/java/com/bhc/bootfeet/controller/AdminUserController.java`
- `backend/src/main/java/com/bhc/bootfeet/controller/EventLeadController.java`
- `backend/src/main/java/com/bhc/bootfeet/controller/HeadAccessController.java`
- `backend/src/main/java/com/bhc/bootfeet/controller/RecordController.java`
- `backend/src/main/java/com/bhc/bootfeet/dto/AdminDashboardDto.java`
- `backend/src/main/java/com/bhc/bootfeet/dto/EventDto.java`
- `backend/src/main/java/com/bhc/bootfeet/dto/RegistrationDto.java`
- `backend/src/main/java/com/bhc/bootfeet/dto/UserManagementDto.java`
- `backend/src/main/java/com/bhc/bootfeet/dto/WorkflowDto.java`
- `backend/src/main/java/com/bhc/bootfeet/entity/Attempt.java`
- `backend/src/main/java/com/bhc/bootfeet/entity/Event.java`
- `backend/src/main/java/com/bhc/bootfeet/entity/EventInformation.java`
- `backend/src/main/java/com/bhc/bootfeet/entity/RecipientScope.java`
- `backend/src/main/java/com/bhc/bootfeet/entity/Registration.java`
- `backend/src/main/java/com/bhc/bootfeet/entity/RegistrationStatus.java`
- `backend/src/main/java/com/bhc/bootfeet/entity/RoleName.java`
- `backend/src/main/java/com/bhc/bootfeet/entity/User.java`
- `backend/src/main/java/com/bhc/bootfeet/repository/AttemptRepository.java`
- `backend/src/main/java/com/bhc/bootfeet/repository/EventRepository.java`
- `backend/src/main/java/com/bhc/bootfeet/security/EventAccessGuard.java`
- `backend/src/main/java/com/bhc/bootfeet/security/JwtAuthFilter.java`
- `backend/src/main/java/com/bhc/bootfeet/service/ApprovalService.java`
- `backend/src/main/java/com/bhc/bootfeet/service/AuthService.java`
- `backend/src/main/java/com/bhc/bootfeet/service/CompetitionService.java`
- `backend/src/main/java/com/bhc/bootfeet/service/EmailService.java`
- `backend/src/main/java/com/bhc/bootfeet/service/EventScheduleService.java`
- `backend/src/main/java/com/bhc/bootfeet/service/ExamService.java`
- `backend/src/main/java/com/bhc/bootfeet/service/MessagingService.java`
- `backend/src/main/java/com/bhc/bootfeet/service/QuestionBankService.java`
- `backend/src/main/java/com/bhc/bootfeet/service/RegistrationService.java`
- `backend/src/main/java/com/bhc/bootfeet/service/RegistrationValidationService.java`
- `backend/src/main/java/com/bhc/bootfeet/service/RegistrationViewMapper.java`
- `backend/src/main/java/com/bhc/bootfeet/service/UserManagementService.java`
- `backend/src/main/resources/application-test.yml`
- `backend/src/main/resources/application.yml`
- `backend/src/main/resources/db/migration/V21__event_head_workflow.sql`
- `backend/src/main/resources/event-sources.json`
- `backend/src/test/java/com/bhc/bootfeet/LegacyMigrationGuardTest.java`
- `backend/src/test/java/com/bhc/bootfeet/PrivateSeedTest.java`
- `backend/src/test/java/com/bhc/bootfeet/RegistrationValidationTest.java`
- `backend/src/test/java/com/bhc/bootfeet/RoleAccessAndWorkflowTest.java`
- `backend/src/test/resources/application-test.yml`
- `docker-compose.yml`
- `docs/API_DOCUMENTATION.md`
- `docs/API_ENDPOINT_INVENTORY.md`
- `docs/ARCHITECTURE_AND_FLOWS.md`
- `docs/BOOTFETE_HANDOFF.md`
- `docs/DATABASE_SCHEMA.md`
- `frontend/qa/portal.spec.js`
- `frontend/qa/smoke.mjs`
- `frontend/src/App.jsx`
- `frontend/src/api/client.js`
- `frontend/src/api/client.test.js`
- `frontend/src/components/admin/AdminLayout.jsx`
- `frontend/src/components/common/EventMessagesPanel.jsx`
- `frontend/src/components/common/MessageThreadModal.jsx`
- `frontend/src/components/common/Navbar.jsx`
- `frontend/src/components/landing/AboutSection.jsx`
- `frontend/src/components/landing/CtaSection.jsx`
- `frontend/src/components/landing/EventsSection.jsx`
- `frontend/src/components/landing/HeroSection.jsx`
- `frontend/src/components/landing/HighlightsSection.jsx`
- `frontend/src/components/landing/ReviewsSection.jsx`
- `frontend/src/components/landing/SponsorsSection.jsx`
- `frontend/src/components/role/EventLeadLayout.jsx`
- `frontend/src/components/ui/Badge.jsx`
- `frontend/src/components/ui/StateViews.jsx`
- `frontend/src/data/eventConfig.js`
- `frontend/src/pages/EventDetailPage.jsx`
- `frontend/src/pages/EventsPage.jsx`
- `frontend/src/pages/RegisterPage.jsx`
- `frontend/src/pages/SchedulePage.jsx`
- `frontend/src/pages/StatusPage.jsx`
- `frontend/src/pages/TeamLeadPage.jsx`
- `frontend/src/pages/admin/AdminAuditLogsPage.jsx`
- `frontend/src/pages/admin/AdminDashboardPage.jsx`
- `frontend/src/pages/admin/AdminEventsPage.jsx`
- `frontend/src/pages/admin/AdminParticipantsPage.jsx`
- `frontend/src/pages/admin/AdminUsersPage.jsx`
- `frontend/src/pages/admin/Directory.jsx`
- `frontend/src/pages/admin/HeadAccess.jsx`
- `frontend/src/pages/admin/Retests.jsx`
- `frontend/src/pages/auth/LoginPage.jsx`
- `frontend/src/pages/eventlead/EventLeadDashboardPage.jsx`
- `frontend/src/pages/eventlead/EventLeadMessagesPage.jsx`
- `frontend/src/pages/eventlead/EventLeadRegistrationsPage.jsx`
- `frontend/src/pages/eventlead/HeadResults.jsx`
- `frontend/src/pages/student/StudentDashboardPage.jsx`

Removed for the simplified roles

- `backend/src/main/java/com/bhc/bootfeet/controller/CoordinatorController.java`
- `backend/src/main/java/com/bhc/bootfeet/entity/Committee.java`
- `backend/src/main/java/com/bhc/bootfeet/repository/CommitteeRepository.java`
- `frontend/src/components/role/CoordinatorLayout.jsx`
- `frontend/src/pages/CommitteePage.jsx`
- `frontend/src/pages/coordinator/CoordinatorApprovalsPage.jsx`
- `frontend/src/pages/coordinator/CoordinatorConflictsPage.jsx`
- `frontend/src/pages/coordinator/CoordinatorDashboardPage.jsx`
- `frontend/src/pages/coordinator/CoordinatorMessagesPage.jsx`

</details>

### Full implementation

145 added or modified files and 8 removed files.

<details>
<summary>Show file list</summary>

- `.env.example`
- `.gitignore`
- `README.md`
- `backend/.dockerignore`
- `backend/.env`
- `backend/heads.private.csv`
- `backend/pom.xml`
- `backend/src/main/java/com/bhc/bootfeet/config/CacheConfig.java`
- `backend/src/main/java/com/bhc/bootfeet/config/DataSeeder.java`
- `backend/src/main/java/com/bhc/bootfeet/config/SecurityConfig.java`
- `backend/src/main/java/com/bhc/bootfeet/controller/AdminDirectoryController.java`
- `backend/src/main/java/com/bhc/bootfeet/controller/AdminEventController.java`
- `backend/src/main/java/com/bhc/bootfeet/controller/AdminQuestionBankController.java`
- `backend/src/main/java/com/bhc/bootfeet/controller/AdminRegistrationController.java`
- `backend/src/main/java/com/bhc/bootfeet/controller/AdminTestController.java`
- `backend/src/main/java/com/bhc/bootfeet/controller/AdminUserController.java`
- `backend/src/main/java/com/bhc/bootfeet/controller/AuthController.java`
- `backend/src/main/java/com/bhc/bootfeet/controller/EventLeadController.java`
- `backend/src/main/java/com/bhc/bootfeet/controller/EventLeadQuestionController.java`
- `backend/src/main/java/com/bhc/bootfeet/controller/HeadAccessController.java`
- `backend/src/main/java/com/bhc/bootfeet/controller/RecordController.java`
- `backend/src/main/java/com/bhc/bootfeet/dto/AdminDashboardDto.java`
- `backend/src/main/java/com/bhc/bootfeet/dto/EventDto.java`
- `backend/src/main/java/com/bhc/bootfeet/dto/ExamDto.java`
- `backend/src/main/java/com/bhc/bootfeet/dto/LoginRequest.java`
- `backend/src/main/java/com/bhc/bootfeet/dto/LoginResponse.java`
- `backend/src/main/java/com/bhc/bootfeet/dto/RegistrationDto.java`
- `backend/src/main/java/com/bhc/bootfeet/dto/UserManagementDto.java`
- `backend/src/main/java/com/bhc/bootfeet/dto/WorkflowDto.java`
- `backend/src/main/java/com/bhc/bootfeet/entity/Attempt.java`
- `backend/src/main/java/com/bhc/bootfeet/entity/Event.java`
- `backend/src/main/java/com/bhc/bootfeet/entity/EventInformation.java`
- `backend/src/main/java/com/bhc/bootfeet/entity/ExamTest.java`
- `backend/src/main/java/com/bhc/bootfeet/entity/Message.java`
- `backend/src/main/java/com/bhc/bootfeet/entity/RecipientScope.java`
- `backend/src/main/java/com/bhc/bootfeet/entity/Registration.java`
- `backend/src/main/java/com/bhc/bootfeet/entity/RegistrationStatus.java`
- `backend/src/main/java/com/bhc/bootfeet/entity/RoleName.java`
- `backend/src/main/java/com/bhc/bootfeet/entity/Student.java`
- `backend/src/main/java/com/bhc/bootfeet/entity/Team.java`
- `backend/src/main/java/com/bhc/bootfeet/entity/User.java`
- `backend/src/main/java/com/bhc/bootfeet/repository/AnswerRepository.java`
- `backend/src/main/java/com/bhc/bootfeet/repository/AttemptDecisionRepository.java`
- `backend/src/main/java/com/bhc/bootfeet/repository/AttemptRepository.java`
- `backend/src/main/java/com/bhc/bootfeet/repository/EventRepository.java`
- `backend/src/main/java/com/bhc/bootfeet/repository/QuestionRepository.java`
- `backend/src/main/java/com/bhc/bootfeet/repository/RegistrationRepository.java`
- `backend/src/main/java/com/bhc/bootfeet/repository/StudentEventRepository.java`
- `backend/src/main/java/com/bhc/bootfeet/repository/StudentRepository.java`
- `backend/src/main/java/com/bhc/bootfeet/repository/TeamRepository.java`
- `backend/src/main/java/com/bhc/bootfeet/repository/TestQuestionRepository.java`
- `backend/src/main/java/com/bhc/bootfeet/repository/UserRepository.java`
- `backend/src/main/java/com/bhc/bootfeet/repository/ViolationRepository.java`
- `backend/src/main/java/com/bhc/bootfeet/security/EventAccessGuard.java`
- `backend/src/main/java/com/bhc/bootfeet/security/JwtAuthFilter.java`
- `backend/src/main/java/com/bhc/bootfeet/service/ApprovalService.java`
- `backend/src/main/java/com/bhc/bootfeet/service/AuthService.java`
- `backend/src/main/java/com/bhc/bootfeet/service/CompetitionService.java`
- `backend/src/main/java/com/bhc/bootfeet/service/EmailService.java`
- `backend/src/main/java/com/bhc/bootfeet/service/EventScheduleService.java`
- `backend/src/main/java/com/bhc/bootfeet/service/ExamService.java`
- `backend/src/main/java/com/bhc/bootfeet/service/ExcelExportService.java`
- `backend/src/main/java/com/bhc/bootfeet/service/MessagingService.java`
- `backend/src/main/java/com/bhc/bootfeet/service/QuestionBankService.java`
- `backend/src/main/java/com/bhc/bootfeet/service/RegistrationService.java`
- `backend/src/main/java/com/bhc/bootfeet/service/RegistrationValidationService.java`
- `backend/src/main/java/com/bhc/bootfeet/service/RegistrationViewMapper.java`
- `backend/src/main/java/com/bhc/bootfeet/service/UserIds.java`
- `backend/src/main/java/com/bhc/bootfeet/service/UserManagementService.java`
- `backend/src/main/resources/application-prod.yml`
- `backend/src/main/resources/application-test.yml`
- `backend/src/main/resources/application.yml`
- `backend/src/main/resources/db/migration/V18__email_access.sql`
- `backend/src/main/resources/db/migration/V19__portal_records.sql`
- `backend/src/main/resources/db/migration/V20__archive_teams.sql`
- `backend/src/main/resources/db/migration/V21__event_head_workflow.sql`
- `backend/src/main/resources/event-sources.json`
- `backend/src/test/java/com/bhc/bootfeet/LegacyMigrationGuardTest.java`
- `backend/src/test/java/com/bhc/bootfeet/PrivateSeedTest.java`
- `backend/src/test/java/com/bhc/bootfeet/RegistrationValidationTest.java`
- `backend/src/test/java/com/bhc/bootfeet/RoleAccessAndWorkflowTest.java`
- `backend/src/test/resources/application-test.yml`
- `docker-compose.yml`
- `docs/API_DOCUMENTATION.md`
- `docs/API_ENDPOINT_INVENTORY.md`
- `docs/ARCHITECTURE_AND_FLOWS.md`
- `docs/BOOTFETE_HANDOFF.md`
- `docs/DATABASE_SCHEMA.md`
- `frontend/qa/portal.spec.js`
- `frontend/qa/smoke.mjs`
- `frontend/src/App.jsx`
- `frontend/src/api/client.js`
- `frontend/src/api/client.test.js`
- `frontend/src/components/admin/AdminLayout.jsx`
- `frontend/src/components/admin/ProtectedRoute.jsx`
- `frontend/src/components/admin/ProtectedRoute.test.js`
- `frontend/src/components/common/Busy.jsx`
- `frontend/src/components/common/EventMessagesPanel.jsx`
- `frontend/src/components/common/MessageThreadModal.jsx`
- `frontend/src/components/common/Navbar.jsx`
- `frontend/src/components/common/RecordActions.jsx`
- `frontend/src/components/landing/AboutSection.jsx`
- `frontend/src/components/landing/CtaSection.jsx`
- `frontend/src/components/landing/EventsSection.jsx`
- `frontend/src/components/landing/HeroSection.jsx`
- `frontend/src/components/landing/HighlightsSection.jsx`
- `frontend/src/components/landing/ReviewsSection.jsx`
- `frontend/src/components/landing/SponsorsSection.jsx`
- `frontend/src/components/role/EventLeadLayout.jsx`
- `frontend/src/components/ui/Badge.jsx`
- `frontend/src/components/ui/StateViews.jsx`
- `frontend/src/data/eventConfig.js`
- `frontend/src/pages/EventDetailPage.jsx`
- `frontend/src/pages/EventsPage.jsx`
- `frontend/src/pages/RegisterPage.jsx`
- `frontend/src/pages/SchedulePage.jsx`
- `frontend/src/pages/StatusPage.jsx`
- `frontend/src/pages/TeamLeadPage.jsx`
- `frontend/src/pages/admin/AdminAuditLogsPage.jsx`
- `frontend/src/pages/admin/AdminDashboardPage.jsx`
- `frontend/src/pages/admin/AdminEventsPage.jsx`
- `frontend/src/pages/admin/AdminParticipantsPage.jsx`
- `frontend/src/pages/admin/AdminTestsPage.jsx`
- `frontend/src/pages/admin/AdminUsersPage.jsx`
- `frontend/src/pages/admin/Directory.jsx`
- `frontend/src/pages/admin/EventOperationsPage.jsx`
- `frontend/src/pages/admin/HeadAccess.jsx`
- `frontend/src/pages/admin/Retests.jsx`
- `frontend/src/pages/admin/examRequest.js`
- `frontend/src/pages/auth/AdminLoginPage.jsx`
- `frontend/src/pages/auth/LoginPage.jsx`
- `frontend/src/pages/eventlead/EventLeadDashboardPage.jsx`
- `frontend/src/pages/eventlead/EventLeadMessagesPage.jsx`
- `frontend/src/pages/eventlead/EventLeadQuestionsPage.jsx`
- `frontend/src/pages/eventlead/EventLeadRegistrationsPage.jsx`
- `frontend/src/pages/eventlead/HeadResults.jsx`
- `frontend/src/pages/registrationAnswers.js`
- `frontend/src/pages/student/StudentDashboardPage.jsx`
- `frontend/src/pages/student/StudentExamPage.jsx`
- `frontend/src/pages/workflows.test.js`
- `frontend/tsconfig.json`
- `nginx/nginx.conf`
- `postman/BOOTFETE.postman_collection.json`
- `postman/README.md`
- `postman/run.cjs`

Removed for the simplified roles

- `backend/src/main/java/com/bhc/bootfeet/controller/CoordinatorController.java`
- `backend/src/main/java/com/bhc/bootfeet/entity/Committee.java`
- `backend/src/main/java/com/bhc/bootfeet/repository/CommitteeRepository.java`
- `frontend/src/components/role/CoordinatorLayout.jsx`
- `frontend/src/pages/coordinator/CoordinatorApprovalsPage.jsx`
- `frontend/src/pages/coordinator/CoordinatorConflictsPage.jsx`
- `frontend/src/pages/coordinator/CoordinatorDashboardPage.jsx`
- `frontend/src/pages/coordinator/CoordinatorMessagesPage.jsx`

</details>
