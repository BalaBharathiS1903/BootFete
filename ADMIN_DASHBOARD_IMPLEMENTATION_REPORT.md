# BOOTFETE 2027 admin implementation report

## 1. Project Inspection

The GitHub connector identified `main` as the default branch and returned an identical comparison with local HEAD `779c32d8feff4ca68d72a36dea7b5414b9cddce8`. The active branch was `codex/agentix-otp` with 74 modified tracked files plus untracked work before implementation. I edited the working tree in place without switching branches, resetting, staging, committing or pushing.

The application uses React 18, Router, Axios, Vite, Tailwind, Lucide, HeroUI and the existing isolated OTP bundle. The original AdminLayout passed flat navigation into PortalShell. The overview combined registration counters with email broadcasts. Student profiles and per-event registration decisions were separate. Audit and messaging shared a page. The API uses Java 17, Spring Boot 3.3.5, JWT, Spring Security, JPA, Flyway, MySQL, Redis and Spring Mail. Three API replicas run behind Nginx. See [API documentation](docs/API_DOCUMENTATION.md) and the verified contracts in section 3.

The initial plan was to confirm the schema and routes first, extend only existing data reads, protect attendance updates, isolate admin styling, then exercise the React and Spring workflows on the test profile before checking the running stack.

## 2. UI Redesign

The existing admin routes now share a white workspace, fixed navy navigation grouped by task, a teal current-page indicator, administrator identity, browser notification preferences when configured, sign-out and a keyboard-accessible mobile menu. The dashboard contains no charts. The first four values count non-archived teams, non-archived student profiles, events and confirmed student-event check-ins. A participant attending two events contributes two check-ins. The last three cards explicitly show unavailable values.

- Recent registrations show up to five entries, including individual entries. Pending actions link to pending registrations, open form conflicts and venue warnings. Recent activities show action, recorded role, user ID when available and time.
- Teams supports search, filtering by event, paging and roster detail. Participants retains profile edits, archival, status filtering, event history, test history and CSV export. Register number is the participant identifier. Shift and payment status have no backing fields.
- Event Registrations retains imports, manual registration, overrides, messages, confirmation and finalist controls. Manage Events and Event Schedule use the same records and round details. The event editor retains publication, venue and coordinator controls.
- The fee is ₹150 once per participating member across all selected events. The registration interface retains its layout. Public copy and email no longer imply charges per event. The existing numeric price input is read-only and the API rejects supplied amounts other than 150. No historical rows were bulk rewritten.
- Attendance verifies the registration roster, supports search and check-in reversal, and links to attendance actions among the latest 100 audit entries. It still applies to the whole confirmed registration.
- Result Management retains form editing, score entry, place assignment and completion. Leaderboard uses only completed events, with the original per-round rankings, winner places and published test results. No points are combined across events.
- Announcements reuses the email form. Messages and Activity Logs load independently. Reports reuses the registration workbook, printable roster with attendance and existing per-event result print controls. Users, roles, head access, tests, retests, conflict resolution and API documentation remain available.

## 3. API Integration

All paths below start with `/api`. The admin UI uses the existing ADMIN route guard. Spring checks ADMIN under `/admin/**` except login. Global message audit has a method-level ADMIN check. Shared message and record routes use the authenticated actor and event access checks.

| Screen | Existing contract and data source |
| --- | --- |
| Overview | GET admin/dashboard → AdminDashboardDto, extended with counts and RecentRegistration, plus GET admin/audit-logs → AuditLog[] |
| Teams | GET admin/registrations?view=teams → TeamRow[] with TeamEvent[], an additional read representation for complete rosters without email, phone or access tokens. The default paged response is unchanged. |
| Participants | GET admin/students → StudentView[] with additive Participation[] from student_event. PUT uses ParticipantUpdateRequest. DELETE archives the profile. |
| Registration, reports | GET admin/registrations with query, status, eventId, source, page and size → RegistrationView[]. POST RegisterRequest → RegisterBatchResponse. PATCH confirm, override and qualify use existing workflow requests. GET registrations/export returns XLSX. |
| Conflicts and imports | GET admin/conflicts → ConflictView[], POST resolve with ResolveConflictRequest, POST admin/import/csv or google-sheet with dryRun → import summary |
| Events and schedule | GET/POST admin/events, PUT/DELETE admin/events/{id}, PATCH toggle. SaveEventRequest → EventSaveResult or EventView. GET venue-warnings and venue CRUD use VenueConflictWarning and VenueDto. |
| Attendance | GET confirmed registrations, PATCH admin/registrations/{id}/check-in with CheckInRequest → RegistrationView. Search now also matches team codes and member names or register numbers. |
| Results, leaderboard, forms | GET admin/events/{id}/standings → Overview. PUT entries/{registrationId} with Scores and POST complete retain versioning and event locks. Staff standings add team codes. GET/PUT form and GET form/responses retain the existing question and answer models. |
| Communication | GET admin/email/status, POST admin/email/broadcast with BroadcastEmailRequest → delivery counts. GET messages/admin/all, messages/event/{id}, messages/registration/{id}, POST messages with SendMessageRequest → MessageView. |
| Settings and other operations | GET admin/users, admin/head-access, admin/audit-logs and overrides. Existing UserManagementDto, head assignments, audit records, tests, question banks, retests and OpenAPI routes are retained. |

The four reported missing resources all have controllers in this checkout. The previous repair record documents an obsolete image with only V13 migrations. There was no missing mapping to duplicate. Spring tests check authorized GETs for users, conflicts and global messages, a controlled 400 for an unconfigured Google Sheet, 403 for Event Head requests, and invalid-token rejection. No successful live Sheets call is claimed.

## 4. Database

No migration, entity, volume or previous migration checksum was changed. V10 introduced the coordinator relationship, V21 removed its foreign key and column and preserved coordinator display text. No Staff Coordinator login survives in the role enum or active routing. A second DROP would fail on this installation. The deployed MySQL 8.0.46 schema reported successful versions 21–23, no failed migrations, only staff_coordinator_name, no obsolete foreign key or staff index, and a unique uk_student_event index. Before refresh the database contained eight events, one registration and zero teams.

Attendance uses the existing transactional event and registration locks. Repeated state changes now fail with 409 before updating timestamps or writing audit records. Inconsistent or missing membership also fails. No new attendance table is needed. Spring tests apply Flyway migrations and validate the mapped schema.

## 5. Docker

The existing bfcheck16 project uses local overrides under backend/target. Do not use Maven clean while these local files and the Newman runner are stored there. Neither unwanted Agentix container was installed and neither is referenced by the active configuration. No database or mail service was added. No Docker volume was removed. The public festival acronym is unrelated to Docker.

Compose configuration passed. Both images built, and Compose started the existing stack with the shared API image. All three logs show 23 validated migrations, current schema V23, initialized JPA and a completed Spring startup. MySQL and Redis remained healthy, Redis returned PONG, and the post-start event, team and registration counts matched the pre-start counts. Nginx configuration validation passed. After the final frontend refresh, Chrome loaded the deployed bundle through http://127.0.0.1:18081. At 360 pixels /admin/teams redirected to /admin/login, and /events, /register and /status loaded without page exceptions or horizontal overflow. The current fee wording rendered. Nginx returned 200 on public health and events, and 401 without a token on dashboard, users, conflicts, the Google Sheet POST, global messages and the team view.

## 6. Security

| Severity | Finding and disposition |
| --- | --- |
| Critical | No critical issue identified in the reviewed workflows. This is a scoped review. |
| High | General registration views returned a reusable private team link token even where callers did not need it. Removed that value from the shared mapper. The original private receipt, team lookup and confirmation delivery remain supported. |
| Medium | Repeated attendance requests could overwrite the recorded time and actor. The transaction now rejects duplicate states. |
| Medium | Existing browser bearer tokens use localStorage and team links are bearer URLs. Continue to protect against script injection and avoid sharing links. No authentication redesign was made. |
| Medium | Audit actor fields did not match the entity. The UI now reads actorRole and actorUserId. Server failures use a safe frontend message and missing mail configuration no longer reveals a sender address in the error. |
| Low | Some directories still load complete lists and paginate in the browser. Review performance before much larger deployments. |
| Informational | Reviewed parameter-bound repository searches, JWT signature parsing and active role/version checks, configured CORS origins, role and event ownership enforcement, CSV processing, upload limits and roster export. Registration confirmation is independent of payment. Result writes retain existing event locks, unique place checks and optimistic versions. Completion remains available to authorized event heads and admins as before. It does not implement a separate admin approval stage. |

Online npm audit reported 18 moderate findings in the development dependency tree involving glob, minimatch and Jest. Production-only npm audits returned zero findings for both frontend and otp-ui. No force fix was applied because the proposed Jest version change is breaking. Maven dependency vulnerability scanning remains unverified. No new scanner or dependency was installed. No project source was sent for external code review.

## 7. Testing

- React production build, ESLint and TypeScript passed. Node passed 13 tests and Jest passed two.
- The first Playwright experience run caught a wrapping issue in the added fee text at 360 pixels and a suppressed public lookup message. Moved the fee into the existing introduction and preserved short public errors. All seven original experience tests passed on rerun.
- The Maven wrapper used installed JDK 17 instead of the system Java 25. The full offline test run passed 37 of 38 with one optional MySQL legacy guard skipped, no failures and no test errors. It covers migrations, registration validation, ownership and role checks, Student authentication, roster queries, exports, duplicate attendance rejection, score version conflicts, completion and publication. A follow-up workflow test fetched two distinct persisted registrations on separate one-row pages and passed (admin-pages.log).
- Newman ran 15 requests and passed 37 assertions against the loopback Spring test server. The expanded Chrome test used real HTTP requests, H2 and an intercepted Java mail sender. It exercised public team registration, Admin login, all 19 admin routes at 390, 768, 1280 and 1440 pixels, mobile menu navigation, roster searches, event editing controls, form validation and Event Head navigation when seeded. No failed admin API responses or browser errors were reported by the passing smoke test. A client disconnect while navigating appeared in the Spring log. The API documentation check initially exceeded five seconds and passed with the wait adjusted for OpenAPI generation.
- Port 8080 originally belonged to PID 14652 running this project's Java 17 JAR. Repackaging failed until that instance released the file. After verifying the process, working directory and port, I stopped that instance, packaged successfully and restarted with the same loopback flags as PID 16128. Public health and event reads returned 200. Protected reads and the Google Sheet POST returned 401 without credentials.
- Evidence is in the ignored backend/target directory, including admin-final.log, portal-smoke.log, admin-repackage.log, admin-images.log, admin-up.log, admin-experience-final.log and the admin audit logs.

## 8. Changed Files

These are the files edited in this implementation, including files with earlier local changes. No source files were removed.

| Area | Files and purpose |
| --- | --- |
| Documentation | README.md, docs/API_DOCUMENTATION.md, docs/BOOTFETE_HANDOFF.md and this new report document the fee and API changes. |
| Admin shell | frontend/src/App.jsx, components/admin/AdminLayout.jsx, new components/admin/admin.css, components/ui/Button.jsx under frontend/src. Protected routes, navigation and scoped visual styling. |
| Admin pages | Under frontend/src/pages/admin, AdminDashboardPage.jsx, Directory.jsx, AdminParticipantsPage.jsx, AdminEventsPage.jsx, AdminAuditLogsPage.jsx, AdminUsersPage.jsx, EventOperationsPage.jsx and new Teams.jsx, Attendance.jsx, Announcements.jsx. Existing workflows, new views and tables. |
| Shared frontend | frontend/src/components/common/Standings.jsx, frontend/src/api/client.js and client.test.js. Ranked tables and safe request errors. |
| Fee labels | Under frontend/src, components/landing/FestivalEvents.jsx and EventsSection.jsx, pages/LandingPage.jsx, EventsPage.jsx, EventDetailPage.jsx, RegisterPage.jsx, SchedulePage.jsx, StatusPage.jsx, TeamLeadPage.jsx, student/StudentDashboardPage.jsx, eventlead/EventLeadDashboardPage.jsx and EventLeadRegistrationsPage.jsx. |
| Spring controllers and DTOs | Under backend/src/main/java/com/bhc/bootfeet, controller/AdminRegistrationController.java, controller/AdminDirectoryController.java, dto/AdminDashboardDto.java and dto/EventDto.java. Scoped read models, counts and fee validation. |
| Persistence and services | In the same Java package, repository/RegistrationRepository.java, StudentEventRepository.java, StudentRepository.java and TeamRepository.java. Also service/ApprovalService.java, CompetitionService.java, RegistrationViewMapper.java and EmailService.java. Roster lookups, attendance protection, identification in standings, token minimization and confirmation copy. |
| QA | frontend/qa/smoke.mjs, frontend/qa/portal.spec.js, backend/src/test/java/com/bhc/bootfeet/PrivateSeedTest.java and RoleAccessAndWorkflowTest.java. Browser coverage, fee validation, admin-only roster reads, dashboard response and duplicate attendance. |

## 9. Remaining Issues

V10 explicitly removed payment structures. No current payment ledger, verification status, balance, verifier or history exists. A new ledger would require a separate decision on the business workflow and migration. There is also no pass generation or verification service, result approval/rejection history, cross-event points policy, shift field, independent admin profile editor or general settings API. These have no invented routes or values. Registration and exam statuses were not repurposed as payments or result approvals.

Live Google access, external mail delivery, browser push, the isolated Mailpit-dependent portal suite and the optional empty-MySQL legacy upgrade rehearsal remain unverified. The full audit endpoint only returns recent actions. Workflow tests used disposable H2 data. Persistent MySQL checks were read-only. Normal application startup ran the existing seeder.

## 10. Final Status

**PARTIAL** — The existing admin workflows were redesigned. Missing business modules and external integrations remain outside verified coverage.
