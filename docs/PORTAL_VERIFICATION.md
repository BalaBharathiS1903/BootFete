# BOOTFETE 2027 verification

[PR #3](https://github.com/BalaBharathiS1903/BootFete/pull/3) was merged at `779c32d8feff4ca68d72a36dea7b5414b9cddce8`. The subsequent program and login edits are local to the working branch. The workspace already had uncommitted work, including overlapping page and service edits. The file list below covers this task, excluding untouched local edits, build outputs, downloaded dependencies, and temporary test data.

## Program

The [festival program](../backend/src/main/resources/festival.json) supplies the base titles, nicknames, day, lunch interval and 11 round slots. The [schedule table](../README.md) lists all slots. Spring uses the database for live data and registration conflicts. The frontend uses the same JSON for offline defaults. Lunch occupies its own row. AGENTIX and its expansion appear in the Home hero only.

Flyway V22 adds the nickname field. On startup the seed process updates matching original events without a nickname. Saved schedules are now preserved during nickname initialization. It preserves subsequent admin edits and does not recreate deleted events on an existing installation. An installation with renamed or missing seed events should check those rows before opening registration. Changes to the seed file after this initial upgrade do not overwrite existing live schedules. New cache keys prevent serving the previous program. Concurrent rounds in Lab intentionally share the venue, so the existing venue warning may appear.

Both registration checks use actual date and time intervals. Adjacent rounds are allowed. All 28 event pairs are covered in both directions. The checks include the Quiz mains and Connection prelims conflict, the morning and midday groups, and the two-event limit.

## Login

The React 18 portal loads an isolated React 19 and HeroUI v3 bundle on the login route. This keeps the existing HeroUI v2 pages in place. A fresh frontend install runs the nested install and build automatically. Rebuild the frontend Docker image from repository root as configured in Compose.

The portal keeps the original hero, badge and footer. The sign-in card accepts a registered email or User ID. After Send OTP succeeds, it displays two groups of three digits and masks the email. User ID requests show a generic destination so the API can keep the registered address private. The sixth digit triggers automatic verification. Manual verification, formatted paste, a 30-second resend countdown, and Change email are available. Email sign-in uses /api/auth/send-otp and /api/auth/verify-otp. User IDs use /api/auth/otp and /api/auth/login. No password flow was added. Context7 served the nearest indexed v3 docs (3.2.8), and the installed package is 3.2.9.

The send and verify routes accept email addresses and have both /auth and /api/auth paths. Existing sign-in endpoints remain compatible. V23 adds lockout and shared IP limit storage. A code is valid once for five minutes. Resend waits 30 seconds and supersedes the old code. Five incorrect attempts lock the account for 15 minutes. Each IP can make 30 sends in 10 minutes. The Docker configuration trusts X-Real-IP only behind the private nginx gateway that sets the header. Do not enable APP_AUTH_TRUST_NGINX on a directly accessible server.

## Local startup and portal verification

These results describe an earlier isolated test run. See the [local settings](../README.md) for the current MySQL and SMTP configuration.

Chrome exercised the two-step form on localhost against Spring Boot. Mailpit received the codes. Checks included wrong and expired codes, resend after the cooldown, formatted paste, changing email, and redirects for a student and an event head. Expiry was simulated by moving the expiry timestamp on a synthetic student account into the past. Current screenshots are under backend/target/signin-{identify,verify,mobile,expired}.png.

### Results for the local startup and portal fix

- Maven packaged the backend. 35 tests passed, including the managed-event upgrade regression, repeated seeding and role sign-in smoke tests. The optional legacy MySQL guard test was skipped because it needs a separate empty test schema. The test database remained at Flyway V23.
- Frontend lint, type checking and production build passed, along with 12 Node, 2 Jest and 7 Playwright checks. The Postman run passed all 37 assertions.
- Java compilation with `-Xlint:all` reported one existing missing serialVersionUID in ExamService. The passing test runs logged browser disconnects and an asynchronous confirmation email mock returning null. These were separate from the verified live Mailpit OTP delivery.
- The existing private head importer added four accounts on first startup. Counts remained at 22 accounts on the second pass. The existing admin seed uses the local ADMIN_EMAIL. The old Compose stack was never used or changed.

### Files changed for the local startup and portal fix

The ignored local file `backend/.env` was updated. Its previous contents are backed up privately under `backend/.local-backups/`. Keep both out of version control. Generated test logs, screenshots and compiled outputs are excluded from this source list.

- [backend/src/main/java/com/bhc/bootfeet/config/DataSeeder.java](../backend/src/main/java/com/bhc/bootfeet/config/DataSeeder.java)
- [backend/src/main/java/com/bhc/bootfeet/service/EmailService.java](../backend/src/main/java/com/bhc/bootfeet/service/EmailService.java)
- [backend/src/main/resources/application.yml](../backend/src/main/resources/application.yml)
- [backend/src/test/java/com/bhc/bootfeet/PrivateSeedTest.java](../backend/src/test/java/com/bhc/bootfeet/PrivateSeedTest.java)
- [frontend/src/pages/auth/LoginPage.jsx](../frontend/src/pages/auth/LoginPage.jsx)
- [frontend/src/pages/auth/login.css](../frontend/src/pages/auth/login.css)
- [frontend/otp-ui/Login.jsx](../frontend/otp-ui/Login.jsx)
- [frontend/otp-ui/login.d.ts](../frontend/otp-ui/login.d.ts)
- [frontend/qa/experience.spec.js](../frontend/qa/experience.spec.js)
- [README.md](../README.md)
- [docs/PORTAL_VERIFICATION.md](../docs/PORTAL_VERIFICATION.md)

## Earlier schedule and login checks before the portal layout update

- Frontend lint including the v3 component, TypeScript, Vite production build, 12 Node tests and 2 Jest tests passed.
- The Maven build passed all 35 backend tests, including the MySQL migration guard, browser smoke test, authorization, lockout and registration checks. The Postman run passed 37 assertions across 15 requests.
- 10 Playwright checks passed. Four exercised Spring Boot with a local MySQL database and SMTP captured by Mailpit. Six used controlled responses for browser states such as network failure and formatted paste.
- The isolated API checks covered registration conflicts, identical unknown-email responses, hash and five-minute expiry storage, immediate resend throttling, invalidation on resend, JWT success, replay, expiry, wrong codes and lockout. The expiry and resend checks advanced timestamps only on synthetic MySQL accounts. Captured confirmation messages included Debugging - BUGQUEST, Prelims & Mains, 10:30–11:45 IST and Lab. Chrome also checked resend timing, inline input errors, expired and locked states, and a network failure with controlled responses. No production database or external inbox was used.
- Production preview at 360 px showed no horizontal overflow on Home, Schedule or the OTP step. The desktop schedule included all eight nicknames. The screenshot shows the temporary INR 175 price used by the local admin edit test for Debugging - BUGQUEST. The seed price remains unchanged.
- nginx syntax and Compose configuration passed. Compose interpolation used dummy values. The full production cluster was not deployed.

## Earlier Lighthouse measurements before the portal layout update

Local production preview in Chrome with the Spring API proxied on loopback. These are lab measurements from one run per profile, on the production build before the final spacing and dark background adjustments to the OTP step. Scores vary with machine load.

| Page | Performance | Accessibility | LCP | Total blocking time | CLS |
| --- | ---: | ---: | ---: | ---: | ---: |
| Home mobile | 53 | 100 | 4.1 s | 5,620 ms | 0.005 |
| Home desktop | 72 | 100 | 1.2 s | 560 ms | 0.002 |
| Login mobile | 51 | 100 | 5.8 s | 1,120 ms | 0 |

All three performance scores fell below 90. The local HTML reports are in backend/target/lighthouse-{mobile,desktop,login}.html. Main-thread work and JavaScript delivery warrant further investigation. The accessibility score covers automated checks only.

## Remaining references

No old festival slots were found in the active program, display code or email templates. The scan covered source and tracked documentation. It did not inspect production rows, previously sent mail or external documents.

- Base names in festival.json are paired with separate nickname fields. event-sources.json uses base keys for imports. Its “Image Connection” and “AI Application Connection” phrases are supplied game rules. DataSeeder uses base names to match staff and team rules. RegistrationValidationService identifies Marketing by base title. V21 is an applied historical Flyway migration and still matches base titles.
- Frontend icon, image, category and registration lookup keys accept base names. “Proctored Code & Quiz Hub” describes a platform. Backend fixtures, partial browser selectors and historical reports also contain bare names. The exact source hits are listed below.
- Artificial test events, test scheduling examples and legacy migration fixtures use independent times. The festival program does not read those values. Existing historical delivery and test reports were left intact.

- [backend/src/main/java/com/bhc/bootfeet/config/DataSeeder.java](../backend/src/main/java/com/bhc/bootfeet/config/DataSeeder.java) lines 78, 79, 80, 127, 128, 129, 130, 131, 132, 133, 134, 184
- [backend/src/main/java/com/bhc/bootfeet/service/RegistrationValidationService.java](../backend/src/main/java/com/bhc/bootfeet/service/RegistrationValidationService.java) lines 304
- [backend/src/main/resources/db/migration/V21__event_head_workflow.sql](../backend/src/main/resources/db/migration/V21__event_head_workflow.sql) lines 21, 22, 23, 24, 25, 26, 27, 28
- [backend/src/main/resources/event-sources.json](../backend/src/main/resources/event-sources.json) lines 2, 13, 24, 35, 46, 57, 60, 68, 79
- [backend/src/main/resources/festival.json](../backend/src/main/resources/festival.json) lines 7, 24, 41, 64, 81, 98, 121, 138
- [backend/src/test/java/com/bhc/bootfeet/RegistrationValidationTest.java](../backend/src/test/java/com/bhc/bootfeet/RegistrationValidationTest.java) lines 64, 65, 66, 67, 68, 69, 70, 171, 318, 351
- [backend/src/test/java/com/bhc/bootfeet/RoleAccessAndWorkflowTest.java](../backend/src/test/java/com/bhc/bootfeet/RoleAccessAndWorkflowTest.java) lines 144, 236, 246, 268, 269, 276, 341, 414, 494, 597, 1033, 1034, 1035, 1059, 1065, 1071, 1088, 1089, 1166
- [docs/BOOTFETE_2027_DELIVERY.md](../docs/BOOTFETE_2027_DELIVERY.md) lines 24, 25, 35, 36, 37, 38, 39, 40, 41, 42, 44, 46
- [docs/TESTING_REPORT.md](../docs/TESTING_REPORT.md) lines 72
- [frontend/qa/experience.spec.js](../frontend/qa/experience.spec.js) lines 146
- [frontend/qa/portal.spec.js](../frontend/qa/portal.spec.js) lines 114
- [frontend/qa/smoke.mjs](../frontend/qa/smoke.mjs) lines 38, 39, 40, 61, 66, 82
- [frontend/src/components/landing/FestivalEvents.jsx](../frontend/src/components/landing/FestivalEvents.jsx) lines 12, 13
- [frontend/src/components/landing/homeData.js](../frontend/src/components/landing/homeData.js) lines 8
- [frontend/src/data/eventConfig.js](../frontend/src/data/eventConfig.js) lines 97

## Other observations

No AGENTS.md was present in the checkout. Pre-existing edits to the homepage, assets, admin and event-lead layouts, import handling, and package files remain in the workspace. No unrelated work was removed. Flyway warned about the tested database version during the passing migration suite. The historical delivery and audit reports describe older runs. This verification used local services and test addresses only.

## Files changed in the original program and login pass

- [.gitignore](../.gitignore)
- [README.md](../README.md)
- [backend/src/main/java/com/bhc/bootfeet/config/CacheConfig.java](../backend/src/main/java/com/bhc/bootfeet/config/CacheConfig.java)
- [backend/src/main/java/com/bhc/bootfeet/config/DataSeeder.java](../backend/src/main/java/com/bhc/bootfeet/config/DataSeeder.java)
- [backend/src/main/java/com/bhc/bootfeet/config/FestivalProgram.java](../backend/src/main/java/com/bhc/bootfeet/config/FestivalProgram.java)
- [backend/src/main/java/com/bhc/bootfeet/config/SecurityConfig.java](../backend/src/main/java/com/bhc/bootfeet/config/SecurityConfig.java)
- [backend/src/main/java/com/bhc/bootfeet/controller/AuthController.java](../backend/src/main/java/com/bhc/bootfeet/controller/AuthController.java)
- [backend/src/main/java/com/bhc/bootfeet/controller/PublicEventController.java](../backend/src/main/java/com/bhc/bootfeet/controller/PublicEventController.java)
- [backend/src/main/java/com/bhc/bootfeet/dto/EventDto.java](../backend/src/main/java/com/bhc/bootfeet/dto/EventDto.java)
- [backend/src/main/java/com/bhc/bootfeet/entity/Event.java](../backend/src/main/java/com/bhc/bootfeet/entity/Event.java)
- [backend/src/main/java/com/bhc/bootfeet/entity/RoundType.java](../backend/src/main/java/com/bhc/bootfeet/entity/RoundType.java)
- [backend/src/main/java/com/bhc/bootfeet/entity/User.java](../backend/src/main/java/com/bhc/bootfeet/entity/User.java)
- [backend/src/main/java/com/bhc/bootfeet/repository/EventRepository.java](../backend/src/main/java/com/bhc/bootfeet/repository/EventRepository.java)
- [backend/src/main/java/com/bhc/bootfeet/service/AuthService.java](../backend/src/main/java/com/bhc/bootfeet/service/AuthService.java)
- [backend/src/main/java/com/bhc/bootfeet/service/CompetitionService.java](../backend/src/main/java/com/bhc/bootfeet/service/CompetitionService.java)
- [backend/src/main/java/com/bhc/bootfeet/service/EmailService.java](../backend/src/main/java/com/bhc/bootfeet/service/EmailService.java)
- [backend/src/main/java/com/bhc/bootfeet/service/EventScheduleService.java](../backend/src/main/java/com/bhc/bootfeet/service/EventScheduleService.java)
- [backend/src/main/java/com/bhc/bootfeet/service/OtpRateLimit.java](../backend/src/main/java/com/bhc/bootfeet/service/OtpRateLimit.java)
- [backend/src/main/java/com/bhc/bootfeet/service/RegistrationValidationService.java](../backend/src/main/java/com/bhc/bootfeet/service/RegistrationValidationService.java)
- [backend/src/main/resources/application.yml](../backend/src/main/resources/application.yml)
- [backend/src/main/resources/db/migration/V22__event_nicknames.sql](../backend/src/main/resources/db/migration/V22__event_nicknames.sql)
- [backend/src/main/resources/db/migration/V23__otp_limits.sql](../backend/src/main/resources/db/migration/V23__otp_limits.sql)
- [backend/src/main/resources/festival.json](../backend/src/main/resources/festival.json)
- [backend/src/test/java/com/bhc/bootfeet/PrivateSeedTest.java](../backend/src/test/java/com/bhc/bootfeet/PrivateSeedTest.java)
- [backend/src/test/java/com/bhc/bootfeet/RegistrationValidationTest.java](../backend/src/test/java/com/bhc/bootfeet/RegistrationValidationTest.java)
- [backend/src/test/java/com/bhc/bootfeet/RoleAccessAndWorkflowTest.java](../backend/src/test/java/com/bhc/bootfeet/RoleAccessAndWorkflowTest.java)
- [docker-compose.yml](../docker-compose.yml)
- [docs/PORTAL_VERIFICATION.md](../docs/PORTAL_VERIFICATION.md)
- [docs/API_DOCUMENTATION.md](../docs/API_DOCUMENTATION.md)
- [docs/ARCHITECTURE_AND_FLOWS.md](../docs/ARCHITECTURE_AND_FLOWS.md)
- [docs/BOOTFETE_HANDOFF.md](../docs/BOOTFETE_HANDOFF.md)
- [docs/DATABASE_SCHEMA.md](../docs/DATABASE_SCHEMA.md)
- [frontend/Dockerfile](../frontend/Dockerfile)
- [frontend/Dockerfile.dockerignore](../frontend/Dockerfile.dockerignore)
- [frontend/eslint.config.js](../frontend/eslint.config.js)
- [frontend/otp-ui/Login.jsx](../frontend/otp-ui/Login.jsx)
- [frontend/otp-ui/login.d.ts](../frontend/otp-ui/login.d.ts)
- [frontend/otp-ui/package-lock.json](../frontend/otp-ui/package-lock.json)
- [frontend/otp-ui/package.json](../frontend/otp-ui/package.json)
- [frontend/package.json](../frontend/package.json)
- [frontend/qa/experience.spec.js](../frontend/qa/experience.spec.js)
- [frontend/qa/portal.spec.js](../frontend/qa/portal.spec.js)
- [frontend/qa/smoke.mjs](../frontend/qa/smoke.mjs)
- [frontend/src/api/client.js](../frontend/src/api/client.js)
- [frontend/src/api/client.test.js](../frontend/src/api/client.test.js)
- [frontend/src/components/common/Busy.jsx](../frontend/src/components/common/Busy.jsx)
- [frontend/src/components/common/Standings.jsx](../frontend/src/components/common/Standings.jsx)
- [frontend/src/components/landing/AboutSection.jsx](../frontend/src/components/landing/AboutSection.jsx)
- [frontend/src/components/landing/CtaSection.jsx](../frontend/src/components/landing/CtaSection.jsx)
- [frontend/src/components/landing/EventsSection.jsx](../frontend/src/components/landing/EventsSection.jsx)
- [frontend/src/components/landing/FestivalEvents.jsx](../frontend/src/components/landing/FestivalEvents.jsx)
- [frontend/src/components/landing/HeroSection.jsx](../frontend/src/components/landing/HeroSection.jsx)
- [frontend/src/components/landing/HighlightsSection.jsx](../frontend/src/components/landing/HighlightsSection.jsx)
- [frontend/src/components/landing/ScheduleSection.jsx](../frontend/src/components/landing/ScheduleSection.jsx)
- [frontend/src/components/landing/homeData.js](../frontend/src/components/landing/homeData.js)
- [frontend/src/data/eventConfig.js](../frontend/src/data/eventConfig.js)
- [frontend/src/pages/EventDetailPage.jsx](../frontend/src/pages/EventDetailPage.jsx)
- [frontend/src/pages/EventsPage.jsx](../frontend/src/pages/EventsPage.jsx)
- [frontend/src/pages/LandingPage.jsx](../frontend/src/pages/LandingPage.jsx)
- [frontend/src/pages/RegisterPage.jsx](../frontend/src/pages/RegisterPage.jsx)
- [frontend/src/pages/SchedulePage.jsx](../frontend/src/pages/SchedulePage.jsx)
- [frontend/src/pages/StatusPage.jsx](../frontend/src/pages/StatusPage.jsx)
- [frontend/src/pages/TeamLeadPage.jsx](../frontend/src/pages/TeamLeadPage.jsx)
- [frontend/src/pages/admin/AdminDashboardPage.jsx](../frontend/src/pages/admin/AdminDashboardPage.jsx)
- [frontend/src/pages/admin/AdminEventsPage.jsx](../frontend/src/pages/admin/AdminEventsPage.jsx)
- [frontend/src/pages/admin/HeadAccess.jsx](../frontend/src/pages/admin/HeadAccess.jsx)
- [frontend/src/pages/auth/LoginPage.jsx](../frontend/src/pages/auth/LoginPage.jsx)
- [frontend/src/pages/auth/login.css](../frontend/src/pages/auth/login.css)
- [frontend/src/pages/eventlead/EventLeadDashboardPage.jsx](../frontend/src/pages/eventlead/EventLeadDashboardPage.jsx)
- [frontend/src/pages/eventlead/EventLeadQuestionsPage.jsx](../frontend/src/pages/eventlead/EventLeadQuestionsPage.jsx)
- [frontend/src/pages/registrationAnswers.js](../frontend/src/pages/registrationAnswers.js)
- [frontend/src/pages/student/studentRounds.test.js](../frontend/src/pages/student/studentRounds.test.js)
- [frontend/src/pages/workflows.test.js](../frontend/src/pages/workflows.test.js)
- [frontend/tsconfig.json](../frontend/tsconfig.json)
- [nginx/nginx.conf](../nginx/nginx.conf)
- [postman/BOOTFETE.postman_collection.json](../postman/BOOTFETE.postman_collection.json)
- [postman/README.md](../postman/README.md)
