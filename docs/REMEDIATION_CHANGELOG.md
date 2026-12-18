# Remediation changelog

## 17 December 2026

MySQL readiness now requires application credentials over TCP. Spring waits for startup runners and SQL before reporting ready. Redis uses a versioned namespace with typed lists and invalidates event counts after registration or approval changes. Excel export avoids host font metrics. Postman adds readiness, event and schedule checks with unique delivery IDs. The student answer queue preserves pending edits and flushes before submission. Admin screens now retain applied export filters, discard cancelled secrets and stale reasons, handle partial data and refresh live monitoring.

Work started from an already modified checkout. The changes below describe this session. Existing source files and staged work remain in place.

* Authentication and credentials — SecurityConfig, GlobalExceptionHandler, FormSecretFilter, JwtAuthFilter, CacheConfig, UserManagementService, EmailService, AdminUsersPage, ChangePasswordPage and api/client.js. Tightened access, restricted error content, changed temporary credential delivery and retained replacement tokens.
* Registration and approval — RegistrationDto, RegistrationValidationService, StudentResolutionHelper, ApprovalService, RegistrationRepository, RegistrationConflictRepository and RegisterPage. Added service-level bean validation, consistent identity matching, locked decisions, stored roster reuse, read-committed registration and duplicate protection. React hides manual member fields when a saved roster is selected.
* Google and imports — google-apps-script.gs, IntegrationController, GoogleFormRequest, ImportService, FormDeliveryService and V12__form_delivery_receipts.sql. Implemented successful delivery receipts, private read-token support, response limits, header checks, count compatibility and explicit conflict status. No prior Flyway migration was edited.
* Messaging and reports — MessagingService, MessageRepository, StudentEventRepository, ExcelExportService and QuestionBankService. Bound direct recipients to events, limited private reads, loaded team members before export, batched qualification lookups, and removed raw parser errors.
* Delivery — backend/pom.xml excludes test configuration from production resources. Docker ignore files exclude generated and sensitive material. Compose selects prod, orders replicas and waits for health. Frontend package manifest and lockfile contain the Router security update.
* Verification — RoleAccessAndWorkflowTest, frontend/src/api/client.test.js, frontend/src/components/admin/ProtectedRoute.test.js, postman/BOOTFETE.postman_collection.json and postman/run.cjs. See TESTING_REPORT.md for results and remaining gaps.

Review every new source, migration, test and document when preparing a commit. A tracked-only diff omits several required controllers. No commit or push was made.

CodeRabbit follow-up touched StartupSecurityValidator, DataSeeder, AdminUserController, AdminUsersPage, ExamService, QuestionBankService, ApprovalService, RegistrationRepository, RegistrationValidationService, ImportService, EmailService, MessagingService and UserManagementService. Added individual temporary password setup with administrator reauthentication. See CODERABBIT_REVIEW_REPORT.md for classifications.

LegacyMigrationGuard and LegacyMigrationGuardTest protect populated legacy installations. AdminRegistrationController now returns the updated registration directly. RegistrationService and PublicRegistrationController limit staff data on public pages. AdminParticipantsPage and ImportService now support rollback previews. Updated .env.example with Sheets parameters and individual onboarding guidance.

Second review changes include V13__pending_manual_grading.sql, Answer, Result, Message, ExamDto, ExamService, AdminTestController, AttemptRepository, ResultRepository, ViolationRepository, MessageRepository, MessagingService, EmailService, ApprovalService, QuestionBankService, GlobalExceptionHandler, AdminTestsPage and StudentExamPage. Unkeyed written answers now await an audited administrator decision. Requests to email a message no longer imply delivery.
