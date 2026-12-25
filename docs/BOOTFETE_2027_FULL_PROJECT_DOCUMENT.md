# BOOTFETE 2027 — Full Project Document & Paid Google Cloud Deployment Guide (₹3,000 Budget)

**Institution:** Department of MCA, Bishop Heber College (Autonomous), Tiruchirappalli – 620 017  
**Event Date:** 20 January 2027 · 10:30 AM – 4:15 PM IST (`Lunch Break: 1:00 PM – 2:00 PM`)  
**Repository:** `https://github.com/BalaBharathiS1903/BootFete.git`  
**Cloud Target:** Google Cloud Platform (`asia-south1-a`, Mumbai) · **Paid Billing Source (No Free Tier)** · **₹3,000 INR Cap**  
**Prepared For:** Bala & BOOTFETE 2027 Organizing Committee · **Date:** 22 December 2026

---

## 1. Executive Summary & Seeded Program

BOOTFETE 2027 unifies public event discovery, atomic multi-event team registration (max 2 non-overlapping events, flat ₹150 fee rule with zero online payment processing), Google Form webhook synchronization, passwordless 6-digit OTP login, Event Head governance, Admin oversight, and a HackerRank-style proctored online exam portal.

| # | Event Title (Nickname) | Category | Format & Size | Prelims | Mains | Venue | Event Head & Staff Coordinator |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | Debugging - BUGQUEST | Technical | Individual (1) | 10:30–11:45 AM | Combined | Lab | Pramoth Kumar K / K. Mohamed Amanullah |
| 2 | Software Contest - CODEFLUX | Technical | Team (2–3) | 10:30–11:45 AM | Combined | Lab | Nithika M / Dr. Pearly Charles |
| 3 | Marketing - ADSPARK | Non-Technical | Team (3–5) | 10:30–11:45 AM | Combined | Multipurpose Auditorium | Atchaya V / Dr. H. B. Vincent Raj |
| 4 | Web Design - WEBORA | Technical | Team (2) | 11:45 AM–1:00 PM | Combined | Lab | Joash E / Dr. Florence Deepa. A |
| 5 | AI Event - GENIX | Technical | Individual (1) | 11:45 AM–1:00 PM | Combined | Lab | To be confirmed / To be confirmed |
| 6 | Quiz - QUBIX | Technical | Team (2–3) | 11:45 AM–1:00 PM | 2:00–3:00 PM | CCS AC Hall -> Auditorium | Arthi K / Dr. B. Arputhamary |
| 7 | Personality Contest - PERSONIA | Non-Technical | Individual (1) | 11:45 AM–1:00 PM | 3:45–4:15 PM | Classroom -> Auditorium | Benjamin Raj R / Dr. P. Thangaraju |
| 8 | Connection - LINKTRON | Non-Technical | Team (2–3) | 2:00–3:00 PM | 3:00–3:45 PM | Golden Jubilee -> Auditorium | Anirudh / Dr. M. S. Mythili |

### Technology Stack

| Layer | Technology / Version | Purpose in BOOTFETE 2027 |
| --- | --- | --- |
| Frontend SPA | React 18.3.1, Vite 7.3.8, Tailwind CSS, HeroUI v2.7 | Public portal, registration wizard, Student/Event Head/Admin workspaces |
| Isolated Auth UI | React 19 + HeroUI v3.2.9 (frontend/otp-ui) | Dedicated two-step email/User ID 6-digit OTP verification card |
| Backend Core | Java 17, Spring Boot 3.3.5, Spring Security, JPA | Stateless REST APIs, pessimistic registration validation, proctored exam engine |
| Database & Schema | MySQL 8.0 + Flyway Migrations (V1–V24) | Authoritative relational store with sorted FOR UPDATE row locking |
| Distributed Cache | Redis 7 (Alpine) + Spring Cache | Shared events/schedule TTL caches (120–300s) & Web Push subscriptions |
| Reverse Proxy / LB | Nginx 1.27 Alpine (least_conn + keepalive 32) | TLS termination, rate-limiting (10r/s auth, 20r/s reg), 3-replica routing |
| Notifications & Intake | Spring Mail (SMTP STARTTLS), Apps Script Webhook, Apache POI | OTP delivery, confirmation receipts, Google Form sync, XLSX/CSV exports |
| Cloud Hosting | Google Cloud Platform (Mumbai asia-south1-a, Paid Billing) | Docker Compose deployment on Ubuntu 24.04 LTS within ₹3,000 INR budget |

---

## 2. System Architecture & Horizontal Scalability

![Figure 2.1](images/diag_01_system_architecture.png)
*Figure 2.1: Production Docker & Google Cloud Load-Balanced Architecture (Nginx -> 3x Spring Boot -> MySQL 8 & Redis 7).*

---

## 3. Database Schema & Flyway Migrations (V1–V24)

![Figure 3.1](images/diag_02_database_er.png)
*Figure 3.1: MySQL 8 Database Schema & Entity Relationships across Flyway Migrations V1–V24.*

| Table Group | Core Tables | Primary Responsibility & Integrity Constraints |
| --- | --- | --- |
| Identity & Access | roles, users, audit_logs | Stores ADMIN, EVENT_HEAD, STUDENT accounts, OTP hashes, cooldowns, 5-attempt lockouts (V23), and token_version for instant JWT revocation. |
| Events & Venues | events, event_information, rounds, venues | Holds the 8 fest competitions, flat INR 150 price field, coordinator display text, round timings (PRELIMS/FINALS/PRELIMS_MAINS), and campus halls. |
| Registration Core | students, teams, team_members, registrations, student_event | Enforces max 2 active events per student and zero time overlaps; student_event has UNIQUE(student_id, event_id). |
| Intake & Conflicts | registration_conflicts, form_delivery_keys, registration_forms | Captures failed Google Form / CSV rows for Event Head review and enforces idempotent webhook replay protection (V24). |
| Online Exam Engine | question_banks, questions, tests, test_questions, attempts, answers, violations, results, attempt_decisions | Manages MCQ and coding banks, live/practice tests, server-timed attempts, 3-strike anti-cheat logging, score publication isolation, and Admin retest approvals. |
| Communications | messages, notifications | Event-scoped and registration-threaded portal messaging with optional SMTP dispatch and student alerts. |

---

## 4. Application Page Gallery (All 21 Live Screenshots)

### Figure 4.1
![Figure 4.1](images/01_landing_hero.png)
*Public Landing Page Hero — BOOTFETE2K27 / AGENTIX branding, event date, live countdown timer, and flat ₹150 banner.*

### Figure 4.2
![Figure 4.2](images/02_landing_events.png)
*Landing Page Event Showcase — Technical and Non-Technical category switcher with round schedule summaries.*

### Figure 4.3
![Figure 4.3](images/03_events_directory.png)
*Events Directory (/events) — Filterable catalog with custom competition illustrations, team sizes, and active counts.*

### Figure 4.4
![Figure 4.4](images/04_event_detail_qubix.png)
*Event Detail Page (/events/3 — Quiz - QUBIX) — Prelims/Mains timings, venue mapping, Event Head, and Staff Coordinator.*

### Figure 4.5
![Figure 4.5](images/05_schedule_venues.png)
*Official Event Schedule & Venues (/schedule) — Rounds & Venue Board featuring the 1:00 PM – 2:00 PM Lunch Break.*

### Figure 4.6
![Figure 4.6](images/06_public_register.png)
*Public Registration Wizard (/register) — Real-time time-clash detection, team leader form, and dynamic squad roster.*

### Figure 4.7
![Figure 4.7](images/07_status_lookup.png)
*Live Registration Status Tracker (/status) — Email + Roll Number lookup showing Confirmed Portal ID and Finalist status.*

### Figure 4.8
![Figure 4.8](images/08_team_workspace.png)
*Team Lead Workspace (/team/:accessToken) — Private bearer-link squad roster, registered events, and Event Head messages.*

### Figure 4.9
![Figure 4.9](images/09_login_identify.png)
*Unified Portal Sign-In (/login — Step 1) — Passwordless Email or User ID entry serving Students, Event Heads, and Admin.*

### Figure 4.10
![Figure 4.10](images/10_login_otp_verify.png)
*Unified Portal Sign-In (/login — Step 2) — Isolated React 19 / HeroUI v3 6-digit OTP entry with masked email & cooldown.*

### Figure 4.11
![Figure 4.11](images/11_student_dashboard.png)
*Student Participant Workspace (/student/dashboard) — Confirmed schedules, LIVE/PRACTICE online tests, published scores & alerts.*

### Figure 4.12
![Figure 4.12](images/12_student_exam_mcq.png)
*Proctored Online Exam Engine — Fullscreen MCQ mode displaying live timer, question palette, auto-save status & strike counter.*

### Figure 4.13
![Figure 4.13](images/13_student_exam_coding.png)
*Proctored Online Exam Engine — Coding question mode with read-only starter code block and locked copy/paste editor.*

### Figure 4.14
![Figure 4.14](images/14_eventlead_dashboard.png)
*Event Head Desk (/event-lead) — Single-event KPIs, round timings, conflict shortcut, and interactive standings manager.*

### Figure 4.15
![Figure 4.15](images/15_eventlead_registrations.png)
*Event Head Roster & Check-In (/event-lead/registrations) — Approve/Reject queue, venue check-in, finalist toggle & manual entry.*

### Figure 4.16
![Figure 4.16](images/16_admin_overview.png)
*Administrator Overview (/admin) — Global KPI cards, recent team registrations, pending actions, and recent audit activities.*

### Figure 4.17
![Figure 4.17](images/17_admin_events.png)
*Admin Events & Venues (/admin/events) — 8 fest competitions, venue double-booking warnings, and round schedule controls.*

### Figure 4.18
![Figure 4.18](images/18_admin_tests.png)
*Admin Online Test Control (/admin/tests) — Start, Pause, Resume, End, Live Monitor, Question Banks, and Publish Results.*

### Figure 4.19
![Figure 4.19](images/19_admin_retests.png)
*Admin Retest Requests (/admin/retests) — Violation audit timeline (WINDOW_BLUR, FULLSCREEN_EXIT, TAB_SWITCH) and Approve/Reject actions.*

### Figure 4.20
![Figure 4.20](images/20_admin_head_access.png)
*Admin Event Head Access (/admin/head-access) — Single-use 5-minute login invitation dispatch and account assignment matrix.*

### Figure 4.21
![Figure 4.21](images/21_admin_participants.png)
*Admin Participants Directory (/admin/students) — Cross-event registration lookup, attendance status, and formula-safe CSV export.*

---

## 5. REST API Inventory & Google Form Integration

| Domain | Key Endpoints | Auth & Role | Highlights |
| --- | --- | --- | --- |
| Public Discovery | GET /api/public/events, /events/{id}, /schedule, /health | Public | Redis-cached event catalog, lunch break & venue schedule, DB/Redis readiness probe |
| Public Registration | POST /api/public/registrations, /history; GET /api/public/teams/{accessToken} | Public / Bearer Link | Atomic validation across team members; returns private UUID team link & receipt |
| Passwordless Auth | POST /api/auth/send-otp, /verify-otp, /otp, /login, /logout; GET /api/auth/me | Public -> JWT | 6-digit single-use OTP (5 min TTL), 30s resend cooldown, 5-fail lockout, tokenVersion revocation |
| Google Intake | POST /api/integrations/google-form | X-FORM-SECRET | Processes Apps Script webhook with SHA-256 X-FORM-DELIVERY-ID idempotency |
| Event Head Desk | GET /api/event-lead/dashboard, /registrations, /retests; PATCH /approve, /reject, /check-in, /qualify | EVENT_HEAD (Scoped) | Strictly scoped to assigned single event; supports manual entry, bulk confirm & standings |
| Online Exam (Student) | GET /api/student/dashboard; POST /tests/{id}/start, /submit, /violations; PUT /answer | STUDENT (Own Attempt) | Server clock sync, serialized autosave queue, 2 warnings + 3rd strike disqualification |
| Admin Governance | /api/admin/dashboard, /events, /registrations, /users, /head-access, /tests, /retests, /audit-logs, /openapi | ADMIN | Full overrides with reason, Question Bank approval, Live Test monitor, Retest decisions & XLSX export |

## 6. Security & Proctoring Controls

- **Stateless JWT & Token Revocation:** Versioned bearer tokens (`token_version`) revoke sessions immediately on logout, role change, or student profile edit.
- **Passwordless OTP Hardening:** 6-digit single-use codes expire in 5 minutes, enforce a 30-second resend cooldown, lock accounts for 15 minutes after 5 failed attempts, and cap IP sends at 30 per 10 minutes (V23).
- **Fullscreen Proctored Guard:** Blocks clipboard, right-click, and restricted shortcuts; logs focus/blur via `focusLoss.js`; issues 2 warnings and disqualifies on Strike 3.
- **Nginx & Export Safety:** Redacts query strings and team bearer tokens from Nginx logs; CSV exports neutralize spreadsheet formula injection (`=`, `+`, `-`, `@`).

## 7. Quality Assurance & Readiness Summary

| Verification Suite | Observed Scope & Result | Key Coverage Established |
| --- | --- | --- |
| Backend Clean Maven Suite | 43 / 43 JUnit tests passed (0 failures, 0 skipped) | Flyway V1–V24 migrations, registration locks, RBAC/ownership, OTP cooldown/lockouts, retests, webhook receipts |
| JaCoCo Code Coverage | 78.9% lines (4,098/5,196), 58.0% branches (1,430/2,466) | Measured on isolated clean Maven verify profile; 76.5% instruction coverage |
| Newman API Integration | 15 requests, 37 / 37 assertions passed | Executed against live loopback Spring server covering public, auth, admin & invalid webhook paths |
| Frontend Unit & Static Checks | 14 Node tests, 2 Jest tests, ESLint, TypeScript checkJs, Vite build passed | Answer queue offline retry, focus-loss gate, session cleanup, clash validation, zero prod npm audit vulnerabilities |
| Playwright Browser E2E | 11 / 11 scenarios passed (7 experience + 4 portal w/ MySQL & Mailpit) | Responsive widths (320–1440 px), OTP flow, admin persistence, 3-strike disqualification, retest reassignment |
| Open Pre-Event Release Gates | Pending staging sign-off (per 22 Dec 2026 Readiness Report) | Authenticated NVD Java SCA refresh, live HTTPS Google Form/SMTP/FCM verification, and 600-user GCP load test |

---

## 8. BOOTFETE-2027 – Step-by-Step Paid Server Deployment (₹3,000 INR Budget)

> **Paid Billing Policy:** All `$300` Free Trial / Free Tier guidance is removed. This deployment uses an active **Paid Google Cloud Billing Source** configured to fit strictly inside a **₹3,000 INR total budget** (estimated **₹2,864 INR inclusive of 18% GST**).

### Step 1 – Create Your Paid Google Cloud Server

| Setting | Paid ₹3,000 Baseline Value | Notes |
| --- | --- | --- |
| Billing Account | Paid Billing Source (Pay-As-You-Go) | Free Tier / $300 Free Trial removed; GCP Budget Cap Alerts enabled |
| Project | BOOTFETE-2027 | Dedicated production project |
| Server Name | bootfete-server | Primary Compute Engine VM |
| Region / Zone | Mumbai (asia-south1) / asia-south1-a | Lowest latency (~15–35 ms) for Bishop Heber College, Trichy |
| Baseline Machine Type | e2-small (2 vCPU shared, 2 GB RAM) | Runs 1 Spring Boot replica + MySQL 8 + Redis 7 + Nginx with 2 GB swap during normal registration days |
| Peak Event Machine Type | e2-standard-4 (4 vCPU, 16 GB RAM) | Temporary Step 7 upgrade on 18 Jan (Load Test) & 20 Jan (Main Event) running all 3 backend replicas |
| Operating System | Ubuntu 24.04 LTS (x86_64) | Minimal server image with Docker Engine & Compose v2 |
| Boot Disk Storage | 30 GB Balanced persistent disk (pd-balanced) | Right-sized for Ubuntu, Docker images (~4 GB), DB volume & automated backups |
| Firewall Rules | HTTP (80) & HTTPS (443) Enabled | Ports 3306 (MySQL) and 6379 (Redis) MUST remain closed externally |
| Estimated Total Spend | ₹2,864 INR total (incl. 18% GST) | Covers 1-month paid window (22 Dec 2026 – 22 Jan 2027) within ₹3,000 budget |

### Step 2 – Reserve a Static IPv4 Address (`bootfete-static-ip`)

1. Open **VPC Network → IP addresses → External IP addresses**.
2. Locate the IP attached to `bootfete-server` → three-dot menu (⋮) → **Promote to static IP address**.
3. Name it `bootfete-static-ip` and click **Reserve** (`~$0.005/hr` while attached to running VM; release after 22 Jan 2027 to avoid `$0.01/hr` unattached charges).

### Step 3 – Connect via SSH & Step 4 – Update Ubuntu + Configure 2 GB Swap

```bash
sudo apt update && sudo apt upgrade -y
sudo apt install -y git curl ca-certificates unzip certbot python3-certbot-nginx
sudo fallocate -l 2G /swapfile && sudo chmod 600 /swapfile && sudo mkswap /swapfile && sudo swapon /swapfile
echo '/swapfile none swap sw 0 0' | sudo tee -a /etc/fstab
free -h && nproc && df -h
```

### Step 5 – Install Docker & Docker Compose v2

```bash
sudo apt install -y docker.io docker-compose-v2
sudo systemctl enable --now docker && sudo usermod -aG docker $USER
sudo docker --version && sudo docker compose version && git --version
```

### Step 6 – Deploy BOOTFETE from GitHub (`BalaBharathiS1903/BootFete`)

```bash
cd /opt && sudo git clone https://github.com/BalaBharathiS1903/BootFete.git bootfete
sudo chown -R $USER:$USER /opt/bootfete && cd /opt/bootfete
cp .env.example .env && nano .env
echo 'name,email,event,number,phone' > backend/heads.private.csv && chmod 600 .env backend/heads.private.csv
sed 's/server backend-2:8080/# server backend-2:8080/; s/server backend-3:8080/# server backend-3:8080/' nginx/nginx.conf > nginx/nginx.baseline.conf
# Launch 1-replica baseline (~850 MiB RAM on e2-small) behind host Nginx + Certbot TLS
docker compose -f docker-compose.yml -f docker-compose.baseline.yml up --build -d
sudo apt install -y nginx && sudo certbot --nginx -d yourdomain.com
curl -fsS http://127.0.0.1:18081/api/public/health
```

### Step 7 – Upgrade RAM for Load Test & Main Event (And Downgrade After)

| Setting | Baseline (Registration Weeks) | Peak Upgrade (Load Test & Event Day) |
| --- | --- | --- |
| Machine type | e2-small | e2-standard-4 |
| vCPU | 2 (shared) | 4 (dedicated) |
| RAM | 2 GB (+ 2 GB swapfile) | 16 GB |
| Storage | 30 GB pd-balanced | 30 GB pd-balanced (Keep unchanged) |
| Active Backend Replicas | 1 replica (backend-1) | 3 replicas (backend-1, backend-2, backend-3) |
| Hourly Rate (Mumbai) | ~$0.0201 / hr (~₹1.71 / hr) | ~$0.1610 / hr (~₹13.69 / hr) |

```bash
# On upgraded e2-standard-4 (16 GB RAM): launch all 3 Spring Boot replicas on 127.0.0.1:18081
docker compose -f docker-compose.yml -f docker-compose.peak.yml up -d
sudo docker ps -a
```

### Step 8 – Paid Event Scaling Schedule (22 Dec 2026 – 22 Jan 2027)

| Date | Operational Action | Machine Type | RAM | Expected Load |
| --- | --- | --- | --- | --- |
| 22 Dec 2026 | Deploy application on Paid Billing Account & verify HTTPS + backups | e2-small | 2 GB | Registration & Admin setup |
| 23 Dec 2026 – 17 Jan 2027 | Continuous public registration, Google Form intake & Event Head approvals | e2-small | 2 GB | Daily student traffic |
| 18 Jan 2027 (12 hrs) | Upgrade to 16 GB, scale to 3 backend replicas & load test 600 simulated users | e2-standard-4 | 16 GB | 600 simulated concurrent users |
| 19 Jan 2027 | Downgrade after load test verification; freeze config & pre-event DB snapshot | e2-small | 2 GB | Final rehearsal & checks |
| 20 Jan 2027 (24 hrs) | Upgrade before 7:00 AM IST; run Main Event with 3 replicas & proctored exams | e2-standard-4 | 16 GB | 500 simultaneous students |
| 21 Jan 2027 | Downgrade to baseline; export final XLSX/CSV reports & audit archive | e2-small | 2 GB | Post-event reporting |
| 22 Jan 2027 | Download final MySQL dump, delete VM & release static IP to stop paid billing | Stopped / Deleted | 0 GB | Billing reduced to ₹0 |

### Step 9 – Paid Budget Governance (₹3,000 INR Cap)

![Figure 8.1](images/diag_03_gcp_paid_budget.png)
*Figure 8.1: Paid Google Cloud Billing Plan vs. Removed Free-Trial Draft — Staying strictly inside the ₹3,000 INR budget.*

| Line Item (Mumbai asia-south1 · Paid Source) | Usage Basis (22 Dec 2026 – 22 Jan 2027) | USD Est. | INR Est. (₹85/$) |
| --- | --- | --- | --- |
| Baseline VM Compute (e2-small · 2 GB RAM) | 708 hours @ $0.0201/hr (~29.5 days) | $14.23 | ₹1,210 |
| Peak Event & Load Test Burst (e2-standard-4 · 16 GB RAM) | 36 hours @ $0.1610/hr (12h on 18 Jan + 24h on 20 Jan) | $5.80 | ₹493 |
| Balanced Persistent Disk (pd-balanced) | 30 GB × 1 month @ $0.12/GB-month | $3.60 | ₹306 |
| Static External IPv4 (bootfete-static-ip) | 744 hours attached to running VM @ $0.005/hr | $3.72 | ₹316 |
| Network Egress & Backup Snapshots | ~10 GB outbound India/Asia traffic + snapshot buffer | $1.20 | ₹102 |
| Subtotal (Cloud Infrastructure Usage) | 31-Day Paid Operation Window | $28.55 | ₹2,427 |
| Estimated Applicable Tax (18% GST) | Standard India GCP Paid Billing Tax | $5.14 | ₹437 |
| GRAND TOTAL ESTIMATED COST | All-Inclusive Paid Deployment | $33.69 | ₹2,864 |
| Remaining Budget Reserve (Cap: ₹3,000) | ₹3,000 Budget − ₹2,864 Estimated Spend | $1.60 | ₹136 |

### Removed Free-Trial Draft vs. Approved Paid ₹3,000 Plan

| Parameter | Removed Free-Trial Draft | Approved Paid ₹3,000 Budget Plan |
| --- | --- | --- |
| Billing Model | $300 Free Trial Credits (90-day trial restrictions) | Paid Google Cloud Billing Source (Pay-As-You-Go, zero trial dependency) |
| Baseline VM | e2-standard-2 (8 GB RAM) running 24/7 for 3 months | e2-small (2 GB RAM + 2 GB swap) for normal weeks + e2-standard-4 (16 GB) for 18 & 20 Jan |
| Boot Disk | 50 GB pd-balanced ($6.00/mo) | 30 GB pd-balanced ($3.60/mo = ₹306/mo) |
| Active Duration | 3 months baseline ($194.25 + $11.59 = $205.84) | 1 month active window (22 Dec 2026 – 22 Jan 2027), then VM & IP deleted |
| Total Cost (INR) | ~₹17,496 (pre-tax) — Exceeds ₹3,000 by 5.8× | ₹2,864 (including 18% GST) — Fits cleanly inside ₹3,000 budget |