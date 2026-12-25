# BOOTFETE 2027 — REST API Documentation

All protected endpoints accept `Authorization: Bearer <JWT>`. Roles enforced strictly via Spring Security + method/service guards (`ADMIN`, `EVENT_HEAD`, `STUDENT`). Zero payment endpoints exist.

---

## 1. Public Endpoints (`/api/public`)

| Method | Path | Request Body / Params | Response & Notes |
|---|---|---|---|
| `GET` | `/api/public/events` | — | List of open events with rounds, venues, team sizes, and active counts. |
| `GET` | `/api/public/schedule` | — | `{ festDate, lunchBreak, rounds, venues }` cached in Redis (`schedule` cache). |
| `POST` | `/api/public/registrations` | `{ name, registerNo, college, department, year, email, phone, eventIds, teamName?, teamCode?, members? }` | Runs `RegistrationValidationService` atomically; creates `PENDING` registrations + returns `{ registrations, teamCode, teamAccessToken, teamPagePath }`. Conflict HTTP `409` messages: `"Already registered for this event"`, `"Maximum 2 events allowed"`, `"<Name> clashes with <Event> (10:30-11:45)"`. |
| `POST` | `/api/public/registrations/history` | `{ email, registerNo }` | Returns participant registrations, round venues/timings, confirmation status and finalist flag. The receipt holds the private team link. |
| `GET` | `/api/public/teams/{accessToken}` | — | Bearer-link Team Lead workspace (`members`, `registrations`, `messages`) with zero login required. |

## 2. Authentication (`/api/auth`, `/api/admin/auth`)

| Method | Path | Role | Purpose |
|---|---|---|---|
| `POST` | `/api/auth/send-otp` | Public | Send `{ email }`. The response is identical for unknown addresses. Resend after 30 seconds. All send routes share a limit of 30 requests per IP in 10 minutes. The Compose deployment trusts the nginx IP header only on its private backend network. Keep APP_AUTH_TRUST_NGINX disabled for directly reachable servers. |
| `POST` | `/api/auth/verify-otp` | Public | Exchange `{ email, otp }` for a JWT. Codes expire in five minutes. Five wrong attempts lock verification for 15 minutes. |
| `POST` | `/api/auth/login` | Public | Exchange `{ username, otp }` for `{ token, username, role, userId }`. |
| `POST` | `/api/admin/auth/login` | Public | Dedicated Admin sign-in endpoint. |
| `POST` | `/api/auth/logout` | Authenticated | Increments `token_version` so existing JWT tokens are invalidated immediately. |
| `POST` | `/api/auth/otp` | Public | Request or resend a code with `{ username }` using email or User ID. |
| `GET` | `/api/auth/me` | Authenticated | Returns active principal metadata. |

## 3. Integrations (`/api/integrations`)

| Method | Path | Header | Purpose |
|---|---|---|---|
| `POST` | `/api/integrations/google-form` | `X-FORM-SECRET` | Processes Google Apps Script submissions through `RegistrationValidationService`. Clashes / >2 limit rows are persisted into `registration_conflicts` and returned cleanly. |

## 4. Event Head Portal (`/api/event-lead`, Role: `EVENT_HEAD`)

Strictly scoped to the authenticated Event Head's **single assigned event** (`403 Forbidden` on any other event).

- `GET /api/event-lead/dashboard` — Event summary, schedule, coordinator name, counts.
- `GET /api/event-lead/registrations?status=` — Event registrations + team rosters.
- `POST /api/event-lead/registrations/manual` — Manual entry routed through `RegistrationValidationService` (`source = MANUAL`).
- `PATCH /api/event-lead/registrations/{id}/approve` confirms a pending entry and queues confirmation email after commit.
- `PATCH /api/event-lead/registrations/{id}/reject` accepts a reason and optional notifyStudent flag, releases the slot and records the decision.
- `PATCH /api/event-lead/registrations/{id}/cancel` — `{ reason? }` moves to `CANCELLED`, frees limit & time slots.
- `PATCH /api/event-lead/registrations/{id}/qualify` — `{ qualified: true|false }` marks `CONFIRMED` finalist on `student_event`.
- `GET /api/event-lead/conflicts` — View `OPEN`/`RESOLVED` import conflicts for assigned event.
- `GET|POST /api/event-lead/question-banks`, `POST /{id}/questions`, `POST /{id}/import`, `POST /{id}/submit`.

## 5. Event Head results and reviews

- `GET /api/event-lead/tests` lists assigned event tests. `GET /api/event-lead/tests/{id}/results` checks ownership before returning scores.
- `GET /api/event-lead/retests?page=0` lists disqualified attempts for the assigned event. `POST /api/event-lead/retests/{id}` accepts a required reason of up to 1000 characters. A duplicate request returns 409. Only Admin can issue the final decision.
- `GET /api/event-lead/registrations/export` exports the assigned event with masked phone numbers. `POST /api/event-lead/registrations/bulk-confirm` approves up to 100 IDs in one transaction.

## 6. Messaging (`/api/messages`)

- `POST /api/messages` — `{ eventId, registrationId?, recipientScope [EVENT_HEAD|STUDENT|EVENT_STUDENTS|ALL], subject?, body, sendEmail? }`. Enforces strict cross-event isolation for `EVENT_HEAD`.
- `GET /api/messages/registration/{registrationId}` — Per-registration thread.
- `GET /api/messages/event/{eventId}` — Event-wide thread.
- `GET /api/messages/admin/all` (`ADMIN` only) — Global message audit list.

## 7. Admin Control API (`/api/admin`, Role: `ADMIN`)

The event editor sends `staffCoordinatorName` as plain text, `eventHeadUserId` as a nullable account assignment and `price` as 150 when supplied. This represents the one-time registration cost per participant across all events. The API does not process or verify payments. User creation is limited to EVENT_HEAD. Omit username to allocate a User ID automatically. ADMIN_EMAIL controls the sole administrator.

- `GET /api/admin/dashboard` includes non-archived team and student totals, confirmed participant check-ins, the latest five registration summaries and the existing event counts. `GET /api/admin/analytics` is unchanged.
- `GET /api/admin/registrations?view=teams` returns non-archived team rosters and event statuses without contact details or team access tokens. Omit the view parameter for the existing paginated registration list.
- `GET /api/admin/students` adds structured `participation` records with event name, team code, status and check-in flag.
- `PATCH /api/admin/registrations/{id}/check-in` accepts a boolean `checkedIn`. Repeating the current state returns 409. This action applies to all confirmed members of the registration.
- **Events & Venues:** `GET|POST /api/admin/events`, `PUT|DELETE /api/admin/events/{id}`, `PATCH /api/admin/events/{id}/toggle`, `GET /api/admin/events/venue-warnings`, `GET|POST|PUT|DELETE /api/admin/venues/{id?}`
- **Registrations & Overrides:** `GET|POST /api/admin/registrations`, `PATCH /api/admin/registrations/{id}/confirm`, `PATCH /api/admin/registrations/{id}/override` (`{ targetStatus, reason }`), `PATCH /api/admin/registrations/{id}/qualify`, `GET /api/admin/registrations/export`
- **Imports & Conflicts:** `GET /api/admin/conflicts`, `POST /api/admin/conflicts/{id}/resolve` (`{ action: RETRY|OVERRIDE|DISMISS, reason? }`), `POST /api/admin/import/csv`, `POST /api/admin/import/google-sheet`
- **Users & Role Matrix:** `GET|POST /api/admin/users`, `PUT /api/admin/users/{id}`, `PATCH /api/admin/users/{id}/toggle-active`, `PUT /api/admin/users/events/{eventId}/assign-roles`
- **Audit Logs & Broadcast:** `GET /api/admin/audit-logs`, `GET /api/admin/audit-logs/overrides`, `GET /api/admin/email/status`, `POST /api/admin/email/broadcast`
- **Tests & Question Banks:** `/api/admin/question-banks/**`, `/api/admin/tests/**` (`start`, `pause`, `resume`, `end`, `cancel`, `publish-results`, `live-monitor`, `results`)

## 8. Participant Exam Portal (`/api/student`, Role: `STUDENT`)

- `GET /api/student/dashboard` — Own pending registrations, confirmed events, round timings, eligible tests, published results, notifications.
- `POST /api/student/tests/{testId}/start` — Starts/resumes locked attempt (`DISQUALIFIED` / completed checks).
- `GET /api/student/attempts/{attemptId}/status` — Server clock sync & status check.
- `PUT /api/student/attempts/{attemptId}/answer` — Auto-save MCQ or coding text `{ questionId, selectedOption, answerText }`.
- `POST /api/student/attempts/{attemptId}/submit` — Evaluates & locks result (hides LIVE scores until `resultsPublished`).
- `POST /api/student/attempts/{attemptId}/violations` — Records anti-cheat event; gives 2 warnings, disqualifies & terminates attempt on strike 3.

## 9. Management and review

- `PUT|DELETE /api/auth/records/entries/{id}` updates notes or a team name, or cancels the entry. Students can manage only their own pending registration. Event Heads require assignment.
- `DELETE /api/auth/records/teams/{id}` archives a team and its active entries for admin.
- `PUT|DELETE /api/auth/records/messages/{id}` edits or archives a portal message for the authorized author or admin.
- `GET /api/admin/head-access` lists head invitation states. `POST /api/admin/head-access/{id}` invites the assigned head by event ID.
- `GET /api/admin/tests/retests?page=0` lists disqualifications. `POST /api/admin/tests/attempts/{id}/decision` takes a decision and explanation. RESTORE reserves a replacement, CONFIRM upholds disqualification and REASSIGN uses a destinationId.
- `PATCH /api/admin/registrations/{id}/confirm` confirms pending entries, provisions IDs and schedules confirmation mail after the transaction commits.

Consult `GET /api/admin/openapi` for current request schemas.
