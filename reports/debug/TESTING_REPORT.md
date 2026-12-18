# Test evidence · 17 December 2026

| Check | Observed result |
|---|---|
| Root npm run dev | Vite 7.3.8 served HTML referencing /src/main.jsx on localhost:5173. Temporary server stopped. |
| npm test | 6 passed, 0 failed, 0 skipped. Client, portal guard and exam answer queue. |
| npm run build | Passed after final import change, 15.27 s |
| Java 17 Maven wrapper offline test, RUN_POSTMAN=true | 18 discovered, 17 passed, 0 failures or errors, 1 skipped. Fresh output via temporary POM differing only in build directory. Log in backend/target/recheck17.log. |
| Newman via localPostmanCollection | 15 requests and 37 assertions, zero failures. Included in Java total. Loopback H2 server. |
| Playwright against existing Docker stack | First admin navigation timed out at 45 s. Full retry finished with issues [] including 14 render checks. This does not establish the cause of the timeout. |
| Gateway health | Application, MySQL and Redis returned UP |
| MySQL legacy guard | Skipped because an isolated empty test schema was not supplied |
| npm audit | Blocked by registry connectivity |

Browser paths were /, /events, /schedule, /register, /status, then admin login and /admin, /admin/events, /admin/participants, /admin/conflicts, /admin/users, /admin/tests and /admin/audit-logs. Mobile repeated users and events at 390 × 844. The existing local runner is backend/target/bfcheck16/smoke.cjs. External requests were blocked. Docker images were not rebuilt. Browser runs did not exercise every form, event detail, student, coordinator or event lead view.

The shared import tests at RoleAccessAndWorkflowTest.java:640–713 exercise preview without persistence, one import and two conflicts, CSV and Forms. The expected name, register number, college, department, year, email, phone and selected events are mapped in the import flow. Live Google Form submission, delivery retries through Apps Script, private Sheets access, worksheet selection and real SMTP delivery remain unverified. No live messages were sent by the audit.
