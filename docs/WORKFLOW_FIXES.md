# BOOTFETE 2027 workflow fixes

This change covers the 15 defects and seven missing features identified in the December 2026 audit. The earlier audit describes the system before these edits. Items marked partially implemented or unverified in that audit remain separate work unless specifically covered below.

## Using the new controls

1. **Admin → Results & Forms → Registration form** lets an admin add up to 12 short questions per event. A label may contain 80 characters and an answer 300. Questions can be required. The website uses one response per registration, including team registrations. Changing a form preserves the original labels and answers for prior responses. Manual registration and Google and CSV intake keep their existing fields.
2. **Coordinator → Approvals & Roster** lets the assigned coordinator review and confirm up to 50 forwarded registrations in a transaction. Search and status changes clear the selection. Duplicate IDs count once. If any item is invalid, the whole batch rolls back. Email runs after commit and depends on mail configuration. A queued email does not establish delivery.
3. **Admin → Online Tests** creates a live test in READY or SCHEDULED status. Schedule and Reschedule use India Standard Time. The time sets the earliest permitted start. An administrator must click Start Live. Unscheduled practice can open immediately. Live tests require proctoring and terminate on strike three. Practice observations do not terminate attempts.
4. **Admin → Results & Forms → Scores & winners** and the assigned **Event Lead dashboard** allow manual scores for confirmed entries. An entry represents a solo registration or a team. Available score fields follow the scheduled rounds. Scores are nonnegative whole numbers. Leave a field blank to clear it. If someone else edits an entry, refresh before saving.
5. **Leaderboard & winners** in the student workspace shows eligible results to confirmed participants. Manual scores are ranked separately for each round. Published, completed live tests have separate individual rankings. Practice attempts and disqualified attempts are excluded. Ties share rank, so scores of 96, 96 and 88 yield ranks 1, 1 and 3. Staff select winner places explicitly. One entry can occupy each place per event.
6. **Complete event** closes registration and publishes the manual rankings and any declared winners. Resolve pending and forwarded registrations first. End or cancel all tests and publish completed live tests. Completion is final in the app. The dialog shows the chosen winners and warns if none were selected.
7. **Print / Save as PDF** opens an in-page report preview for participant rosters, test results, form responses and standings. Select **Print** and choose **Save as PDF** in the browser. The print stylesheet hides the workspace and preview controls. Reports can contain participant details. Handle those files accordingly.

## Defect trace

Paths below are relative to `backend/src/main/java/com/bhc/bootfeet` and `frontend/src` unless indicated otherwise.

| Audit IDs | Cause and repair | Main files |
| --- | --- | --- |
| D01 | Replacing all managed rounds could insert a duplicate before removing the old row. Reuse rounds by type, remove omitted rounds and protect rounds that have scores. | service/EventScheduleService.java, repository/EventRepository.java, pages/admin/AdminEventsPage.jsx |
| D02, D03, D07 | Creation could activate a future exam, READY lacked a start control and scheduling could reuse a completed test. Validate transitions under a lock, expose scheduling and require explicit start. | service/ExamService.java, pages/admin/AdminTestsPage.jsx, pages/admin/examRequest.js, pages/student/StudentDashboardPage.jsx |
| D04, D05 | A configurable limit could conflict with the three-strike rule. A fixed passing score could exceed total marks. Apply the live policy to older sessions too, validate the threshold and let the server calculate the default. | entity/ExamTest.java, service/ExamService.java, pages/admin/AdminTestsPage.jsx |
| D06 | Publication accepted unfinished exams. Require completion and final grading. Hide unpublished live scores. | service/ExamService.java, repository/ResultRepository.java, pages/admin/AdminTestsPage.jsx |
| D08, D15 | The file picker offered XLS and success messages discarded row errors. Offer CSV and XLSX, and report accepted and rejected rows. | pages/admin/AdminTestsPage.jsx, pages/eventlead/EventLeadQuestionsPage.jsx |
| D09 | Pause left answer controls and submission enabled. The API rejects writes and submission while paused. The client polls every five seconds, disables controls and retries unsaved answers after resume. | service/ExamService.java, pages/student/StudentExamPage.jsx |
| D10 | The website allowed combinations that registration validation rejected. Check event types and overlapping rounds before adding the second event. Preserve server validation. | pages/RegisterPage.jsx, pages/registrationAnswers.js |
| D11 | The team-wide member list lacked event-specific attendance. Display attendance and qualification on each event row. | pages/TeamLeadPage.jsx |
| D12, D14 | Independent schedule requests and hard-coded fallback content could disagree. Share the schedule response and use the festival metadata for the host. | pages/SchedulePage.jsx, components/landing/ScheduleSection.jsx, components/common/Footer.jsx |
| D13 | Leads could change the bank under review. Lock bank mutations and allow lead edits only before submission or after a return for changes. | service/QuestionBankService.java, repository/QuestionBankRepository.java, pages/eventlead/EventLeadQuestionsPage.jsx |

## Additional implementation files

- Forms and competition use `RegistrationFormController`, `RegistrationFormService`, `CompetitionController` and `CompetitionService`. Persistence and validation are in `Event`, `Registration`, their DTOs and repositories, and `RegistrationValidationService`.
- `CoordinatorController`, `ApprovalService` and `AdminRegistrationController` apply the existing role checks and guard completed events. Scoring and registration updates acquire the event lock before the registration lock.
- `App.jsx`, `AdminLayout.jsx`, `EventOperationsPage.jsx`, `Standings.jsx`, `EventLeadDashboardPage.jsx` and `StudentDashboardPage.jsx` provide the new navigation and results screens.
- `PrintReport.jsx`, `AdminParticipantsPage.jsx`, `CoordinatorApprovalsPage.jsx` and `AdminTestsPage.jsx` expose print previews. `frontend/vite.config.js` preserves the original host for local same-origin API requests.

## Migration and verification

[Flyway V14](../backend/src/main/resources/db/migration/V14__competition_and_registration_forms.sql) adds nullable completion and form data to events, plus form answers, prelims and finals scores and winner place to registrations. The unique key on event and winner place permits unassigned entries. No old migrations were edited. Flyway will apply the migration on a normal application startup against an eligible database. Before deployment, back up the intended database and test the upgrade against a disposable MySQL copy. Retain the existing legacy migration guard.

### Local results on 17 December 2026

| Check | Outcome |
| --- | --- |
| Maven offline package on Java 17, test profile and disposable H2 | Build succeeded. 19 passed, 0 failed, 1 optional MySQL check skipped |
| Newman with the existing Postman collection | 15 requests, 37 assertions, 0 failures |
| Frontend Node tests and Vite production build | 11 tests passed and build succeeded |
| Browser workflow | Synthetic registration and answer verified through the admin screen. The preview showed first place, 90 prelims points and 95 finals points after completion |
| Workspace verification | All 144 backend source files matched the tested copy. Git whitespace check passed |

The temporary preview initially rewrote the host and caused a 403 on browser submissions. Preserving the original host fixed that test. The browser test used an unreachable loopback mail port to prevent any real email from leaving the machine. The resulting mail failure was expected.

- `LegacyMigrationGuardTest` covers upgrading populated V13 records to V14 on H2 in MySQL compatibility mode, checking preserved data, null defaults and place uniqueness.
- `RoleAccessAndWorkflowTest` and `RegistrationValidationTest` exercise role boundaries, approvals, exam transitions, event editing, form history, scoring and completion. Newman covers the existing API collection.
- `frontend/src/pages/workflows.test.js` covers registration selection, answer filtering and exam creation. Run the frontend suite with `npm test` and build with `npm run build` from `frontend`.
- A local browser check used a synthetic participant and a temporary H2 server. It covered mixed event types, time clashes, a required question, registration, admin response review, a roster preview, confirmation, score entry, completion and winner preview.
- Real MySQL, real email delivery, external Google services, saving a native PDF file and production load were outside the local checks. The embedded browser showed the report contents and print controls.
