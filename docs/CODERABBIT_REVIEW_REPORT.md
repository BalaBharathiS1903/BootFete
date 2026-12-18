# CodeRabbit review

## 17 December follow-up

CodeRabbit reported 19 major frontend findings and 22 unverified observations. Changes covered router fallback context, filter and export consistency, enrollment and override state, staff form cleanup, committee selectors, partial dashboard and event loading, save locking, bank selection and review cancellation, passing marks, live monitoring and ordered answer saves. Committee writes are serialized within the page. Cross-client edits still need concurrency testing. Unverified observations are not counted as confirmed defects. Browser smoke tests cover navigation and rendering. They do not verify every edit path.

The authenticated CodeRabbit CLI 0.9.5 ran under Ubuntu on the actual working tree with `coderabbit review --agent --uncommitted --include-untracked --dir backend/src/main/java`. The first run completed with exit 0. It reported 14 major issues and 61 separate verification questions. No PR or push was made. Local dispositions below are not an approval.

## Major issues

1. **MySQL startup checks skip `jdbc:mysql+srv:` URLs.** StartupSecurityValidator.java line 52 in the reviewed snapshot. Security issue. Expanded the datasource check to include MySQL SRV variants.

2. **Concurrent first attempts can both be created.** AttemptRepository.java line 23 in the reviewed snapshot. False positive in this call path. ExamService.startOrResumeAttempt holds the parent ExamTest pessimistic write lock before it checks for attempts, even on first access. Concurrent MySQL verification remains open.

3. **Registration search drops registrations that have no team.** RegistrationRepository.java line 44 in the reviewed snapshot. Valid bug. Explicit left join for team name. Added individual registration search assertion.

4. **Concurrent approvals can assign the same student username.** ApprovalService.java line 528 in the reviewed snapshot. Valid bug. Include the persistent student ID in new portal usernames to disambiguate simultaneous same-name students. Existing names remain unchanged.

5. **Apply the configured range to public sheet sync.** ImportService.java line 145 in the reviewed snapshot. Valid bug. Reject custom range configuration on anonymous CSV rather than importing a different worksheet.

6. **Do not count ungraded or mismatched answers as correct.** ExamService.java line 708 in the reviewed snapshot. Valid bug. Only matching keyed responses count as correct. Mismatches count as wrong and unkeyed text stays ungraded. No automatic manual grade is assigned.

7. **Parse CSV records before splitting them into fields.** ImportService.java line 239 in the reviewed snapshot. Valid bug. Assemble quoted CSV records before parsing fields and reject unclosed records. Added multiline fixture.

8. **Reject an event broadcast without an event ID.** EmailService.java line 205 in the reviewed snapshot. Security issue. Explicitly require an event ID and a recognized audience. Added negative tests.

9. **Do not report a committed message as a failed save.** EmailService.java line 96 in the reviewed snapshot. Valid bug. Isolate post-commit failures and schedule recipients separately. A durable retry queue remains open.

10. **Team members get no in-app notification when email is off.** MessagingService.java line 100 in the reviewed snapshot. Valid bug. Notify linked team accounts even when email is disabled. An account is required for an in-app notification.

11. **Reject committee rows that do not match the existing user's role.** UserManagementService.java line 355 in the reviewed snapshot. Valid bug. Reject stored role or email mismatches, with a row error, before assignment.

12. **Keep the single-participant rule for individual registrations.** RegistrationValidationService.java line 139 in the reviewed snapshot. Valid bug. Enforce the individual-event roster invariant even on override.

13. **Reject event-lead submission of an already approved bank.** QuestionBankService.java line 323 in the reviewed snapshot. Security issue. Require an editable, unsubmitted bank. Added approved-bank regression.

14. **Do not give all seeded staff one shared password.** DataSeeder.java line 136 in the reviewed snapshot. Security issue. Shared fixture credentials are restricted to the test profile without prod. Compose no longer forwards the shared seed password. Rotate legacy credentials using the new admin action.

## Additional verification questions

These are unverified prompts, separate from the 14 issues. IDs refer to the CLI output order, starting at 1. Dispositions group related concerns. Runtime and rollout checks remain open where noted.

- 1, 16, 17, 21 — EventScheduleService supplies purple and venue defaults and checks size bounds. ExamService rejects an absent bank.
- 2–4, 10, 19, 22, 24, 26, 39, 47 — Existing data upgrades, historical deletion semantics, partial seeding, round replacement, venue uniqueness and exact participant update responses need dedicated regression cases.
- 5, 6, 18, 55 — QuestionBankService checks question ownership. ExamService checks for an empty bank. Test dry runs and malformed question variants separately.
- 7–9, 11–13, 40, 46 — Check the deployed frontend origin, multipart limit, obsolete OTP clients, production starter secret and Redis health, cache manager and invalidation. No current OTP request route was identified.
- 14, 41–43, 48, 53 — Import summaries supply integer counts. Password-change and replacement-token tests cover the current client. JWT role loading uses findWithRoleById. Registration DTOs reject null event IDs.
- 15, 20, 23, 25, 27–29, 49, 54 — Export now fetches team members and exercises real workbook creation. Attempts use a transactional parent lock. Check non-MCQ restoration, detached access and result details under MySQL.
- 30, 44, 45, 56, 57 — Role/email mismatches rejected. Race tests for competing staff assignments and simultaneous committee imports remain open.
- 31–38, 52, 58 — Guard empty confirmation rosters, active coordinator presence and timestamps. Reset qualification and attendance when leaving confirmed state. Post-commit submission errors are logged. Verify rejection delivery, SMTP recovery and notifications manually.
- 50, 51, 59–61 — Overrides use transactional AuditService, inactive links cannot be directly reactivated, and Team.members orders the leader first. Retaining the original team code on conflict retry still needs review.


## Second review

The same CLI scope completed a second time with exit 0. CodeRabbit raised one major and nine minor issues, plus 22 verification questions. These were reviewed separately from the first run. The changes below were made after the review. No approval is implied.

1. **minor · Include the supported methods in the 405 response.** GlobalExceptionHandler.java line 81. Valid HTTP bug. Return supported methods in Allow and check the response in MockMvc.

2. **minor · Identify admin overrides correctly in student emails.** EmailService.java line 155. Valid wording bug. Approval and rejection emails no longer name the decision maker.

3. **minor · Count only currently eligible students when calculating `notStartedCount`.** ExamService.java line 307. Valid monitor bug. Intersect joined students with the currently confirmed roster.

4. **minor · Do not record a rejection email as sent before delivery.** ApprovalService.java line 453. Valid status bug. Record requested rejection emails separately and wait for successful SMTP submission.

5. **minor · Do not promise disqualification in practice mode.** ExamService.java line 609. Valid practice-mode bug. Report detected behavior without promising termination.

6. **minor · Do not mark approval notes as sent by email.** ApprovalService.java line 380. Valid status bug. Approval notes stay in the portal and are no longer marked as emailed.

7. **minor · Limit recent violations in the repository query.** ExamService.java line 318. Performance issue. Query the five most recent violations rather than loading the full history.

8. **minor · Distinguish requested email from successful delivery.** MessagingService.java line 164. Valid status bug. Track requested delivery separately. Asynchronous workers set sentViaEmail only after all targeted SMTP submissions succeed. SMTP acceptance does not guarantee inbox delivery.

9. **major · Keyless written and coding answers can store a final failing outcome.** ExamService.java line 708. Valid grading bug. Pending manual review hides the score and pass state. Admins can review answers without keys, assign full or zero marks and record the decision in the audit trail. The result is recalculated under a lock.

10. **minor · Normalize question types with `Locale.ROOT`.** QuestionBankService.java line 425. Valid locale bug. Use Locale.ROOT for question type normalization.

Additional questions covered result masking, saved answers, CSV records, staff onboarding, registration consistency and notification outcomes. Attempt writes now lock the parent attempt. An integrity exception can no longer fall through to a second save in a rollback-only transaction. V10 is guarded before legacy tables are dropped. A rollback preview and local webhook delivery tests were added. Outstanding checks include simultaneous cross-event provisioning, private Google transport failures, duplicate OPEN conflicts on failed webhook retries, assignment/import races and recovery after an SMTP outage. The last grading and delivery changes have local checks only.

### Backend follow-up on 17 December

CodeRabbit completed the backend Java review with one major and two minor findings. All three were addressed in the working tree. The review also returned 21 unverified observations. There was no post-fix approval.

- ApprovalService, EmailService and RegistrationRepository now bind delivery to the confirmation timestamp at MySQL microsecond precision. A worker checks the current status and timestamp before each send and updates the sent flag only for the same confirmation. A message already handed to SMTP cannot be recalled.
- AdminRegistrationController records the authenticated actor, source, row and conflict totals for successful CSV and Sheets runs and previews. The controller uses the existing AuditService. Admin endpoints require the ADMIN role. A failed import does not produce a completion record.
- EventScheduleService rejects duplicate venue names on rename using the same case-insensitive lookup as creation, excluding the current venue.

RoleAccessAndWorkflowTest covers stale mail suppression, duplicate venue rejection and attribution of both CSV previews and imports. The existing approval workflow verifies current confirmation delivery with a mock sender. The test suite passed after the changes. The Redis readback test, versioned keys and concurrent webhook check also address questions raised in the unverified observations. Remaining investigation includes cross-client assignment races, callback timing during external outages, student eligibility changes during exams and credential recovery following SMTP failure.
