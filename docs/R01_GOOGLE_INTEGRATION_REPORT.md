# R01 · Google Forms and Sheets

**PENDING_EXTERNAL_VERIFICATION.** Verification used a local deployment, synthetic Spring requests and a locally executed script failure path. No Google project or live trigger was changed.

## Contract and changes

In backend/google-apps-script.gs the linked spreadsheet's installable onFormSubmit trigger requires Full Name, Register Number, College, Department, Year, Email, Phone Number and Events Selected. Register Number accepts Roll Number and Email accepts Email Address. Fields map to name, registerNo, college, department, year, email, phone and eventTitles. Optional team data is parsed separately. A missing or blank required response stops this trigger before sending. This replaces silent defaults in the linked trigger. Legacy webhook and CSV defaults were preserved for compatibility. No new format restriction was invented for college registration numbers.

Set BOOTFETE_WEBHOOK_URL to the approved HTTPS host plus /api/integrations/google-form, GOOGLE_FORM_SECRET to the managed shared credential and BOOTFETE_ALERT_EMAIL to the monitored owner address in Script Properties. Install one spreadsheet submit trigger and grant its required URL fetch and mail permissions. Check the built-in failure notification too. Retries preserve the ID and payload. Permanent errors stop immediately. After retry exhaustion the handler emits a sanitized failure and optionally emails one alert. No row contents, response body, secret or URL is included in the message.

The Spring filter checks X-FORM-SECRET. FormDeliveryService claims the stable delivery ID and fingerprint transactionally with registration and receipts. V24 blocks reuse with different events. A failed registration rolls back its key. Legacy integrations without the header rely on normal registration duplicate detection. Changes to an accepted response require explicit reconciliation.

The admin Participants import uses POST with dryRun. ImportService uses the Sheets values API with a bearer token and no redirects for private reads. Configure GOOGLE_SHEET_ID, GOOGLE_SHEET_RANGE and GOOGLE_SHEETS_ACCESS_TOKEN separately. A token is not refreshed automatically. A public CSV fallback is only suitable for explicitly public sources. Keep participant sheets private. No live private credential was available. A failed HTTP status is surfaced without the upstream body. Missing sheet ID yields 400.

## Evidence and remaining checks

- The script tests cover eight omitted answers, field mapping, three failed transport attempts, stable payload, backoff and a single sanitized alert. The MailApp call was captured locally. No real mail was sent.
- Java tests cover unauthorized secret, invalid email and phone, missing fields, overlength register number, duplicate, corrected retry, disjoint changed selection, null Sheet cells, quoted CSV and oversized storage. Import preflight now also checks the UTF-8 size of serialized member JSON against the MySQL TEXT capacity before any row writes.
- Preview uses a rollback-only transaction and returns candidate counts. Import auditing can still append an intentional audit record. MySQL auto-increment gaps are possible. Valid rows can commit alongside explicit business conflicts. Never describe preview as zero database activity.
- For external sign-off, use an authorized private test sheet and synthetic unique identifiers. Verify successful delivery, exact replay, changed event conflict, bad secret denial, expired private token failure and notification receipt. Check Participants and Conflicts, compare business counts before and after preview, then commit and reconcile. Confirm no student fields in logs. Require a record of the trigger owner, time and counts without tokens.

## Three-node synthetic run

Two simultaneous requests with one delivery ID returned one import and one replay. Changing the event under that ID on another node raised one conflict. The admin registration search returned one matching entry. The MySQL snapshot recorded one delivery key, one Google Form registration, one conflict and zero duplicate student/event selections. A separate 12-row CSV preview reported 12 candidates and zero writes visible in the admin search. Committing yielded 12 matches in both the search and MySQL. These requests exercised the backend through controlled local clients. Live Google trigger identity, private Sheet fetch and alert delivery remain pending.
