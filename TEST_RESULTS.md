# Test evidence

Local verification on 21–22 December 2026. All writes used test fixtures, in-memory H2 or isolated MySQL. The main Compose database was read for metadata and aggregate checks only. The current workspace has earlier uncommitted work, so results describe the working tree and do not attest the remote branch.

## Results

| Check | Outcome | What it establishes |
|---|---|---|
| Pre-fix focused regression run | 4 of 4 failed as expected | Team link reissue, leader projection, disjoint delivery replay and oversized Sheet field. All passed after changes. |
| Instrumented Java 17 clean test | 41 passed, 0 skipped | Temporary test configuration recorded patterns, handler names and status codes. 97 of 144 method/route/selector combinations reached. This is observed handler coverage, not line coverage. |
| Java 17 clean package | 43 passed, 0 skipped, JAR built | Includes two error-handler tests. Review of the logs also found a test mail mock resetting too soon. |
| Final uninstrumented clean test | **43 passed, 0 failures, 0 errors, 0 skipped** | After adding the mail completion assertion. GlobalExceptionHandlerTest 2, LegacyMigrationGuardTest 5, PrivateSeedTest 4, RegistrationValidationTest 14, RoleAccessAndWorkflowTest 18. No uncaught async mail failure in this run. The intentional generic error test logs an internal diagnostic. |
| Newman 6.2.3 | 15 requests, 37 assertions, 0 failures | Included within the Spring suite. Uses a local random port and test OTP. |
| Browser smoke | Passed within Spring suite | Chrome, actual Vite and Spring, H2, controlled mail. Visited 19 admin paths at 390, 768, 1280 and 1440 px, checked overflow, browser errors, navigation and selected actions. Includes Event Head checks. |
| Playwright experience | 7 passed | Controlled UI network cases for OTP, cooldown, errors, navigation, focus, retry, pending state and responsive behavior. These are not live integration evidence. |
| Playwright portal | 4 passed | Production-style JAR on 18027, actual isolated MySQL and Mailpit. Event information, admin persistence and export, user edit/deactivate/reactivate, student login, two warnings, third strike, review and reassignment, Event Head mobile login. Total 11 passed in 1.7 minutes with one worker. |
| Extra live local webhook exercise | Passed | Two concurrent POSTs with the same ID on the final JAR returned one import and one replay, both 200. Changed entrant and event under that ID returned 409. MySQL counted one registration, one key, one receipt and one changed-data conflict. After a host sleep and login timeout, the browser check was repeated against the saved record. Admin Participants showed the pending GOOGLE_FORM entry with zero page exceptions. |
| Frontend install and build | Passed | npm install including OTP postinstall, production Vite build, ESLint and TypeScript all exited 0. |
| Node tests and Jest | 14 and 2 passed | Includes queue ordering, failed save retention, focus loss pairing, role guard, workflow helpers, scheduling and control tests. |
| Additional local import graph | 89 entries passed | Initial esbuild sweep caught the obsolete password import. Vite's worker URL syntax was externalized for this standalone check and validated by the normal production build. |
| Schema and deployment | Passed locally | 24 successful Flyway versions, schema validation, H2 upgrade and MySQL guard, two nginx -t checks, Compose configuration, gateway response checks. |
| Dependency audits | Partial | See [security results](SECURITY_AUDIT.md). Development advisories remain. No CodeRabbit or Java vulnerability scan result. |

## Commands and isolation

- Used Java 17 from the installed JDK. The default shell runtime was newer. The project declares Java 17. The build output was redirected with temporary descriptors beside the real POM because the existing backend/target contains active configuration and the test runner. The original POM was unchanged. The temporary descriptors have been removed.
- Ran `./mvnw.cmd -f assessment-isolated.xml clean test`, `./mvnw.cmd -o -f assessment-package.xml clean package -DskipTests` for the first standalone fixture, and `./mvnw.cmd -o -f assessment-final.xml clean package` with all tests. Reran clean test after the email assertion. Enabled RUN_BROWSER and RUN_POSTMAN and configured a new empty BOOTFETE_GUARD_SCHEMA for each full run. Do not run a destructive clean against a shared target directory without isolating its contents.
- Ran `npm install --no-fund --no-audit`, `npm run build`, `npm run test`, `npm run jest`, `npm run lint`, `npm run typecheck`, `npm audit --json`, `npm audit --omit=dev --json` and separate OTP and root audit commands. The frontend test script uses node --test, so a Vitest-only run flag was omitted. The OTP project was rebuilt after updating esbuild.
- Ran `node node_modules/playwright/cli.js test qa/experience.spec.js qa/portal.spec.js --workers=1` with Chrome, test inboxes and loopback Mailpit. Never point the write-enabled portal suite at a production database.
- Ran Docker configuration, status and Nginx syntax checks, local HTTP requests, information_schema queries, aggregate integrity checks and `git diff --check`. No active deployment was replaced. The two temporary Java listeners and two test containers were stopped. The isolated MySQL container initially exceeded its stop timeout. A restart confirmed the delivery key and a longer stop completed with exit 0. Its data was retained.

## HTTP evidence

| Case | Result |
|---|---|
| Admin users, conflicts and message list | GET 200 for admin, 403 for Event Head and 401 without credentials. Student denials include admin dashboard and admin messages. |
| Admin Sheet sync | POST 401 anonymous, 403 Event Head and 400 for missing configuration as admin. An authorized Google success response remains NOT VERIFIED. |
| Registration and user creation | 201. Invalid payloads 400. Invalid/expired credentials 401. Role and resource denials 403. Missing mappings and archived link 404. Unsupported method 405. Registration and replay conflict 409. |
| Server failure | Direct exception-handler regression verifies 500 and a generic JSON body. A deployed 500 was not induced. |
| Other statuses | Observed 204, 410, 423 and 429 in integration tests. |

### Limits

The suite does not prove every action, browser, assistive technology, API consumer, production failure mode or load target. Google services, production SMTP, mobile push, concurrent exam stress, HA and the final three-replica rollout remain NOT VERIFIED. Existing browser fixtures are identified separately from real HTTP exercises. No new fake application responses were introduced.
