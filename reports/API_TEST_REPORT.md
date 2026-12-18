# BOOTFEET — REST API Audit & Contract Report

**Audit Date:** 2026-12-16  
**Scope:** 88 `@RestController` endpoints across 15 backend controllers cross-checked against all frontend `api.*` calls in `frontend/src/`  
**Live Server Execution:** `BLOCKED` / `UNREACHABLE` from sandbox (`localhost:8080` and `localhost:5173` unreachable; no local server started)

---

## 1. Endpoint Alignment Summary

| Metric | Count | Notes |
|---|---|---|
| **Backend `@RestController` Endpoints** | **88** | Across 15 controllers (`Public*`, `Payment`, `Integration`, `Auth`, `Admin*`, `TeamLead*`, `StudentExam`) |
| **Matched by Active Frontend UI** | **78** | Paths, HTTP methods, query params, and response DTO shapes align |
| **External / Webhook Endpoints** | **2** | `POST /api/payments/webhook`, `POST /api/integrations/google-form` |
| **Dead / Unreachable in Frontend** | **2** | `POST /api/payments/create-order/{registrationCode}`, `POST /api/payments/verify` (`launchRazorpay` in `RegisterPage.jsx:47-94` is never called) |
| **Unused by Frontend UI** | **6** | `GET /api/auth/me`, `GET /api/public/registrations/history`, `GET /api/student/results`, `PUT /api/admin/team-leads/{id}/events`, `PUT /api/admin/question-banks/{id}/questions/{questionId}`, `PATCH /api/admin/tests/{id}/toggle-active` |

---

## 2. API Contract, Validation & Error-Handling Findings

### `API-01` — Error Shape Mismatch: Field-Level `@Valid` Errors Dropped by Frontend
- **Category:** Error-Shape Mismatch | **Status:** `Confirmed issue`
- **Severity:** **High**
- **Affected Files:** `GlobalExceptionHandler.java:23-31`, `RegisterPage.jsx:119`, `ChangePasswordPage.jsx:36`, `AdminTeamLeadsPage.jsx:72`, `AdminTestsPage.jsx:99`, `TeamLeadQuestionsPage.jsx:74,91`
- **Description:** `GlobalExceptionHandler.handleValidation` returns `{ "error": "Validation failed", "fields": { "<field>": "<message>" } }` on HTTP `400`, while frontend `catch` blocks only read `err.response?.data?.error`.
- **Evidence:** `GlobalExceptionHandler.java:30` vs `RegisterPage.jsx:119`.
- **Impact:** Users see only `"Validation failed"` instead of specific field validation messages.
- **Recommended Fix:** Add a shared error-formatting helper in `client.js` that formats `err.response?.data?.fields` alongside `error`.

### `API-02` — `PaymentController.webhook` Returns HTTP `500` Instead of `400` on Missing Signature
- **Category:** HTTP Status Code / Error Handling | **Status:** `Confirmed issue`
- **Severity:** **Medium**
- **Affected Files:** `PaymentController.java:36-38`, `GlobalExceptionHandler.java:33-38`
- **Description:** Missing `X-Razorpay-Signature` header throws `IllegalArgumentException`, which falls through to `handleGeneric` (`500 Internal Server Error`).
- **Impact:** Razorpay treats `5xx` as a transient failure and retries invalid webhook calls.
- **Recommended Fix:** Throw `ResponseStatusException(HttpStatus.BAD_REQUEST, "Missing X-Razorpay-Signature header")`.

### `API-03` — Missing `multipart/form-data` Override in `AdminDashboardPage` QR Upload
- **Category:** Request Header / Payload Contract | **Status:** `Confirmed issue`
- **Severity:** **Medium**
- **Affected Files:** `frontend/src/api/client.js:53-56`, `frontend/src/pages/admin/AdminDashboardPage.jsx:62-64`
- **Description:** `client.js` sets default `'Content-Type': 'application/json'`, and `AdminDashboardPage.jsx:64` posts `FormData` to `/admin/payment-qr` without overriding `Content-Type: 'multipart/form-data'`.
- **Impact:** Risk of `415 Unsupported Media Type` depending on Axios header merging.
- **Recommended Fix:** Override `Content-Type: multipart/form-data` or strip default `Content-Type` in `client.js` when `config.data instanceof FormData`.

### `API-04` — Missing `try/catch` Error Handling on Mutating & Dashboard Frontend Calls
- **Category:** Error Handling | **Status:** `Confirmed issue`
- **Severity:** **Medium**
- **Affected Files:** `AdminEventsPage.jsx:34-51`, `AdminEventDetailsPage.jsx:78-129`, `AdminParticipantsPage.jsx:62-113`, `AdminVerificationsPage.jsx:38-82`, `TeamLeadVerificationsPage.jsx:33-68`, `StudentDashboardPage.jsx:12`
- **Description:** Async handlers and dashboard fetches lack `try/catch` or `.catch()`.
- **Impact:** `4xx`/`5xx` errors cause unhandled promise rejections and silent UI failures.
- **Recommended Fix:** Add `try/catch` and render `err.response?.data?.error` / `fields`.

### `API-05` — Unvalidated `Map<String, String>` & DTOs Missing `@Valid` / `@NotBlank`
- **Category:** Input Validation | **Status:** `Confirmed issue`
- **Severity:** **Low**
- **Affected Files:** `AuthController.java:35`, `AdminRegistrationController.java:186,257`, `AdminQuestionBankController.java:58,66`, `AdminVerificationController.java:49,64`, `TeamLeadVerificationController.java:80,103`, `VerificationDto.java:33-35`
- **Description:** Raw `Map` bodies and unannotated DTOs bypass Spring Bean Validation.
- **Recommended Fix:** Use typed `@Valid` record DTOs with `@NotBlank` / `@Size`.

### `API-06` — Dead Razorpay Endpoints in Frontend (`RegisterPage.jsx`)
- **Category:** Dead Code / Unused Contract | **Status:** `Confirmed issue`
- **Severity:** **Informational**
- **Affected Files:** `RegisterPage.jsx:47-94,116`, `PaymentController.java:21-30`
- **Recommended Fix:** Wire Razorpay checkout on `PayLinkPage.jsx` or remove dead `launchRazorpay`.

### `API-07` — Inconsistent `/auth/logout` Usage Across Role Layouts
- **Category:** Contract Consistency | **Status:** `Confirmed issue`
- **Severity:** **Informational**
- **Affected Files:** `StudentLayout.jsx:12`, `AdminLayout.jsx:11-14`, `TeamLeadLayout.jsx:12-15`
- **Recommended Fix:** Call `POST /api/auth/logout` in `AdminLayout` and `TeamLeadLayout` as well.
