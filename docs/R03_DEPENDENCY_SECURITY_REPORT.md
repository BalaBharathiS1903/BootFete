# R03 · Dependency and secret review

**FAIL.** The frontend advisory result improved. The Java scan still fails its threshold and the public advisory database update was incomplete.

## npm

The frontend initially had 18 moderate dependency entries, with glob 13.0.7 and minimatch 10.2.6 under Jest reporters, configuration and runtime. The coverage path via test-exclude 7.0.2 included glob 10.5.0 and minimatch 9 and 10. Jest 30.5.2 was the current npm release observed. Upstream ranges did not provide a complete fix. Only the named test consumers were overridden to glob 14.0.6 and minimatch 11.0.21. These are major version overrides outside several declared ranges. Remove them once upstream version ranges support a patched pair.

npm install updated the frontend lock. npm ls completed without invalid dependencies. The full frontend audit returned zero entries after the change. Production-only and OTP checks returned zero. Both existing Jest cases, Node tests, lint, tsc and production build passed. Keep exercising coverage and test discovery when upgrading Node or Jest. The public React dependencies and OTP lock were left intact.

## Java SCA and tool availability

The new Maven sca profile pins Dependency-Check 13.1.0 and fails for scores at least 7. The initial command ran the check goal. The public NVD feed returned HTTP 429 after 110,000 of 451,389 records. No NVD API key was configured. The tool still generated JSON and HTML reports and ran its RetireJS analyzer. The second check reused that partial database with automatic updates off. A missing finding in this feed is not clearance. Retry with an authorized NVD_API_KEY, complete feed and protected report storage using the sca profile and dependency-check:check.

The scanner examined 108 entries in the initial report. Key components in the rescan include hibernate-core-6.5.3.Final.jar, jjwt-api-0.12.6.jar, mysql-connector-j-8.3.0.jar, spring-boot-3.3.5.jar, spring-security-core-6.3.4.jar, swagger-ui-5.36.0.jar, tomcat-embed-core-10.1.31.jar. No clean result is asserted for Spring, JWT, MySQL or logging. Snyk CLI 1.1309.1 was present without detected authentication. No Semgrep or dedicated Git secret scanner was found. React Testing Library was not installed. Configure approved CI tooling before release. No private source review upload was performed.

The initial Swagger UI 5.17.14 webjar bundled DOMPurify 3.1.4 in two JS variants. Its 25 distinct RetireJS identifiers comprised two high, 17 medium and six low labels. The reviewed latest published webjar 5.36.0 bundles 3.4.17. The rescan flags one high and one medium. The scanner assigns a threshold-breaking fallback score to the high issue. Do not infer exploitability or completeness from that score. The admin reader uses the local protected specification, disables the remote validator and limits requests to local API GETs. Confirm library reachability and upgrade to a patched distribution before release. No exceptions were suppressed.

| RetireJS identifier | Scanner label | After webjar upgrade |
|---|---|---|
| CVE-2025-15599 | medium | No longer reported |
| CVE-2025-26791 | medium | No longer reported |
| CVE-2026-0540 | medium | No longer reported |
| CVE-2026-109345 | low | No longer reported |
| CVE-2026-116802 | low | No longer reported |
| CVE-2026-116803 | high | No longer reported |
| CVE-2026-140391 | medium | Open |
| CVE-2026-144292 | high | Open |
| CVE-2026-41238 | medium | No longer reported |
| CVE-2026-41239 | medium | No longer reported |
| CVE-2026-41240 | medium | No longer reported |
| CVE-2026-49458 | medium | No longer reported |
| CVE-2026-49459 | medium | No longer reported |
| CVE-2026-49978 | medium | No longer reported |
| CVE-2026-65898 | medium | No longer reported |
| CVE-2026-65899 | low | No longer reported |
| CVE-2026-65900 | low | No longer reported |
| CVE-2026-65901 | low | No longer reported |
| CVE-2026-65902 | medium | No longer reported |
| CVE-2026-65903 | medium | No longer reported |
| CVE-2026-65912 | medium | No longer reported |
| CVE-2026-65913 | medium | No longer reported |
| CVE-2026-65914 | medium | No longer reported |
| CVE-2026-66010 | low | No longer reported |
| CVE-2026-75838 | medium | No longer reported |

## Local secret checks

A bounded pattern review inspected 768 textual Git history blobs, 349 working-tree text files and 91 textual build artifacts at scan time. It tested private key markers, common provider token formats, bearer values and credential assignments. Assignment candidates were confined to example environment templates with placeholder markers. Both provider matches in the client were the configured public Firebase browser API key. Restrict this key to intended origins and APIs. No server secret match was confirmed. The checks exclude binary files and cannot prove a clean history. No values were recorded. Review legacy proxy logs, CI archives and external hosts separately.

## Static analysis

SpotBugs reported 204 issues. Three priority 1 warnings came from checking for a null administrator in audit calls after the same principal had already been dereferenced. UserManagementService now uses the existing required principal in the update, toggle and assignment logs. The follow-up XML contains zero priority 1 and 201 priority 2 findings. Of those, 109 involve storing and 90 returning mutable references. Review ownership of entity collections and DTO values individually before adding copies that could interfere with persistence. Review the unread Attempt field against its JPA mapping and the JwtUtil constructor warning separately. Preserve fail-fast handling of invalid configuration. These are static warnings, not verified vulnerabilities. No suppression was added.

The frontend Dockerfile check also reported a public Firebase build argument. See [Docker build checks](R02_INFRASTRUCTURE_REPORT.md#docker-build-checks). The application owner must confirm this key's API restrictions.
