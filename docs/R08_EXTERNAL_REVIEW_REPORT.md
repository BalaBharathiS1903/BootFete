# R08 · External review

**BLOCKED for external submission.** The installed CodeRabbit CLI reported 0.9.9. The earlier authenticated check does not prove that this repository has an active review integration. No repository-specific CodeRabbit configuration was found in the working root. The earlier automatic approval review rejected submission because the diff contains private code. This run did not request or attempt another upload. No repository history or patch was transferred to a review service.

## Local review handoff

Start at the [baseline](RELEASE_GATE_BASELINE.md). Review changes to the Google trigger and import preflight, backend build profiles, Swagger resource version and tests, Compose image sharing, port guard, browser retry and unload behavior, and npm overrides. Reviewers should particularly check the intended eight-field contract versus legacy defaults, crash recovery for unfinished attempts, historical V23 delivery keys and rollout ordering.

The local security checks cover candidate secret patterns, source and dependency inventories, Docker configuration, unit tests and controlled HTTP behavior. They provide no external review attestation. The change set shares a dirty working tree with unrelated prior work. Prepare a minimal diff excluding .env, local seeds, test logs, generated artifacts and history. Repository owners must explicitly authorize both destination and content before external submission. No push or deployment was performed.
