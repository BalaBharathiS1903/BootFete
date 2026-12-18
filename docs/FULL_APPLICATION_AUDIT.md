# BOOTFETE 2027 application audit

**17 December update.** See the [Docker retest](TESTING_REPORT.md) for MySQL, Redis, Nginx, replica, browser and Postman evidence. The earlier environment limitations below apply to the initial audit.

16 December 2026 · audit/full-application-remediation · baseline 7f2199c · PARTIAL

The working directory already contained extensive staged, unstaged, deleted and untracked work from the prior session. This review concerns that working tree. No branch push, deployment or production data access took place.

**Release blocker.** The inherited V10 migration drops historical records. Spring now stops before executing it on populated legacy tables. A data conversion plan is required for pre-V10 deployments. See [deployment readiness](DEPLOYMENT_READINESS.md).

## Workflow and evidence

| Surface | Dependencies and observations | Remaining risk |
|---|---|---|
| Public site | React Router loads landing, schedule, event, registration and status views. Vite and Nginx preserve /api. Axios strips a trailing /api from the configured origin. | Browser navigation and mobile layouts need interactive QA. Email and roll number are weak proof of identity for status lookup. |
| Authentication | Spring Security uses signed JWT issuer, audience, expiry, database user ID, current role, active flag and token version. BCrypt verifies credentials. Logout and password changes revoke the previous version. | The browser persists tokens in local storage. No refresh flow was identified. |
| Registration | Website, admin and assigned lead requests pass through RegistrationService. Forms, Sheets, CSV and conflict resolution call RegistrationValidationService. Student resolution, sorted student locks, team roster checks and active round comparisons precede registration and student-event writes. | MySQL lock semantics still need multi-instance tests. A re-registration can reuse an inactive student-event link, so historical reports should be reconciled against the registration rows. |
| Approval | Assigned lead forwards pending entries. The assigned coordinator confirms or rejects forwarded entries. Admin overrides require an audit reason. Notifications and account provisioning use database transactions and post-commit mail. | Mail acceptance and recovery after SMTP failure require external verification. Cancelled or rejected entries must be registered again to consume a slot. |
| Admin and staff | Users, role assignments, events, venues, conflicts, committee imports, audit and Excel export use the admin or event-scoped controllers. | Large lists and override/message history are unpaged. RegistrationViewMapper queries links per registration. |
| Messages | Staff scope and assignment are checked before sending. Student reads require confirmed participation. Admin history requires method-level ADMIN. | No comprehensive read-receipt or pagination workflow verified. |
| Exams | Approved banks, bank/question association, exam question membership, attempt owner, server deadlines, paused state, answer persistence, violations and results are checked in QuestionBankService and ExamService. | Concurrent submission, client reconnect and browser proctoring still need dedicated end-to-end tests. |
| Infrastructure | Java 17, Spring Boot 3.3.5, Spring Data JPA, Flyway, MySQL 8, Redis, React 18, Vite, Tailwind, Axios, Nginx and three backend services. | Compose configuration validated locally. Runtime HA, TLS, load, Redis and migration upgrades remain unverified. |

## Reported missing endpoints

The current classes declare all five handlers under com.bhc.bootfeet. The browser callers, proxy paths and security matchers agree. AdminUserController and MessagingController are untracked in the supplied working tree. A build of the earlier commit alone does not include these files. The local authenticated requests succeeded for users, conflicts and message history. The Sheets route reached configuration validation. The webhook reached secret validation and registration. No duplicate controllers were added.

The original running instance and its artifact version were unavailable. An outdated build or inconsistent replicas are plausible explanations for the static-resource messages. The exact original cause is unconfirmed. A stale local class also produced a separate HTTP 415 during testing. Recompiling from source corrected that failure. Unknown authenticated API paths return JSON 404, while authentication still takes precedence on protected paths.

See [endpoint inventory](API_ENDPOINT_INVENTORY.md), [security review](SECURITY_AUDIT.md), [Google setup](GOOGLE_INTEGRATION_AUDIT.md), [tests](TESTING_REPORT.md), [changes](REMEDIATION_CHANGELOG.md), [CodeRabbit](CODERABBIT_REVIEW_REPORT.md) and [release checks](DEPLOYMENT_READINESS.md).
