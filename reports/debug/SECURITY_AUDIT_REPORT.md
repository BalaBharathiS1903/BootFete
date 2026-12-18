# Defensive security review

Spring Security uses stateless bearer authentication, BCrypt and explicit role matchers. CSRF is disabled in that configuration. CORS uses the configured frontend origin. The gateway rejected an OPTIONS request from localhost:5173 with 403. That origin is different from the configured Docker frontend. No origin or permission settings were changed.

RoleAccessAndWorkflowTest.java:597–612 checks anonymous, event lead and admin behavior for protected reads, forbidden Sheets access, invalid tokens and HTTP method handling. Other tests exercise expired or inconsistent claims, staff isolation, password rotation and invalid webhook secrets. Nginx limits login and public registration requests at nginx/nginx.conf:16–17,37,48. No load test was run.

Review items before release include JavaScript-readable bearer tokens in frontend/src/api/client.js:9–47, local HTTP at nginx/nginx.conf:28, and the legacy upgrade described in BACKEND_DEBUG_REPORT.md. Protect production traffic with TLS and review script trust and token lifetime. No exploitable XSS or SQL injection conclusion follows from this review. Upload handling, log redaction, throttling across replicas and session invalidation were not exhaustively tested.

npm audit failed first on DNS and then TLS before advisory retrieval. Snyk CLI was installed but no authenticated scan was established. Semgrep, OWASP Dependency-Check, Sonar, SpotBugs and other static security scans have no passing result here. No secrets are included in these reports.
