# BOOTFETE 2027 security review

Scope covers local source, isolated role and workflow tests, npm metadata and loopback service checks. No external penetration testing or production credentials were used. Severity reflects observed impact in these workflows. No critical issue was confirmed. Three high-priority flaws were corrected in source. See [issue evidence](BUGS_AND_FIXES.md).

## Access boundaries

| Boundary | Controls and evidence | Residual risk |
|---|---|---|
| OTP and JWT | Spring Security stateless bearer filter checks a signed JWT, issuer, audience, expiration and current user state. The default lifetime is 86,400,000 ms. Logout increments token version. Tests reject expired, altered and mismatched claims. There is no refresh endpoint. | Tokens exist under current and compatibility localStorage keys. Script execution on the origin could read them. Keep third-party script access minimal and test CSP before enforcing it. |
| Secrets and login | BCrypt hashes OTP codes. The mail flow supplies a short-lived credential, with resend cooldown, attempt limits, IP limits, single use and lockout. Password generation is absent from user creation responses. Prod enables strong JWT checks and rejects root DB access. | Restrict seed, service account, logs, environment and inbox access. Do not log OTPs, webhook bodies or Authorization headers. A secrets scanner and complete Git history review were not run. |
| Administrative writes | Admin paths require ADMIN except the login flow. The all-messages route adds a method-level admin check. Event Heads are scoped by assignment. Student reads require enrollment or attempt ownership. Students can change only their own eligible pending entries. | Coverage is selective. Check the NV rows in [API inventory](API_INVENTORY.md) before release. |
| Public and team pages | New website team receipt returns the link. Reuse returns the team code only. Matching member history reports that student's status and excludes the link. The team page requires the link, checks archiving and filters messages. | A team link is a transferable secret. Authorized holders can see roster information. Links can remain in history and old logs. Review access to historical logs and rotate affected links with an owner-approved process if exposure is confirmed. Email and register number lookup is weaker than OTP. |
| Google intake | FormSecretFilter validates X-FORM-SECRET before handling the POST. V24 claims delivery ID and payload hash in the same transaction as registration. Changed data under an accepted key is rejected. | Legacy callers can omit the delivery header. Manage secrets in Script Properties. Reconcile submissions by receipt when retrying after failures. |
| Exam | The server verifies ownership, eligibility, test state, time and attempt closure. Live tests require three strikes. Attempts are locked for writes. Two warnings precede termination and persisted review. | Browser event detection is best effort. Focus pairing prevents delayed duplicates in a tab. There is no server incident key for independently repeated POSTs. Do not automatically retry a violation POST. |
| CORS and CSRF | Configured frontend origin or local fallback list, explicit methods and headers, credentials allowed. CSRF is disabled for stateless header authentication. | Check exact production origin, HTTPS and proxy trust. Reassess CSRF before adding ambient cookie authentication. |
| Logging | Main Nginx uses a request format without URLs. Static Nginx now avoids access logs and sets no-referrer. Audit events include imports, role changes, registration operations and proctor decisions. A generic exception produces a fixed JSON 500 body. | Error logs and application traces still need retention, redaction and access controls. Unusable response streams go to debug. Audit completeness and immutability have not been certified. |

## Data boundaries

- Repository methods use JPA and parameterized operations on the examined identity, roster, form and exam paths. The receipt inserts and lookups use bound values. This is a defensive review of the code paths, without any claim of complete SQL injection coverage.
- The browser uses React rendering and the email HTML builder escapes body content. Preserve plain rendering of submitted text and treat spreadsheet exports as untrusted input. Independent XSS, spreadsheet formula and content security policy coverage is incomplete.
- Spring multipart limits are 5 MB per file and per request. Question imports accept CSV/XLSX and use the question validation path, including head assignment. Registration CSV and Sheets support previews. A compressed file size limit alone does not measure expanded workbook memory. Exercise large workbooks in an isolated performance environment.
- Google form and DTO fields now have storage bounds. Blank Sheets cells are normalized and malformed shapes or ambiguous required columns fail early. Files with very large member lists, Unicode case expansion and extreme conflict payload sizes still need boundary tests.
- No new passwords, real seed records, access tokens, shared secrets or private payloads are included in these reports. Keep ignored build and test logs local. Reports provide synthetic outcomes only.

## Tools and dependency evidence

| Tool | Observed result or next configuration |
|---|---|
| npm audit | Root package, frontend production and OTP production returned zero advisories. OTP full audit moved from one low to zero after esbuild 0.27.7 → 0.28.2. Main frontend full audit reports 18 moderate dependency entries, zero low, high and critical. These entries trace to five glob/minimatch advisories in development tooling, including Jest. They are not 18 independent runtime defects. |
| ESLint, TypeScript, Playwright | Installed and executed. Root ESLint 10 and frontend ESLint 9 have separate scopes. Use the frontend lint script. |
| Prettier | No configured project check found. Add a pinned local dev dependency and targeted check script after agreeing on formatting. |
| JUnit Jupiter, Mockito, Newman | Executed via Spring Boot tests and Newman 6.2.3. The Postman desktop application was not needed. |
| SpotBugs, Checkstyle, JaCoCo | No configured Maven executions found. Add pinned compatible plugins to a CI verification profile. Start with XML reports and a reviewed baseline, then enforce selected checks. No line coverage percentage is available. |
| OWASP Dependency-Check | No configured runner found. Add a pinned Maven plugin, a protected NVD API key and a cached data directory in CI. Java library risk remains unverified. |
| Snyk, Semgrep | No configured CLI detected. Pin organization-approved CI versions, use reviewed rules and approved credentials. Do not send private sources without authorization. |
| CodeRabbit CLI 0.9.9 | Installed and authenticated. Automatic approval review rejected `coderabbit review --agent -t uncommitted` because it would upload private source diffs to a third party without explicit authorization for that transfer. No source was submitted and there is no CodeRabbit result. Explicit permission to share that diff with CodeRabbit is required before retrying. |

The npm advisory identifiers are GHSA-3g3m-2fjr-6pw4, GHSA-qxr8-q827-836c, GHSA-c6wh-w8c3-cv3g, GHSA-g3hv-75wg-m249 and GHSA-c859-jr93-m5j4. npm proposed a Jest change outside the declared range. A forced downgrade or incompatible override was not applied. Avoid externally supplied filesystem patterns in CI. Upgrade the dependent tools together, rerun all suites and recheck the full audit. The OTP install also warned about maintenance of transitive tw-animate-css 1.4.0.
