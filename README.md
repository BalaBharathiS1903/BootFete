# BOOTFETE 2027 — Department Event & Examination Management System

**BOOTFETE** is the official National Level MCA Technical Symposium registration, payment verification, and proctored examination platform conducted by the **Department of Master of Computer Application**, **Bishop Heber College, Trichy** (Date: **20/01/2027**, Venue: **CS Block, Bishop Heber College, Trichy**).

---

## Tech Stack

- **Frontend:** React 18, Vite, Tailwind CSS, Framer Motion, Axios, Lucide React
- **Backend:** Spring Boot 3.3.5 (Java 17+), Spring Security (Stateless JWT + RBAC), Spring Data JPA, Spring Mail, Apache POI (`.xlsx` import/export)
- **Database & Migrations:** MySQL 8 + Flyway (`V1`–`V9`), H2 (`MODE=MySQL`) for isolated test runs
- **Deployment & Load Balancing:** Docker, Docker Compose, Nginx (`least_conn`, 3 stateless backend replicas, campus-safe rate limiting)

---

## Official Events & Staff In-Charges

| S. No. | Event | Staff In-Charge |
|---|---|---|
| 1 | Debugging | Dr. KMA |
| 2 | Personality Contest | Dr. TR |
| 3 | Quiz | Dr. AM |
| 4 | Marketing | Dr. VR |
| 5 | Software Contest | Dr. PC |
| 6 | Web Design | Dr. AFD |
| 7 | Connection | Dr. MSM |
| 8 | AI integrated Event (To be introduced) | Dr. ML |

---

## Key Features

### Public & Student Registration
- Responsive Frosted Ice Glassmorphism landing page with live event catalog (`/api/public/events`).
- Multi-event student registration with duplicate `(registerNo, event)` protection (`/register`) and Google Form / Google Sheets sync (`/api/admin/sync-google-sheet`).
- Manual UPI QR payment with dynamic QR generation (or Admin-uploaded custom QR), UTR submission, payment screenshot upload, and status tracking (`/status`, `/pay/:registrationCode`).

### Three-Role Portal (`/login`)
- **Admin (`/admin/*`)**
  - **Dashboard:** Registration/revenue analytics, UPI ID & QR settings, **Mail All Students** broadcast (`ALL_STUDENTS`, `PAID_STUDENTS`, `APPROVED_STUDENTS`).
  - **Participants & Event-Wise Details:** Search, filter, approve/reject/mark cash, resend confirmation emails, edit/delete, export `.xlsx`, and per-event drilldown (`/admin/events/:eventId/participants`).
  - **Events:** Create, edit, open/close, and delete events.
  - **Team Leads:** Create staff accounts and assign specific events (`team_lead_events`).
  - **Approvals:** Final student approval issuing Student Portal IDs + single-use **One-Time Password (OTP)** via email, with **Resend Credentials** and Team Lead ↔ Admin messaging.
  - **Examination Control (`/admin/examination-control`):** Review/approve/reject Team Lead Question Banks, create `LIVE`/`PRACTICE` tests, schedule date/time/duration, **Start**, **Pause**, **Resume** (extends active attempts' server timer), **End** (auto-submits active attempts), **Cancel**, **5-second Live Monitor**, and **Publish Results**.
- **Team Lead (`/team-lead/*`)**
  - Scoped strictly to assigned events (`EventAccessGuard` enforces `403 Forbidden` on unassigned events).
  - Verify, reject, or forward registered students to Admin and message Admin.
  - Create Question Banks, add MCQs manually or bulk-import `.csv` / `.xlsx` (with dry-run validation & SHA-256 duplicate detection), and submit to Admin.
- **Student Portal (`/student/*`)**
  - Single-use OTP login (`otp_consumed = true` on login; new OTP automatically emailed on sign-out, plus **Send New One-Time Password** on `/login`).
  - Waiting screen before Admin starts the exam, fullscreen entry, copy/paste/right-click/shortcut blocking, server-authoritative countdown timer, auto-save answers, pause lock (`423 Locked`), and automatic proctoring violation tracking.

---

## Database Migrations (Flyway)

| Version | Description |
|---|---|
| `V1__baseline.sql` | `admins`, `events`, `students`, `registrations`, `registration_events` |
| `V2__users_roles_audit.sql` | `roles`, `users`, `team_leads`, `notifications`, `audit_logs`, user links |
| `V3__team_lead_events.sql` | `team_lead_events` assignment mapping |
| `V4__student_verifications.sql` | `student_verifications`, `approval_messages` |
| `V5__question_banks.sql` | `question_banks`, `questions`, `options`, upload & approval history |
| `V6__tests_attempts_results.sql` | `tests`, `test_questions`, `attempts`, `answers`, `results` |
| `V7__violations.sql` | `violations` proctoring log |
| `V8__otp_login.sql` | `users.otp_consumed` single-use OTP tracking |
| `V9__exam_control.sql` | 9-state exam lifecycle, schedule, pause clock, results publishing, proctoring flag |

---

## Running Locally

### 1. Backend (Spring Boot + MySQL 8)
```powershell
cd backend
$env:DB_PASSWORD="your_mysql_password"
$env:JWT_SECRET="your_strong_random_256_bit_jwt_secret"
$env:MAIL_USERNAME="your_email@gmail.com"
$env:MAIL_PASSWORD="your_16_char_gmail_app_password"
.\mvnw.cmd spring-boot:run
```
Backend runs on `http://localhost:8080`.

### 2. Frontend (React 18 + Vite)
```powershell
cd frontend
npm install
npm run dev
```
Frontend runs on `http://localhost:5173`.

---

## Running Tests & Production Build

```powershell
# Backend JUnit 5 + MockMvc + Flyway integration tests (isolated H2 MySQL mode)
cd backend
.\mvnw.cmd -o test

# Frontend production build
cd frontend
npm run build
```

---

## Docker 3-Instance Load-Balanced Deployment

```bash
docker compose up --build -d
```
Runs MySQL 8 (`max_connections=250`), 3 stateless Spring Boot backend instances (`HIKARI_MAX_POOL=25`, `TOMCAT_MAX_THREADS=200`), the React frontend container, and Nginx (`least_conn`, `worker_connections=4096`) on port `80`.
