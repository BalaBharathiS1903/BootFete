# BOOTFETE integrations · 17 December 2026

## Local runtime

Use the admin portal at http://localhost:5173/admin/api or http://127.0.0.1:18081/admin/api.
Spring on port 8080 uses backend/.env. The local bfcheck16 Compose stack uses
the baseline docker-compose.yml, backend/target/bfcheck16/check.yml and
backend/target/bfcheck16/integrations/local.yml in that order. The last override
selects locally built images. Its private .env is in the same directory.
Keep these private files outside source control. Maven clean removes target,
including the local stack's support files. Preserve those files securely before cleaning.
After changes to local SMTP credentials, update both private environments and
restart Spring and recreate the app containers. No production deployment was made.

## Validation

Gmail accepted STARTTLS authentication (235). No email was sent. The React
and Docker browser checks both observed mail configured, login 200, admin
OpenAPI 200 with 93 distinct paths, a rendered Swagger UI, no sample review
section and push disabled. The API smoke tests enforce 401 for unauthenticated
spec access and 403 for the event lead. Six Node tests, 17 Java tests and 37
Postman assertions passed. One isolated MySQL migration test remained skipped.

## Firebase

Google rejected new project creation because of quota. BOOTFETE Web was registered
in the selected sparksense-98e94 project. Frontend web settings are in
frontend/.env.local. Push remains opt-in and disabled without both the Firebase
public VAPID key and server credentials. See README.md for setup. No delivery
test was performed. The browser SDK is loaded from the Firebase CDN on demand.

## Data cleanup

The backup backend/.local-backups/postman-20261217-095020.sql contains the 16
linked test rows. The cleanup matched four PM-TEST identifiers to example.org
addresses, four pending Google Form registrations, their event links and exact
delivery IDs. After restart the shared database had zero registrations, eight
events, 16 staff and one administrator. Audit history and test source files
were retained. The browser no longer displays the four hardcoded reviews.
