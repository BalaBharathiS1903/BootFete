# R04 · API, frontend and accessibility

**IN_PROGRESS.** Use the [144-row inventory](../API_INVENTORY.md) for methods, selectors, DTOs, roles, primary persistence actions and consumers. The original 97 matched combinations and 47 NV entries refer to handler dispatch. This pass added an enumeration of actual Spring mappings. Anonymous requests against 128 protected combinations returned 401. These denials occur before handler execution. They do not fill the positive coverage gap.

- Unmatched direct UI callers include analytics, override log filtering, the legacy admin login, form responses, YAML documentation, older participant PUT/DELETE, toggle-active, auth/me, head bulk confirmation and export, student results and the two short OTP aliases. API-only, old-client and operational uses are possible. No endpoint was removed. The application uses the shared records editor, exam control actions and dashboard summaries on several equivalent screens.
- The admin users, conflicts and all-messages GETs distinguish anonymous, unauthorized Head and authorized Admin. Sheet sync is a POST and returns a configuration error without an ID. Error tests verify unknown resources, generic handler output and no trace on missing history. A generic exception is exercised at handler level only. The app uses stateless Authorization headers, disabled CSRF and configured CORS origins. A rejected unknown origin is tested. Reassess CSRF before introducing cookie authentication.
- Spring suites exercise OTP, invalid claims, enrollment, registration decisions, assignments, question files, exam lifecycle, messages and audit workflows. Chrome smoke visits 19 admin paths across widths of 390, 768, 1280 and 1440. The standalone browser suite covers focus, Escape, OTP, loading, errors, retry, responsive navigation, persistence across refresh, downloads, student access and proctor review. Controlled network scenarios and live local cases have different evidence.
- The earlier isolated 500 diagnostic should produce an error log in tests. Controlled client errors must not return Java stack traces. No server failure was deliberately induced in the current user environment.
- Remaining sign-off includes deeper response and persistence checks, keyboard order and announcements in all dialogs, screen-reader review, destructive action cancellation, real Google states and additional browser engines. A full accessibility certification or a complete consumer traffic inventory is unavailable.

## Executed regression

The isolated clean Maven quality build ran 47 tests with zero failures, errors or skips. The nested Newman suite recorded 37 passing assertions on 15 requests. The Java coverage report counted 4,098 of 5,196 lines (78.9%), 1,430 of 2,466 branches (58.0%) and 22,168 of 28,986 instructions (76.5%). Swagger JavaScript and CSS responses are covered. After the audit-log cleanup the role and workflow class reran with 21 passing tests and one skipped because RUN_POSTMAN was unset. The previous full run included that test.

Chrome Playwright passed 11 of 11 in 4.1 minutes using one worker. Seven cover controlled client states. Four exercise the local portal including responsive public flows, persistent admin changes, account edits, three strikes and replacement, and mobile Event Head login. Tests used a local mail sink and synthetic data. Other browser engines, a screen reader and the full positive operation matrix are still pending.

The final candidate reran all 22 role and workflow cases with no skips or failures, including all 37 Newman assertions and the two-caller submission test. SpotBugs again reported 201 priority 2 and no priority 1 findings. Counts across the different builds overlap and must not be added.

## Supplemental checks on the patched MySQL lab

The original NV flag records an earlier run. The follow-up obtained success responses for all 47 previously unobserved combinations. Three came from the cross-node workflow and 44 from the supplementary authenticated HTTP checks. These are response-status observations across multiple runs. They do not turn the 97 prior dispatch observations into 144 fully validated contracts. In particular, a successful push unsubscribe is not a push delivery test.

All edits, cancellations, message operations, archives and role changes used newly created lab fixtures. The test-only message was restricted to the simulated Event Head with email disabled. The legacy login and short verify route both used one-time codes from the local mail sink. The first conflict assertion compared a mixed-case number to the normalized uppercase register number. After correcting the fixture comparison a new synthetic delivery was accepted, its changed selection returned 409, the matched conflict was dismissed and its DISMISSED status was asserted. A local connection timeout to the mail sink in the restricted test shell was resolved by running the test with approved loopback access.

| Method | Original pattern | Observed HTTP |
|---|---|---|
| GET | `/api/admin/analytics` | 200 |
| POST | `/api/admin/auth/login` | 200 |
| POST | `/api/admin/conflicts/{id}/resolve` | 200 |
| DELETE | `/api/admin/events/{id}` | 200 |
| GET | `/api/admin/events/{id}/form` | 200 |
| GET | `/api/admin/openapi.yaml` | 200 |
| DELETE | `/api/admin/question-banks/{id}` | 200 |
| GET | `/api/admin/question-banks/{id}` | 200 |
| PUT | `/api/admin/question-banks/{id}` | 200 |
| POST | `/api/admin/question-banks/{id}/import` | 200 |
| DELETE | `/api/admin/question-banks/{id}/questions/{questionId}` | 200 |
| PUT | `/api/admin/question-banks/{id}/questions/{questionId}` | 200 |
| PATCH | `/api/admin/question-banks/{id}/reject` | 200 |
| PATCH | `/api/admin/question-banks/{id}/request-changes` | 200 |
| POST | `/api/admin/registrations` | 201 |
| DELETE | `/api/admin/registrations/{id}` | 204 |
| PUT | `/api/admin/registrations/{id}` | 200 |
| PATCH | `/api/admin/registrations/{id}/check-in` | 200 |
| PATCH | `/api/admin/registrations/{id}/confirm` | 200 |
| PATCH | `/api/admin/registrations/{id}/qualify` | 200 |
| DELETE | `/api/admin/students/{id}` | 200 |
| DELETE | `/api/admin/tests/{id}` | 200 |
| PUT | `/api/admin/tests/{id}` | 200 |
| GET | `/api/admin/tests/{id}/results` | 200 |
| PATCH | `/api/admin/tests/{id}/toggle-active` | 200 |
| PUT | `/api/admin/users/events/{eventId}/assign-roles` | 200 |
| PATCH | `/api/admin/users/{id}/toggle-active` | 200 |
| POST | `/api/admin/venues` | 201 |
| DELETE | `/api/admin/venues/{id}` | 204 |
| POST | `/api/auth/logout` | 2xx |
| GET | `/api/auth/me` | 2xx |
| DELETE | `/api/auth/push` | 204 |
| DELETE | `/api/auth/records/messages/{id}` | 200 |
| PUT | `/api/auth/records/messages/{id}` | 200 |
| GET | `/api/event-lead/conflicts` | 200 |
| POST | `/api/event-lead/events/{eventId}/complete` | 204 |
| PUT | `/api/event-lead/events/{eventId}/entries/{id}` | 204 |
| GET | `/api/event-lead/question-banks` | 200 |
| DELETE | `/api/event-lead/question-banks/{id}` | 200 |
| GET | `/api/event-lead/question-banks/{id}` | 200 |
| PUT | `/api/event-lead/question-banks/{id}` | 200 |
| DELETE | `/api/event-lead/question-banks/{id}/questions/{questionId}` | 200 |
| PUT | `/api/event-lead/question-banks/{id}/questions/{questionId}` | 200 |
| PATCH | `/api/event-lead/registrations/{id}/cancel` | 200 |
| GET | `/api/messages/registration/{registrationId}` | 200 |
| GET | `/api/student/attempts/{attemptId}/status` | 2xx |
| POST | `/auth/verify-otp` | 200 |
