# BOOTFETE 2027 delivery and verification

18 December 2026 · Existing BOOTFEET repository

## Scope and baseline

The portal uses React 18 with Vite and JS/JSX, Java 17 and Spring Boot, JWT, JPA and Flyway. I kept the existing source language and Node tests and added TypeScript checking of JavaScript under `src`, ESLint, Jest and Playwright. I extended the existing admin, registration, user, exam, event and notification paths. The working tree already contained extensive changes. The file list below describes this task relative to that starting point.

The existing event role matrix handles operational access. The database lacked general committees and a review and replacement history for terminated exams. V11 addressed attendance. The existing V10 migration retired payments, so the directory identifies free entry. No new financial records were introduced.

## Verification

| Area | Evidence and scope |
| --- | --- |
| Frontend | Vite production build, ESLint, TypeScript `checkJs`, 11 Node tests and 2 Jest tests passed. Playwright uses Vite against the packaged application. |
| Backend | Java 17 Maven package passed. All 21 JUnit tests passed with zero skipped, including 3 migration checks, 7 registration checks and 11 role and workflow tests. Newman passed 15 requests and 37 assertions. |
| Database | MySQL 8.0.46 on an isolated loopback port. Flyway applied V15–V17. The legacy guard suite includes the local MySQL check. No production database was reset, migrated or populated. |
| Committees | Browser creation with a head and member, responsibilities edit and page reload. Spring integration verifies deactivation with retained relationships and an unauthorized request. Chromium also deactivated and reactivated the committee. |
| Role assignment and users | Account name and role changes persisted across reload. Server tests cover role boundaries and invalid tokens. Event responsibilities use the existing role matrix. The browser disabled and reactivated the edited user. |
| Student details | Registered a student through the public API and changed the department in the admin UI. Verified after reload. Integration checks duplicate register number rejection and a persisted update. The filtered CSV download completed in Chromium. |
| Test management | Created and approved a question bank and started two capacity-one live sessions via the API. The admin live monitor exposes individual attempts, answers, warnings and decisions. |
| Disqualification | The student received warnings one and two. Strike three ended the attempt and set review to pending. Spring tests reject a student decision, exercise admin confirmation and check restoration with a clean attempt. |
| Reassignment | The admin chose a second session in the browser and recorded a reason. The student started that session. Direct MySQL inspection showed the original three violations, a REASSIGNED decision linked to the new attempt, a zero-strike replacement and an in-app notification. The Spring suite rejects repeated decisions. |
| Events and staff | Eight records with document links. Seven sources supply rules and a named staff coordinator. Six name an event head. Admin edits to the Debugging head, staff and rules appeared on its public page in the isolated database. Publication tests cover public access restrictions. |
| Logo and footer | Image 2 is the responsive MCA mark. Image 1 guided the navy footer, postal address and telephone link. Browser checks cover the header, footer telephone link and horizontal overflow on the Quiz page at 390, 768 and 1440 px. The logo was also visible on participant and admin sign-in, registration and the admin overview. |
| Loading | Image 3 appears inside the animated, reduced-motion-aware loading indicator. Verified by delaying a real event request and forwarding it unchanged. The request indicator waits 350 ms. Route, registration and test loading use local states. |
| API integration and security | The test suite uses the live Spring HTTP listener for Newman, MockMvc with real persistence for Spring workflow checks and a separate Spring process for Playwright. See coverage and limits below. |

## Event sources and decisions for organizers

The document snapshot in `backend/src/main/resources/event-sources.json` contains structured paraphrases and source URLs. On startup the seeder fills matching titles with no stored information or prior edit timestamp. It does not continuously sync Google Docs. Later changes belong in **Events & Venues → Edit Event**. Public names and student organizers are separate from login privileges. No personal contact details were inferred.

| Event and source | Head | Staff coordinator | Remaining review |
| --- | --- | --- | --- |
| [Debugging](https://docs.google.com/document/d/1z6zaFlkOBGTJ-S_aKGQ7RFDwZGoNmT3mjxsgblVrFDc/edit?usp=sharing) | Missing | K.Mohamed Amanullah | Student roster and durations blank. Check individual or pair format against the general guidelines. |
| [Web Design](https://docs.google.com/document/d/1uGVXLWEZ9vXHsNPI9vGol_hU9cn2-uVf41pw1zzYkjQ/edit?usp=sharing) | Joash | Dr. Florence Deepa. A | The supplied URL returned 404. Verify the corrected source from the open college document and reconcile the team size with existing registrations. |
| [Quiz](https://docs.google.com/document/d/1OBOOJi1earRZhTJQUIkjH-NXNYJ2PNa-y0eplxnNcDA/edit?usp=sharing) | Arthi k | Dr. B. ARPUTHAMARY | Confirm the final duration written as “1.30 minutes” and the three-person team option. |
| [AI Event](https://docs.google.com/document/d/1uyzB9nqtMy8T2M5dkSAmAYf-FI8ls_wjixU2Tl8ylKM/edit?usp=sharing) | Missing | Missing | Blank template. Rules, coordinator, roster, eligibility and evaluation are missing. |
| [Software Contest](https://docs.google.com/document/d/1W67g3Sk8iihG--kS6UjodSaywwryq_wBr46Eu6hX2gQ/edit?usp=sharing) | Nithika | Dr. Pearly Charles · Assistant Professor | No source gap flagged. |
| [Connection](https://docs.google.com/document/d/1zqYu8I2aSikHyHECgPvkST3huuoAV3AfxvKbFzow6H0/edit?usp=sharing) | ANIRUDH | DR.M.S. MYTHILI | Four stages are documented. Confirm timings against the two scheduled round slots. |
| [Marketing](https://docs.google.com/document/d/1Hk1guKOAAQYzs4o1orJyamul4A3QgigYtmI9WhLnZuE/edit?usp=sharing) | Atchaya | Dr.H.B.Vincent Raj | Check the registration limits against the two-person preliminary and three-to-five-person final. |
| [Personality Contest](https://docs.google.com/document/d/1vVCPpsEwqf1x8WZeLBVO13fTpwB33tasJ7_N672Ek1c/edit?usp=sharing) | Benjamin | Dr. P. Thangaraju | No source gap flagged. |

The [supplied Web Design link](https://docs.google.com/document/d/1uGVXLWE9zV9XHsNPI9vGol_hU9cn2-uVf41pw1zzYkjQ/edit?usp=sharing) returned 404. I used the matching Web Design document already open in the browser, preserved the supplied URL in the admin record and flagged the correction. The AI Event document was a blank template. The public page states that rules are missing. The staff field stays empty where the document listed only a coordinator and student organizers.

I retained the portal's registration limits and scheduling pending organizer review. Web Design currently accepts individuals, while the document requires pairs. Quiz currently accepts two and the source permits two or three. Marketing currently accepts two to four, while ADXPRESS specifies two for preliminaries and three to five for the final. Connection describes four stages across two existing schedule slots. Debugging refers to the general guidelines for individual or pair participation. These discrepancies can affect who can register. Confirm them before opening registration.

## Database changes

- `V15__committees_and_directory.sql` creates committees with a version for concurrent edits, a head reference, unique membership pairs, an audit lookup index and the UNASSIGNED role.
- `V16__test_review.sql` adds optional capacity, review state and decision history. Existing disqualified attempts start as PENDING. Each decision references the original attempt, actor and, if applicable, destination and replacement. Unique reservation keys guard against duplicate allocations.
- `V17__event_information.sql` adds source and public content fields, publication visibility, editor reference and edit time. Existing events default to published.

## API inventory

Paths below include the existing `/api` prefix. Several operations share one endpoint so that decisions, audit entries and the resulting notification are committed together.

| New endpoint | Purpose |
| --- | --- |
| `GET /api/admin/committees`, `POST /api/admin/committees` | Read and create committees |
| `PUT /api/admin/committees/{id}` | Update details, head, members and active state with the current version |
| `GET /api/admin/students`, `PUT /api/admin/students/{id}` | Read profiles, registrations, teams, results and attempt summaries, or update a profile |
| `GET /api/admin/users/history` | Read assignment history from the audit log |
| `POST /api/admin/tests/attempts/{attemptId}/decision` | CONFIRM, RESTORE or REASSIGN with an explanation and destination for reassignment |

| Existing endpoint family | Integration |
| --- | --- |
| `GET, POST /api/admin/users`, `PUT /api/admin/users/{id}`, `PATCH /api/admin/users/{id}/toggle-active` | Profiles, permitted roles, activation and access revocation |
| `PUT /api/admin/users/events/{eventId}/assign-roles`, `POST /api/admin/users/import-csv` | Assign, replace or clear responsibilities and validate imported roles |
| `PUT /api/admin/registrations/{id}` | Shared participant validation and linked-account updates |
| `GET, POST /api/admin/events`, `PUT /api/admin/events/{id}`, `PATCH /api/admin/events/{id}/toggle` | Event content, publication and registration state |
| `GET /api/public/events`, `GET /api/public/events/{id}`, `GET /api/public/schedule` | Published data and restricted public projections. Registration and form checks also enforce visibility. |
| `GET, POST /api/admin/tests`, `GET /api/admin/tests/{id}/live-monitor`, `POST /api/admin/tests/{id}/end` and `/cancel` | Capacity, review history, expiry of unused reservations and existing session controls |
| `POST /api/student/tests/{testId}/start`, `POST /api/student/attempts/{attemptId}/violations`, `GET /api/student/dashboard` | Eligibility, reservation consumption, termination, status and in-app notices |

## Findings, fixes and verification boundaries

- The registration editor could leave the linked account out of sync. Both student editing paths now share duplicate checks and synchronize the linked name, department, email and phone. A changed student profile invalidates the linked token. Register number and login username are distinct identifiers.
- Role changes now clear incompatible responsibilities. Removing a role sets UNASSIGNED and disables access. An administrator cannot change their own role or disable their own account through these controls. Student roles remain managed through registration.
- A terminated attempt had no durable admin review trail. The original status remains DISQUALIFIED for compatibility while the separate review begins at PENDING. The student cannot self-clear a review by opening another live session for the event. A confirmed decision can be reversed through an explained restoration or reassignment.
- A new seat requires an active student, confirmed registration, an approved bank and an eligible live-mode session in the same event. Empty capacity means unlimited. Restoring a seat in the same available session creates a new attempt on start. A closed or cancelled destination releases unused seats for further review. Previous answers and violations are retained. Exam transactions lock the relevant rows in shared MySQL.
- Public event projections omit private review notes, original-link corrections, edit metadata, account IDs and private contact fields. The existing public contract retains assigned coordinator usernames. The published flag is separate from registration availability. Unpublished events are excluded from public discovery, direct detail and form access. The Redis public cache namespace was advanced to v3.
- Existing Spring Security rules protect admin operations with a server-validated bearer JWT and ADMIN role. The stateless API does not use cookie credentials for these writes. Reassess CSRF controls if cookie authentication is introduced. JPA uses parameter binding, event prose is rendered as text, document links accept HTTPS Google Docs paths, and the new CSV export quotes cells and protects formula prefixes.
- This was functional and authorization testing. It does not establish exhaustive security, accessibility, multi-browser or load coverage. Browser checks sample the requested workflows. A complete three-node failover, concurrent last-seat race and distributed cache test remain outstanding. The directory currently loads the authorized dataset and paginates in the browser. Benchmark it before large-scale use.
- Earlier browser testing found an ambiguous label for the decision selector. The control now has an explicit accessible name and the browser test selects it by role. All 3 final Playwright scenarios passed in Chromium, with zero failures. An additional confirmed student received HTTP 409 when trying to claim the only reserved seat before the replacement started. That student received HTTP 403 for both directory access and an attempted self-promotion.

## Reproduction and deployment

1. Use Java 17 and the project wrapper, install the frontend dependencies with `npm ci` in `frontend` and the Newman runner per [the Postman instructions](../postman/README.md), and provision **disposable** MySQL schemas. The tests create records and modify event data. Do not point them at live services.
2. In `backend`, run `mvnw.cmd -o -q "-DargLine=-Djdk.attach.allowAttachSelf=true -XX:TieredStopAtLevel=1" package` with cached Maven dependencies. The verification used the MySQL JDBC driver, test datasource URL and credentials via Spring environment variables, `RUN_POSTMAN=true`, and a fresh `BOOTFETE_GUARD_SCHEMA` matching the test-only schema pattern on `BOOTFETE_GUARD_PORT`. The guard uses the local test account. Keep the legacy migration guard in place for deployments that still have pre-V10 data.
3. In `frontend`, run `npm run lint`, `npm run typecheck`, `npm run jest`, `npm test` and `npm run build`. For Playwright, start the packaged service with a separate test schema on loopback port 18027, the test admin password, a test JWT secret, the frontend origin on port 5187 and outbound email disabled. Run `npm run e2e` with the same test admin password in the environment. The test configuration starts Vite. Supply `CHROMIUM_PATH` if the browser is installed outside the usual Playwright location.
4. Before deployment, back up MySQL and validate Flyway against a staging copy. Use consistent secrets, origins, shared MySQL and Redis settings on the three instances. The browser verification used one JVM with local cache. Check cache invalidation through the load balancer and verify staff account assignments independently of the public document roster. Configure SMTP and the existing forms integration separately. No live email, external form synchronization or production rollout was performed.

The QA services were stopped after verification and the two temporary credential files were removed. Automatic approval review blocked a broad cleanup operation that could have moved unrelated files. Only three verified test markers, identified by timestamp and hash, were archived under the ignored build directory.

## File inventory

The inventory excludes generated builds, dependencies, local database files, credentials and temporary logs. Paths are relative to the repository root.

### Created (21)

- `backend/src/main/java/com/bhc/bootfeet/controller/AdminDirectoryController.java`
- `backend/src/main/java/com/bhc/bootfeet/entity/AttemptDecision.java`
- `backend/src/main/java/com/bhc/bootfeet/entity/Committee.java`
- `backend/src/main/java/com/bhc/bootfeet/entity/EventInformation.java`
- `backend/src/main/java/com/bhc/bootfeet/repository/AttemptDecisionRepository.java`
- `backend/src/main/java/com/bhc/bootfeet/repository/CommitteeRepository.java`
- `backend/src/main/resources/db/migration/V15__committees_and_directory.sql`
- `backend/src/main/resources/db/migration/V16__test_review.sql`
- `backend/src/main/resources/db/migration/V17__event_information.sql`
- `backend/src/main/resources/event-sources.json`
- `docs/BOOTFETE_2027_DELIVERY.md`
- `frontend/eslint.config.js`
- `frontend/playwright.config.js`
- `frontend/public/assets/crest.jpg`
- `frontend/public/assets/mca.jpg`
- `frontend/qa/controls.jest.mjs`
- `frontend/qa/portal.spec.js`
- `frontend/src/components/common/Busy.jsx`
- `frontend/src/external.d.ts`
- `frontend/src/pages/admin/Directory.jsx`
- `frontend/tsconfig.json`

### Modified (63)

- `backend/src/main/java/com/bhc/bootfeet/config/CacheConfig.java`
- `backend/src/main/java/com/bhc/bootfeet/config/DataSeeder.java`
- `backend/src/main/java/com/bhc/bootfeet/controller/AdminEventController.java`
- `backend/src/main/java/com/bhc/bootfeet/controller/AdminRegistrationController.java`
- `backend/src/main/java/com/bhc/bootfeet/controller/AdminTestController.java`
- `backend/src/main/java/com/bhc/bootfeet/controller/AdminUserController.java`
- `backend/src/main/java/com/bhc/bootfeet/controller/PublicEventController.java`
- `backend/src/main/java/com/bhc/bootfeet/dto/EventDto.java`
- `backend/src/main/java/com/bhc/bootfeet/dto/ExamDto.java`
- `backend/src/main/java/com/bhc/bootfeet/dto/ParticipantUpdateRequest.java`
- `backend/src/main/java/com/bhc/bootfeet/dto/UserManagementDto.java`
- `backend/src/main/java/com/bhc/bootfeet/entity/Attempt.java`
- `backend/src/main/java/com/bhc/bootfeet/entity/Event.java`
- `backend/src/main/java/com/bhc/bootfeet/entity/ExamTest.java`
- `backend/src/main/java/com/bhc/bootfeet/entity/RoleName.java`
- `backend/src/main/java/com/bhc/bootfeet/repository/AttemptRepository.java`
- `backend/src/main/java/com/bhc/bootfeet/repository/AuditLogRepository.java`
- `backend/src/main/java/com/bhc/bootfeet/repository/StudentEventRepository.java`
- `backend/src/main/java/com/bhc/bootfeet/repository/UserRepository.java`
- `backend/src/main/java/com/bhc/bootfeet/service/EventScheduleService.java`
- `backend/src/main/java/com/bhc/bootfeet/service/ExamService.java`
- `backend/src/main/java/com/bhc/bootfeet/service/RegistrationFormService.java`
- `backend/src/main/java/com/bhc/bootfeet/service/RegistrationValidationService.java`
- `backend/src/main/java/com/bhc/bootfeet/service/UserManagementService.java`
- `backend/src/test/java/com/bhc/bootfeet/LegacyMigrationGuardTest.java`
- `backend/src/test/java/com/bhc/bootfeet/RoleAccessAndWorkflowTest.java`
- `frontend/index.html`
- `frontend/package-lock.json`
- `frontend/package.json`
- `frontend/src/App.jsx`
- `frontend/src/api/client.test.js`
- `frontend/src/components/admin/AdminLayout.jsx`
- `frontend/src/components/admin/ProtectedRoute.jsx`
- `frontend/src/components/admin/ProtectedRoute.test.js`
- `frontend/src/components/common/ConflictsListView.jsx`
- `frontend/src/components/common/Footer.jsx`
- `frontend/src/components/common/MessageThreadModal.jsx`
- `frontend/src/components/common/MotionPrimitives.jsx`
- `frontend/src/components/common/PortalShell.jsx`
- `frontend/src/components/common/PrintReport.jsx`
- `frontend/src/components/common/Standings.jsx`
- `frontend/src/components/landing/ScheduleSection.jsx`
- `frontend/src/components/role/CoordinatorLayout.jsx`
- `frontend/src/components/role/EventLeadLayout.jsx`
- `frontend/src/components/ui/Button.jsx`
- `frontend/src/components/ui/Card.jsx`
- `frontend/src/components/ui/FormControls.jsx`
- `frontend/src/components/ui/Modal.jsx`
- `frontend/src/components/ui/StateViews.jsx`
- `frontend/src/components/ui/Table.jsx`
- `frontend/src/components/ui/Toast.jsx`
- `frontend/src/pages/EventDetailPage.jsx`
- `frontend/src/pages/RegisterPage.jsx`
- `frontend/src/pages/TeamLeadPage.jsx`
- `frontend/src/pages/admin/AdminEventsPage.jsx`
- `frontend/src/pages/admin/AdminParticipantsPage.jsx`
- `frontend/src/pages/admin/AdminTestsPage.jsx`
- `frontend/src/pages/admin/AdminUsersPage.jsx`
- `frontend/src/pages/admin/examRequest.js`
- `frontend/src/pages/auth/ChangePasswordPage.jsx`
- `frontend/src/pages/student/StudentDashboardPage.jsx`
- `frontend/src/pages/student/StudentExamPage.jsx`
- `frontend/src/pages/student/answerQueue.test.js`
