# BOOTFEET — Test & Coverage Report

**Audit Date:** 2026-12-16  
**Mode:** Strict Read-Only (no test files, `pom.xml`, or `package.json` modified)

---

## 1. Testing Tooling Status

| Layer | Tool / Framework | Status | Notes |
|---|---|---|---|
| **Backend** | JUnit 5, Mockito, Spring Boot Test, Spring Security Test, H2 | `CONFIGURED` / `BLOCKED` (execution) | Declared in `backend/pom.xml:101-115`; `.\mvnw.cmd test` hung/timed out after 120s in sandbox |
| **Backend** | JaCoCo (`jacoco-maven-plugin`) | `NOT_INSTALLED` / `NOT_CONFIGURED` | Absent from `backend/pom.xml` — line & branch coverage cannot be measured |
| **Backend** | SpotBugs (`spotbugs-maven-plugin`) | `NOT_INSTALLED` / `NOT_CONFIGURED` | Absent from `backend/pom.xml` |
| **Frontend** | Vitest / Jest / React Testing Library | `NOT_INSTALLED` | No `test` script or runner in `frontend/package.json` |
| **Frontend** | Playwright (`@playwright/test`) | `NOT_INSTALLED` | No `@playwright/test` or E2E spec files |
| **Frontend** | ESLint | `NOT_INSTALLED` | Not in `frontend/package.json` or `node_modules/.bin` |

---

## 2. Automated Test Execution Results

- **Session Execution (`.\mvnw.cmd test`):** `BLOCKED` (timed out at 120s in the sandboxed shell; cancelled).
- **Coverage Metrics (JaCoCo / Frontend):** `NOT_AVAILABLE` (`JaCoCo` and frontend test frameworks are `NOT_INSTALLED`; no coverage percentages are estimated).
- **Historical Surefire Artifacts on Disk** *(pre-existing from `2026-12-15 23:23`, NOT executed in this session)*:
  - [FullSystemWorkflowTest.txt](file:///D:/BHC%20College/BOOTFEET/backend/target/surefire-reports/com.bhc.bootfeet.FullSystemWorkflowTest.txt): `Tests run: 1, Failures: 0, Errors: 0, Skipped: 0` (28.61 s)
  - [Phase2AuthSecurityTest.txt](file:///D:/BHC%20College/BOOTFEET/backend/target/surefire-reports/com.bhc.bootfeet.Phase2AuthSecurityTest.txt): `Tests run: 5, Failures: 0, Errors: 0, Skipped: 0` (0.339 s)

---

## 3. End-to-End Workflow & Missing Test Coverage Analysis

| Workflow | Existing Backend Coverage | Missing Coverage & Gaps |
|---|---|---|
| **1. Public Registration -> Payment -> Status** | `POST /api/public/registrations` covered in `FullSystemWorkflowTest` | **No tests** for `PayLink` lookup, `manual-upi` screenshot upload, `history` lookup, or Razorpay `create-order` / `verify` / `webhook` |
| **2. Auth (Login, OTP, Admin Login, Change Password, Logout)** | `Phase2AuthSecurityTest` + `FullSystemWorkflowTest` cover `/api/auth/login`, single-use OTP, `/api/auth/logout`, RBAC guards | **No tests** for `/api/admin/auth/login`, `/api/auth/request-otp`, or `/api/auth/change-password` |
| **3. Student Verification (Team Lead <-> Admin)** | `FullSystemWorkflowTest` covers event isolation, `forward`, `adminApprove` | **No tests** for `verify`, `reject`, `resend-credentials`, or `messages` thread |
| **4. Question Bank (Create/Import/Review)** | `FullSystemWorkflowTest` covers create, CSV import (`dryRun=false`), submit, approve | **No tests** for manual add/delete/update question, XLSX import, `dryRun=true`, `reject`, `request-changes` |
| **5. Online Exam (Admin Control <-> Student Exam)** | `FullSystemWorkflowTest` covers create, schedule, start, pause (423), resume, answer, live-monitor, end, publish-results | **No tests** for `cancel`, `violations` / disqualification, manual `submit`, or `PRACTICE` mode |
| **6. Frontend UI & E2E** | None (`0` tests) | **No tests** for React routing (`ProtectedRoute`), `StudentExamPage` timer/auto-submit, proctoring listeners, or form validation |

---

## 4. Workflow Findings

### `WF-01` — `LIVE` Exam Score Displayed to Student Before Admin Publishes Results
- **Category:** Workflow / Business Logic | **Status:** `Confirmed issue`
- **Severity:** **Medium**
- **Affected Files:** `StudentExamPage.jsx:192-216`, `ExamService.java:359-361,493-506`
- **Description:** `submitAttempt`, `getAttemptStatus`, `saveAnswer` (auto-submit), and `recordViolation` (disqualify) return full `ResultItem` scores immediately, and `StudentExamPage` renders `result.score / result.totalMarks` before Admin clicks `publish-results`.
- **Recommended Fix:** Mask score fields on `LIVE` tests until `resultsPublished == true` and show a "Submitted — awaiting result publication" state in `StudentExamPage.jsx`.

### `WF-02` — `StudentExamPage` Timer Calls `handleSubmit()` Inside State Updater
- **Category:** Frontend E2E Stability | **Status:** `Confirmed issue`
- **Severity:** **Medium** (also tracked as `FE-01`)
- **Affected Files:** `StudentExamPage.jsx:39-50,165-169`
- **Recommended Fix:** Move auto-submit to `useEffect`, add `submitting` guard, and wrap in `try/catch`.

### `WF-03` — Zero Frontend Unit / E2E Test Suite
- **Category:** Test Readiness | **Status:** `Confirmed issue`
- **Severity:** **Medium**
- **Affected File:** `frontend/package.json`
- **Recommended Fix:** Install `vitest` + `@testing-library/react` and `@playwright/test` for critical path E2E smoke tests.
