# BOOTFETE 2027 — Department Fest Registration, Governance & Online Test Platform

## Local startup and port conflicts

For a Docker session, run `docker compose ps` and use the **published Nginx port**. The Java containers listen on 8080 internally. A working Compose stack does not need an additional host JVM.

For a standalone backend, first check the intended DB and Flyway state. From the repository root in PowerShell use `.\backend\run-local.ps1`. It checks port 8080 before Maven starts and leaves an existing listener alone. A healthy response at `http://127.0.0.1:8080/api/public/health` establishes availability only. Check the build and schema before relying on it.

For an intentionally separate local instance with isolated credentials use `.\backend\run-local.ps1 -Port 8081`. In a separate PowerShell session set `$env:BOOTFETE_DEV_PORT='8081'` before `npm --prefix frontend run dev`. An explicit VITE_API_BASE_URL bypasses the development proxy. Review .env privately before starting anything. Never point an unapproved test launch at production. Maven startup runs Flyway before the HTTP bind can fail.

Keep Docker overrides, test runners and credentials outside any Maven clean directory. If existing overrides refer to backend/target, use a separate working copy or redirect Maven output before cleaning. See the [release report](docs/FINAL_PRODUCTION_READINESS_REPORT.md).


Event management system for **BOOTFETE 2027** (Department of Computer Science / MCA, Bishop Heber College, Trichy).

The one-time registration fee is ₹150 per participant across all selected events. The site does not collect payments. See [setup, release notes, verification and cleanup candidates](docs/BOOTFETE_HANDOFF.md) and [architecture and flows](docs/ARCHITECTURE_AND_FLOWS.md).

---

## Core Capabilities

1. **Public Registration & Live Schedule (`/`, `/schedule`, `/register`, `/status`, `/team/:accessToken`)**
   - Seeded with all 8 BOOTFETE events, exact Prelims/Mains timings, venues, and the **1:00 PM – 2:00 PM Lunch Break**.
   - Maximum 2 active events per student and per team.
   - Atomic `RegistrationValidationService` checks every round (combined or separate) across all team members inside one `@Transactional` with sorted pessimistic database locks.
   - A round ending at 11:45 AM can be followed by one beginning at 11:45 AM. Overlap checks compare every scheduled interval for each participant.
   - Teams receive a private **Team Lead Workspace** link at `/team/:accessToken`. Keep this link private. Anyone who has it can view the workspace until archival.

2. **Registration decisions and messages**
   - The Event Head at `/event-lead` manages one assigned event. They can add entries, approve or reject pending registrations, manage team rosters, check attendance, message participants, prepare question banks, read results and request retests.
   - Approval confirms the registration. Each participant receives a User ID and event details after the transaction commits.
   - The single Admin manages assignments, events, round schedules and venues. Admin can override registration decisions with an audited reason and has final authority on retests. The staff coordinator name is display text only.

3. **HackerRank-Style Proctored Online Test Module (`/student/dashboard`, `/student/exam/:attemptId`, `/admin/tests`)**
   - Admin approves Question Banks and runs **LIVE** or **PRACTICE** tests (MCQ + Coding/Text with starter code).
   - Auto-saves answers, enforces live countdown timers, disables clipboard/right-click, issues **2 warnings** for tab switches/window blur, and **disqualifies & terminates on the 3rd violation**.
   - Live scores remain hidden until publication. Event Heads can request reviews from `/event-lead/results`. Admin decides each case in `/admin/retests`.

4. **Horizontal Scalability**
   - Stateless JWT authentication with `tokenVersion` logout revocation.
   - Redis 7 shared cache (`events`, `public_events`, `schedule`).
   - Docker Compose deployment with **3 Spring Boot backend replicas behind Nginx** (`least_conn` + `keepalive 32`) + MySQL 8 + Redis 7.

---

## Seeded events and schedule

20 January 2027 · 10:30 AM – 4:15 PM IST

| Time | Event | Round | Venue |
|---|---|---|---|
| 10:30–11:45 | Debugging - BUGQUEST | Prelims & Mains | Lab |
| 10:30–11:45 | Software Contest - CODEFLUX | Prelims & Mains | Lab |
| 10:30–11:45 | Marketing - ADSPARK | Prelims & Mains | Multipurpose Auditorium |
| 11:45–13:00 | Web Design - WEBORA | Prelims & Mains | Lab |
| 11:45–13:00 | AI Event - GENIX | Prelims & Mains | Lab |
| 11:45–13:00 | Quiz - QUBIX | Prelims | CCS AC Seminar Hall |
| 11:45–13:00 | Personality Contest - PERSONIA | Prelims | Classroom |
| 13:00–14:00 | **Lunch break** | | |
| 14:00–15:00 | Quiz - QUBIX | Mains | Multipurpose Auditorium |
| 14:00–15:00 | Connection - LINKTRON | Prelims | Golden Jubilee AC Seminar Hall |
| 15:00–15:45 | Connection - LINKTRON | Mains | Multipurpose Auditorium |
| 15:45–16:15 | Personality Contest - PERSONIA | Mains | Multipurpose Auditorium |

[festival.json](backend/src/main/resources/festival.json) supplies the initial program and offline fallback.
After migration V22, startup replaces the old slots once for the eight original titles. Subsequent schedule edits in Admin are preserved.
The two shared Lab slots intentionally trigger the existing venue warnings.

---

## Local Development Setup

### Prerequisites
- JDK 17 and the included Maven wrapper
- Node.js 20+
- MySQL 8 (for non-Docker local backend run) and optional Redis 7 (falls back to `CACHE_TYPE=simple` if preferred locally)

### 1. Configure Environment Variables
For Maven, use `backend/.env` or export environment variables in the shell.
The repository-root `.env` is for Docker Compose. From the root, create a
local file only if you don't already have one.
```powershell
if (!(Test-Path backend/.env)) { Copy-Item .env.example backend/.env }
```
Replace placeholders before starting. Maven loads the file as Java properties.
Use unquoted `KEY=value` entries. Keep the file private and out of Git.
- Set `DB_URL`, `DB_USERNAME` and `DB_PASSWORD` for the application account. Remove `MYSQL_ROOT_PASSWORD` from the Maven file. It is only needed for Docker database setup.
- Set `JWT_SECRET` to the existing deployment key for shared sessions. For a new deployment use a securely generated random key of at least 32 bytes.
- Set `ADMIN_EMAIL` to the sole administrator inbox before startup. Changing this value moves administrative access to the new address. Keep `HEAD_SEED_PATH=heads.private.csv` in the backend directory and store that file privately.
- Set `REDIS_HOST` and `REDIS_PORT` for Redis. Use `CACHE_TYPE=simple` for standalone development without Redis.
- For the existing local Compose deployment, use the published loopback ports for MySQL and Redis in `backend/.env`. The stock Compose file keeps both services private. Use `docker compose port mysql 3306` and `docker compose port redis 6379` to check the active mappings.
- `GOOGLE_FORM_SECRET` & optional `GOOGLE_SHEET_ID`
- For authenticated SMTP, configure `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME` and `MAIL_PASSWORD`. SMTP authentication and STARTTLS default to enabled. Sign in at `/login` or `/admin/login` using a registered email or User ID.

### 2. Run Backend (Java 17 / Spring Boot 3)
```powershell
cd backend
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-17'  # Adjust if installed elsewhere
.\mvnw.cmd spring-boot:run
```

Wait for `Started BootfeetApplication`, then check [backend health](http://localhost:8080/api/public/health).
If it reports `UP`, Spring is already running. Keep that terminal open. To restart,
press Ctrl+C in that terminal and wait for Maven to exit before running the command again.
Opening the API root at `/` without a token returns HTTP 401.
The API runs on 8080. The local Docker gateway on 18081 serves its own frontend and backend replicas.

### 3. Run Frontend (React 18 / Vite)
```powershell
npm ci --prefix frontend
npm run dev
```
Run these commands from the repository root. Vite serves `http://localhost:5173`.
Set `VITE_API_BASE_URL=/api` in `frontend/.env.development.local` to use the Vite proxy.
It targets Spring on `http://localhost:8080`. Start Spring separately for development.
For Docker use the published gateway directly (for example, `http://127.0.0.1:18081`
if published there). The Docker frontend and API share that origin.
An absolute `VITE_API_BASE_URL` bypasses the proxy. Run `npm test` and `npm run build`
from the root for frontend checks.

---

## Production Docker + Load Balancer Deployment

Before starting an existing deployment, check `docker compose ls -a` and `docker compose config --volumes`. Keep its project name, overrides and MySQL volume. The setup below is for a new deployment.

Starts MySQL 8, Redis 7, 3 backend replicas (`backend-1`, `backend-2`, `backend-3`), frontend, and Nginx load balancer on port `80`:

```bash
test -f .env || cp .env.example .env
# Configure database, JWT key, admin inbox, SMTP and FRONTEND_URL in .env.
# Provide backend/heads.private.csv for the read-only bind mount.
docker compose up --build -d
```

Open `http://localhost` (or the configured domain behind a TLS reverse proxy). Set `FRONTEND_URL` to that exact origin in the Compose environment.

After source changes, rebuild before starting the replicas. If all three use the same image tag in a local override, run `docker compose build backend-1 frontend` followed by `docker compose up -d --no-build`. Verify `docker compose ps` and `docker compose logs --tail=200 backend-1`. A replica reporting migrations only through V13 against a V23 schema is stale. V21 already removed the coordinator account link. Keep Hibernate validation enabled.

The 11 published slots are defaults for new schedules. Existing saved rounds keep their IDs, venues and times when the V22 nicknames are initialized.

---

## Google Form Integration Setup

1. Open your Google Form linked Google Sheet → **Extensions → Apps Script**.
2. Paste `backend/google-apps-script.gs`.
3. In Script Properties set `BOOTFETE_WEBHOOK_URL` to `https://<your-domain>/api/integrations/google-form` and `GOOGLE_FORM_SECRET` to the same value configured in Spring.
4. Add an **On form submit** trigger for `onFormSubmit`.
5. Invalid / clashing submissions are captured automatically in `registration_conflicts` and visible inside Event Head and Admin portals.

## Admin API documentation

Sign in as an administrator and open **API Documentation** at `/admin/api`.
The page loads the protected OpenAPI specification from `GET /api/admin/openapi`.
Only GET requests can be tried from Swagger UI. They use the current session.
Local and Docker URLs are `http://localhost:5173/admin/api` and
`http://127.0.0.1:18081/admin/api` for the published development stack.

## Mail and browser alerts

For Gmail set MAIL_HOST=smtp.gmail.com, MAIL_PORT=587, MAIL_USERNAME and
MAIL_PASSWORD in the private backend configuration. Use a Gmail app password
without spaces. The SMTP connection requires verified STARTTLS. The dashboard
reports whether settings are present. Delivery requires a successful send.

Browser alerts are optional. Use the Firebase Web app's public values in
`frontend/.env.local` (see `frontend/.env.example`). Docker uses build arguments
from its Compose environment. Rebuild the frontend after changing these values.
Set FIREBASE_PROJECT_ID and the matching public FIREBASE_VAPID_PUBLIC_KEY in
the backend configuration. Use the public key under Firebase project settings,
Cloud Messaging, Web Push certificates. Enable the FCM HTTP v1 API and supply
Google Application Default Credentials with permission to send FCM messages.
For a local credential file, set GOOGLE_APPLICATION_CREDENTIALS in the process
environment before starting Java. In containers use workload identity or
mount credentials read-only outside the image and set that environment variable
to the container path. Never put server credentials in the frontend.

When configured, signed-in users can enable alerts from their portal on HTTPS
or localhost. The last browser enrolled per user is stored in Redis for 30 days.
Sign-out attempts to remove the subscription. Committed message notifications
send a generic alert without message contents. Clearing Redis requires re-enrollment.
Use a dedicated Firebase project for production if audience isolation is required.

---

## Running Automated Tests

```powershell
cd backend
./mvnw test
```
See also:
- [Database Schema & ER Diagram](docs/DATABASE_SCHEMA.md)
- [REST API Documentation](docs/API_DOCUMENTATION.md)
- [Architecture & Sequence Diagrams](docs/ARCHITECTURE_AND_FLOWS.md)
