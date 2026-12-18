# BOOTFEET — Frontend Audit Report (React.js)

**Audit Date:** 2026-12-16  
**Scope:** `D:\BHC College\BOOTFEET\frontend\` (39 source files in `src/`, `package.json`, `vite.config.js`, `index.html`)  
**Mode:** Strict Read-Only

---

## 1. Tooling Status

| Tool | Status | Notes |
|---|---|---|
| **ESLint** | `NOT_INSTALLED` | Not in `frontend/package.json` or `frontend/node_modules/.bin` |
| **Vitest / Jest / RTL** | `NOT_INSTALLED` | No `test` script or test runner installed |
| **Playwright** | `NOT_INSTALLED` | No `@playwright/test` or E2E specs present |

---

## 2. React Architecture & Routing Summary

- **Entry & API Client:** `src/main.jsx` mounts `<App />` in `<React.StrictMode>`. `src/api/client.js` configures Axios (`VITE_API_BASE_URL || 'http://localhost:8080/api'`), attaches `Authorization: Bearer` tokens from `localStorage`, and handles `401`/`403` redirects.
- **Routing (`src/App.jsx`):**
  - Public: `/`, `/register`, `/status`, `/pay/:registrationCode`
  - Auth: `/login`, `/admin/login`, `/change-password`
  - Admin (`ProtectedRoute` `ROLE_ADMIN`): `/admin/dashboard`, `/admin/participants`, `/admin/events`, `/admin/events/:eventId/participants`, `/admin/team-leads`, `/admin/verifications`, `/admin/examination-control`, `/admin/tests`
  - Team Lead (`ROLE_TEAM_LEAD`): `/team-lead/dashboard`, `/team-lead/verifications`, `/team-lead/questions`
  - Student (`ROLE_STUDENT`): `/student/dashboard`, `/student/exam/:testId`

---

## 3. Frontend Findings

### `FE-01` — Side-Effect (`handleSubmit`) Inside `setRemaining` State Updater & Missing Submit Guard
- **Category:** React Hooks & Exam Stability | **Status:** `Confirmed issue`
- **Severity:** **High**
- **Affected File:** [StudentExamPage.jsx](file:///D:/BHC%20College/BOOTFEET/frontend/src/pages/student/StudentExamPage.jsx#L37-L50), [L165-L169](file:///D:/BHC%20College/BOOTFEET/frontend/src/pages/student/StudentExamPage.jsx#L165-L169), [L230-L236](file:///D:/BHC%20College/BOOTFEET/frontend/src/pages/student/StudentExamPage.jsx#L230-L236)
- **Description:** `setRemaining((prev) => { if (prev <= 1) { clearInterval(timer); handleSubmit(); return 0; } ... })` invokes async `handleSubmit()` inside a React state updater, and `handleSubmit` has no `try/catch` or `submitting` guard.
- **Evidence:** `StudentExamPage.jsx:39-47`, `165-169`.
- **Impact:** In `React.StrictMode`, state updaters execute twice, firing duplicate `/submit` requests; rapid clicks can double-submit; network errors cause unhandled promise rejections.
- **Recommended Fix:** Trigger `handleSubmit()` in a `useEffect` when `remaining === 0 && session && !result`, add a `submitting` state/ref guard, and wrap in `try/catch`.

### `FE-02` — Auth Interceptor Attaches Stale Bearer Token to `/admin/auth/login` and `/auth/request-otp`
- **Category:** API Integration / Auth | **Status:** `Confirmed issue`
- **Severity:** **High**
- **Affected File:** [client.js](file:///D:/BHC%20College/BOOTFEET/frontend/src/api/client.js#L61-L65)
- **Description:** `needsAuth` matches `url.startsWith('/admin')` and `(url.startsWith('/auth') && !url.startsWith('/auth/login'))`, so `/admin/auth/login` and `/auth/request-otp` receive stale `Authorization` headers if a token is in `localStorage`.
- **Evidence:** `client.js:61-65`.
- **Impact:** Expired/invalid tokens in `localStorage` can interfere with admin login or OTP requests.
- **Recommended Fix:** Explicitly exclude `/admin/auth/login` and `/auth/request-otp` from `needsAuth`.

### `FE-03` — `Date.now()` Cache-Buster Evaluated During Render Re-Fetches QR Image
- **Category:** Rendering Performance | **Status:** `Confirmed issue`
- **Severity:** **Medium**
- **Affected Files:** [AdminDashboardPage.jsx](file:///D:/BHC%20College/BOOTFEET/frontend/src/pages/admin/AdminDashboardPage.jsx#L111), [AdminParticipantsPage.jsx](file:///D:/BHC%20College/BOOTFEET/frontend/src/pages/admin/AdminParticipantsPage.jsx#L453)
- **Description:** `` `${BACKEND_ORIGIN}${qrUrl}?t=${Date.now()}` `` is evaluated inline on every render.
- **Evidence:** `AdminDashboardPage.jsx:111`, `AdminParticipantsPage.jsx:453`.
- **Impact:** Every keystroke or state update triggers a fresh HTTP download of the QR image.
- **Recommended Fix:** Store a `qrVersion` timestamp in state and update it only on QR upload/delete.

### `FE-04` — Missing `try/catch` Error Handling & In-Flight Disabled States
- **Category:** Error Handling & UX | **Status:** `Confirmed issue`
- **Severity:** **Medium**
- **Affected Files:** `StudentDashboardPage.jsx:12`, `TeamLeadDashboardPage.jsx:11`, `TeamLeadVerificationsPage.jsx:20-68`, `TeamLeadQuestionsPage.jsx:36-57,95-100`, `AdminParticipantsPage.jsx:34-128`, `AdminEventDetailsPage.jsx:42-147`, `AdminEventsPage.jsx:26-51`, `AdminTeamLeadsPage.jsx:29-80`, `AdminVerificationsPage.jsx:21-82`, `AdminTestsPage.jsx:52-75,135-155`
- **Description:** Async handlers await Axios calls without `try/catch` (or `.catch()`), and action buttons lack in-flight disabled states.
- **Evidence:** E.g., `AdminVerificationsPage.jsx:39`, `AdminEventsPage.jsx:39-41`, `StudentDashboardPage.jsx:12`.
- **Impact:** API failures result in unhandled promise rejections with no user feedback; `StudentDashboardPage` hangs on loading text on error.
- **Recommended Fix:** Wrap all async calls in `try/catch/finally`, render inline/toast error banners, and disable buttons during in-flight requests.

### `FE-05` — Oversized Monolithic Components & Duplicated UI Logic
- **Category:** Component Architecture & Code Quality | **Status:** `Confirmed issue`
- **Severity:** **Medium**
- **Affected Files:** `AdminTestsPage.jsx` (636 lines), `AdminParticipantsPage.jsx` (540 lines), `AdminEventDetailsPage.jsx` (434 lines), `TeamLeadQuestionsPage.jsx` (390 lines), `AdminDashboardPage.jsx` (337 lines)
- **Description:** `AdminParticipantsPage` and `AdminEventDetailsPage` duplicate participant cards, status tabs, edit modals, screenshot modals, and Excel export; `AdminDashboardPage` and `AdminParticipantsPage` duplicate UPI QR settings; `AdminVerificationsPage` and `TeamLeadVerificationsPage` duplicate message modals.
- **Impact:** High maintenance cost and risk of UI/API divergence across duplicated views.
- **Recommended Fix:** Extract shared components (`ParticipantEditModal`, `ScreenshotModal`, `UpiSettingsCard`, `VerificationMessageModal`, `TestMonitorModal`).

### `FE-06` — Unrevoked `URL.createObjectURL` Memory Leaks
- **Category:** React Lifecycle / Memory | **Status:** `Confirmed issue`
- **Severity:** **Medium**
- **Affected Files:** [PayLinkPage.jsx](file:///D:/BHC%20College/BOOTFEET/frontend/src/pages/PayLinkPage.jsx#L38), [AdminParticipantsPage.jsx](file:///D:/BHC%20College/BOOTFEET/frontend/src/pages/admin/AdminParticipantsPage.jsx#L179-L185)
- **Description:** `URL.createObjectURL(...)` is called without `URL.revokeObjectURL(...)` cleanup.
- **Impact:** Blob URLs remain pinned in browser memory until page unload.
- **Recommended Fix:** Revoke object URLs in a `useEffect` cleanup (`PayLinkPage`) and immediately after triggering download (`AdminParticipantsPage`).

### `FE-07` — Missing 404 Fallback Route, Error Boundary, and Route-Level Code Splitting
- **Category:** Routing & Performance | **Status:** `Confirmed issue`
- **Severity:** **Medium**
- **Affected File:** [App.jsx](file:///D:/BHC%20College/BOOTFEET/frontend/src/App.jsx#L1-L152)
- **Description:** No `<Route path="*" ... />` fallback, no React Error Boundary, and all 19 pages are eagerly imported.
- **Impact:** Unknown URLs render a blank screen; render exceptions crash the whole app; initial bundle includes admin/team-lead/student pages for public visitors.
- **Recommended Fix:** Add a 404 route, wrap `<Routes>` in an Error Boundary, and lazy-load role-specific routes via `React.lazy`.

### `FE-08` — Potential Malformed `scheduledStartAt` Timestamp on Test Creation
- **Category:** Form / Payload Bug | **Status:** `Confirmed issue`
- **Severity:** **Medium**
- **Affected File:** [AdminTestsPage.jsx](file:///D:/BHC%20College/BOOTFEET/frontend/src/pages/admin/AdminTestsPage.jsx#L93)
- **Description:** Line 93 unconditionally appends `:00` to `newTest.scheduledStartAt` (unlike line 109 which checks `.length === 16`).
- **Impact:** Editing/resubmitting a timestamp that already includes seconds produces an invalid ISO datetime string.
- **Recommended Fix:** Check `newTest.scheduledStartAt.length === 16` before appending `:00`.

### `FE-09` — Dead `launchRazorpay` Code & Unconditional Razorpay `<script>`
- **Category:** Dead Code & Bundle Weight | **Status:** `Confirmed issue`
- **Severity:** **Low**
- **Affected Files:** [RegisterPage.jsx](file:///D:/BHC%20College/BOOTFEET/frontend/src/pages/RegisterPage.jsx#L47-L94), [index.html](file:///D:/BHC%20College/BOOTFEET/frontend/index.html#L13)
- **Description:** `launchRazorpay` is never called; `index.html` loads `checkout.razorpay.com/v1/checkout.js` unconditionally on every page load.
- **Recommended Fix:** Remove unused `launchRazorpay` and load Razorpay script dynamically only if Razorpay checkout is enabled.

### `FE-10` — Missing `useEffect` Dependency (`loadInfo`)
- **Category:** React Hooks | **Status:** `Confirmed issue`
- **Severity:** **Low**
- **Affected File:** [PayLinkPage.jsx](file:///D:/BHC%20College/BOOTFEET/frontend/src/pages/PayLinkPage.jsx#L30-L32)
- **Description:** `useEffect` calls `loadInfo()` without listing it in the dependency array.
- **Recommended Fix:** Wrap `loadInfo` in `useCallback` or inline it inside `useEffect`.

### `FE-11` — Hardcoded `'admin'` Label & Inconsistent `/auth/logout` Calls
- **Category:** UI / Auth Consistency | **Status:** `Confirmed issue`
- **Severity:** **Low**
- **Affected Files:** [AdminLayout.jsx](file:///D:/BHC%20College/BOOTFEET/frontend/src/components/admin/AdminLayout.jsx#L11-L14,L127), [TeamLeadLayout.jsx](file:///D:/BHC%20College/BOOTFEET/frontend/src/components/teamlead/TeamLeadLayout.jsx#L12-L15)
- **Description:** `AdminLayout` displays hardcoded `'admin'` instead of `getStoredUser()?.username`, and neither `AdminLayout` nor `TeamLeadLayout` calls `POST /api/auth/logout` on sign-out.
- **Recommended Fix:** Display the stored username and invoke `api.post('/auth/logout')` consistently across all three role layouts.

### `FE-12` — Accessibility Gaps (Icon-Only Close Buttons & Unassociated `<label>`s)
- **Category:** Accessibility | **Status:** `Confirmed issue`
- **Severity:** **Low**
- **Affected Files:** Modal close buttons in `AdminLayout.jsx:80`, `TeamLeadLayout.jsx:69`, `TeamLeadVerificationsPage.jsx:166`, `TeamLeadQuestionsPage.jsx:353`, `AdminParticipantsPage.jsx:413,441,526`, `AdminEventDetailsPage.jsx:389,420`, `AdminEventsPage.jsx:151`, `AdminTeamLeadsPage.jsx:198`, `AdminVerificationsPage.jsx:197`, `AdminTestsPage.jsx:423,494,542,577,613`; unassociated `<label>`s in `LoginPage.jsx`, `ChangePasswordPage.jsx`, `AdminLoginPage.jsx`, `RegisterPage.jsx`, `PayLinkPage.jsx`, `AdminDashboardPage.jsx`.
- **Recommended Fix:** Add `aria-label="Close"` to icon-only modal buttons and pair `<label htmlFor>` with input `id`s.
