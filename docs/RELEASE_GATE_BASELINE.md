# Release baseline · 22 December 2026

Local branch codex/agentix-otp at 779c32d with 133 existing status entries. Source review builds on [the architecture and dependency inventory](../AUDIT_REPORT.md), [test evidence](../TEST_RESULTS.md), [API registry](../API_INVENTORY.md), [schema](../DATABASE_AUDIT.md) and [open issues](../REMAINING_ISSUES.md). These describe the working tree. The requested docs/API_INVENTORY.md is actually at the repository root.

## Observed before editing

- The pasted Maven spring-boot:run output ends with a bind failure on 8080. PID 16128 is a standalone BOOTFETE Java JAR returning healthy database and Redis checks. Vite listens on 5173. Compose gateway publishes loopback 18081, MySQL 13316 and Redis 16386. No Docker backend publishes host port 8080.
- Compose config and nginx -t succeeded. All three running replicas share image 35e3566fec7c and JAR hash 75d09b7cd7a5cec08d0077ae01b0b3c7b56c90037f4ee9fcb41ec50b66809340. The JAR includes V23 and lacks V24. The current MySQL history **already includes successful V24**, checksum 1326402476. The previous V23 database baseline is stale. Older writers can bypass the delivery key. Freeze intake during any approved replacement. No migration was run for this inspection.
- React 18, Router, Axios and Vite serve public, admin, assigned Event Head and student routes. React 19 login is an isolated build. Bearer team pages are distinct from staff accounts. Student exams queue writes, poll, warn twice and terminate on strike three. Client draft durability and asynchronous delivery are incomplete.
- Spring Boot 3.3.5, Java 17, JPA, Flyway, MySQL, Redis and Spring Mail support 144 recorded controller combinations. OTP and versioned bearer authorization are backed by persistent users and scoped guards. Intake uses webhook, CSV or Sheets, event locks, preview rollback and conflict records. Prior counts were 43 Java, 14 Node, 2 Jest, 11 Playwright, 37 nested Newman assertions and 97 observed MVC combinations. They are historical evidence only.
- Nginx uses least connections over three nodes, HTTP and URI-free gateway access logs. The local DB connection disables TLS. Compose uses prod profile and private seed mounts. Image layers and build cache are shared across projects. Docker reports 17.08 GB reclaimable builder cache globally. No safe project attribution was established. Volumes and unrelated projects must be preserved.

| Gate | Initial status | Evidence gap |
|---|---|---|
| R01 | PENDING_EXTERNAL_VERIFICATION | Real trigger, private read and alerts |
| R02 | FAIL | V23 binaries writing to V24, no end-to-end TLS proof |
| R03 | IN_PROGRESS | Previous 18 moderate development entries, Java SCA incomplete |
| R04 | IN_PROGRESS | 47 unobserved mappings and incomplete accessibility tests |
| R05 | IN_PROGRESS | Reconnect, duplicate submit, restart and mail loss |
| R06 | PENDING_EXTERNAL_VERIFICATION | Roster and history policy approval |
| R07 | IN_PROGRESS | Representative volumes and resource measurements missing |
| R08 | BLOCKED | Private review upload unauthorized |
| R09 | IN_PROGRESS | Separate ESLint versions and legacy compatibility |

All writes in the remaining verification plan use isolated databases and synthetic identities. Existing services, deploy credentials and history are outside the change set.
