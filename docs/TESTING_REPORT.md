# BOOTFETE testing report

## Docker retest on 17 December 2026

This run supersedes the earlier environment limitations below. The isolated Compose project used loopback port 18081, a dedicated volume, a separate schema per Maven run and separate Redis databases. No production credentials or participant records were used.

| Check | Result |
|---|---|
| MySQL 8.0.46 | All 13 migrations and Hibernate validation passed on an empty schema. The legacy guard fixture passed separately on MySQL and H2. |
| Redis 7.4.12 | The first run silently skipped writes to all three caches. Typed JSON serializers fixed this. A new test compares cached DTO lists to service results. The proxy run recorded 15 hits and three misses before registration. The active count changed from zero to one after registration and replay. |
| Backend | All 17 JUnit tests passed with no skips after the CodeRabbit fixes, including workflow and registration tests and the Postman collection. |
| Postman | Newman executed the repository collection on loopback through Nginx. All 15 requests and 37 assertions passed, including expected negative responses. The connected Postman workspace had no saved collection. |
| Proxy and replicas | Nginx configuration passed. Three replicas reported database and Redis UP with identical JAR hashes. Eight public reads returned HTTP 200 while one replica was stopped. It was restarted. |
| Admin | First-login restrictions, password rotation, old-token rejection, repeated authenticated reads and a filtered XLSX download passed. |
| Frontend | Six Node tests passed, including concurrent answer saves and retry. The production image built. Headless Chrome rendered five public pages, signed in, opened seven admin pages and revisited users and events at 390 px width. No page errors or local HTTP failures were reported. |
| Limits | Chrome blocked external requests. Live SMTP, live Sheets and Forms, migrations from a populated legacy database, full browser interactions for every role, sustained load and production deployment remain unverified. |

## Initial run on 16 December

16 December 2026 · Windows · Java 17 · Maven 3.9.9 · Spring Boot 3.3.5 · isolated test profile

| Check | Result | Evidence and scope |
|---|---|---|
| Fresh backend compilation and tests | PASS | 14 JUnit tests passed with zero failures, errors or skips. One migration guard test, seven registration tests and six workflow tests. The last group includes the Newman run. |
| Backend packaging | PASS | Separate fresh Maven package succeeded. The executable JAR contains AdminUserController, AdminRegistrationController, MessagingController, IntegrationController, the migration guard, V12, V13 and prod settings. application-test.yml was absent. |
| Flyway and Hibernate | PASS on H2 | All thirteen migrations applied to an empty MySQL-mode database and Hibernate schema validation succeeded. A separate V9 fixture with a legacy event was blocked before V10 and retained its venue. |
| Postman | PASS | 12 requests, 31 assertions, no failures, exit 0. Newman ran on real loopback HTTP against a random-port Spring server, H2 and a mocked mail sender. |
| React tests and build | PASS | Four Node tests passed for session replacement, public/protected bearer handling, 401/403, errors, role destinations and route guards. Vite production build succeeded. Guard rendering via MemoryRouter raises React server rendering layout effect warnings. This does not test an interactive browser. |
| Frontend dependencies | PASS | npm ci in an isolated copy. Router 6.30.6 tree initially had one high and one moderate finding. Installed 7.18.7 and ran npm audit again with zero findings. |
| Compose | PASS for configuration | docker compose config --quiet exited 0 with ephemeral required parameters. Docker Desktop Linux engine unavailable. No running stack test. |
| Backend dependency scan | NOT TESTED | Snyk 1.1309.1 returned exit 2 requesting snyk auth. Semgrep and OWASP Dependency-Check CLI were NOT INSTALLED on PATH. |
| External systems | NOT TESTED | MySQL 8, real Redis, Nginx traffic distribution, SMTP delivery, live Google APIs, browser proctoring and production endpoints. |

## Defects reproduced and regressions

The inherited baseline ran eight tests. Seven passed. The missing-secret webhook returned 400 instead of 401 under MockMvc. A subsequent incremental run exposed an unusable compiled GoogleFormRequest without a canonical constructor. The tests were rerun from a fresh output directory using a temporary POM identical except for build output. The temporary POM was removed. Tests verify the secret check, invalid body and email, event mismatch, team and time conflicts, duplicate submission, receipt rollback and replay. A Sheets API values fixture and CSV upload exercise duplicate/invalid rows, multiline cells, dry-run rollback and real import. Missing sheet configuration is an expected 400.

Other checks cover duplicate registration, active limits, back-to-back and overlapping rounds, team conflicts, rejected and cancelled slot release, five concurrent registration requests for a pre-existing student, admin/lead/coordinator/student permissions, expired and incorrect role claims, password rotation and old-token rejection, message history, staff-only messages excluded from team pages, exports, search, approved-bank submission, exam attempt and violation behavior, manual grading permissions and duplicate grading rejection, rejected duplicate approval and audited overrides. Tests use simulated identities. Fault injection against real databases and full mail retry behavior remain open.

## Reproduce locally

Use a disposable checkout with the full working sources, Java 17, Node 20.19+ or a compatible newer release, and npm. Run the following PowerShell commands from the repository root. Clean builds must happen before installing Newman into the ignored build directory.

```powershell
Set-Location backend
.\mvnw.cmd clean test-compile
npm install --prefix target/postman-runner --no-save --ignore-scripts newman@6
$env:RUN_POSTMAN='true'
.\mvnw.cmd test
Set-Location ../frontend
npm ci
node --test src/api/client.test.js src/components/admin/ProtectedRoute.test.js
npm run build
npm audit
```

The Postman plugin returned no collection in the accessible workspace. Its API does not run collections against this machine's localhost. [Saved collection](../postman/BOOTFETE.postman_collection.json) and [local runner](../postman/run.cjs) remain in the checkout. The integration test supplies ephemeral environment variables. Use only the isolated profile because the collection creates a synthetic registration. Do not publish test logs containing headers. RUN_POSTMAN is optional for normal Maven runs and required to reproduce the HTTP assertions.

See [security findings](SECURITY_AUDIT.md), [CodeRabbit dispositions](CODERABBIT_REVIEW_REPORT.md) and [release checks](DEPLOYMENT_READINESS.md).


## Replica verification before the last backend review

After the readiness change the Maven package passed all 15 tests and the embedded 37 Postman assertions again. The runtime stage used this exact package. All three containers matched SHA-256 `2fc9bd75e6922996195afdc79d66fd917fe016618ef204846b625af4f4ad958d`. The rotated admin login survived restart. A repeat proxy run passed all 37 assertions, updated the active registration count from one to two and returned an XLSX file. Chrome repeated the same route checks without local HTTP or page errors.

Three concurrent requests with one delivery ID returned HTTP 200 and increased the active count by exactly one. When the isolated Redis service was stopped, health reported SQL UP and Redis DOWN, and the events endpoint still returned HTTP 200. After restart, Redis reported UP again.

## Final build after CodeRabbit fixes

The final Maven suite passed 17 tests with no skips. A separate run of LegacyMigrationGuardTest passed both the original H2 case and an additional MySQL case. The latter used an empty disposable schema on loopback port 13316, seeded a V9 event, verified a V10 refusal and read the original venue back. This is a preservation check, not a data conversion. The opt-in case requires BOOTFETE_GUARD_SCHEMA matching test followed by ten lowercase hexadecimal characters, and SPRING_DATASOURCE_PASSWORD for bootfeet_app.

The final SHA-256 was ac529fe95997e92a77024b46d59f7d90edde219b297ce542a62756f8cd184954 on the host and all three Docker replicas. All reported database and Redis UP. The 15 requests and 37 assertions passed again through Nginx. Debugging registrations increased from three to four, the filtered export returned HTTP 200 and 4,281 bytes, and the Chrome checks recorded no issues.

See [Postman instructions](../postman/README.md) and the [review report](CODERABBIT_REVIEW_REPORT.md).
