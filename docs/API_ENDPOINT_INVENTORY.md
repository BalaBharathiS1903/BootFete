# BOOTFETE API endpoint inventory

Historical handler inventory with authentication corrections. Use [current workflows](API_DOCUMENTATION.md) and the admin OpenAPI specification for the complete deployed route list. JWT means an active user with a matching role and token version. Named roles require that JWT. Event assignment, registration ownership and confirmed enrolment can narrow access further. Public team routes require the opaque link. Login verifies a single-use email code.

Inputs name Java body DTOs, path variables, files or query parameters. See the linked controller folder for binding annotations and [DTOs](../backend/src/main/java/com/bhc/bootfeet/dto) for field definitions. Map responses have handler-specific keys. Caller matches use URL patterns and verbs within each source file and may include indirect references. A dash means no static caller identified. Direct means a literal route in RoleAccessAndWorkflowTest. Check includes dynamically built paths and unverified routes. See [test results](TESTING_REPORT.md).

Shared JSON errors use error and optional fields. Expect 400 for validation, 401 for missing credentials, 403 for denied access, 404 for missing resources, 405 for method mismatch, 409 for conflict, 413 for large uploads, 415 for content type, 423 for paused tests, 502 for Sheets failures, 503 for database unavailability and 500 for unexpected failures. Forms may return 207 for partial registration. See [controller sources](../backend/src/main/java/com/bhc/bootfeet/controller).

Method and path | Controller | Access | Inputs | Response | React candidates | Test
---|---|---|---|---|---|---
`DELETE /api/admin/events/{id}` | `AdminEventController.deleteEvent` | `ADMIN` | `Long id` | `Map<String, String>` | AdminEventsPage.jsx | Check
`DELETE /api/admin/question-banks/{id}/questions/{questionId}` | `AdminQuestionBankController.deleteQuestion` | `ADMIN` | `Long id, Long questionId` | `Map<String, String>` | — | Check
`DELETE /api/admin/registrations/{id}` | `AdminRegistrationController.deleteRegistration` | `ADMIN` | `Long id` | `void` | — | Check
`DELETE /api/admin/venues/{id}` | `AdminEventController.deleteVenue` | `ADMIN` | `Long id` | `void` | — | Check
`DELETE /api/event-lead/question-banks/{id}/questions/{questionId}` | `EventLeadQuestionController.deleteQuestion` | `EVENT_HEAD` | `Long id, Long questionId` | `Map<String, String>` | EventLeadQuestionsPage.jsx | Check
`GET /api/admin/analytics` | `AdminRegistrationController.getAnalytics` | `ADMIN` | — | `Map<String, Object>` | — | Check
`GET /api/admin/audit-logs` | `AdminRegistrationController.listAuditLogs` | `ADMIN` | — | `List<AuditLog>` | AdminAuditLogsPage.jsx | Check
`GET /api/admin/audit-logs/overrides` | `AdminRegistrationController.listOverrideLogs` | `ADMIN` | — | `List<AuditLog>` | AdminAuditLogsPage.jsx | Direct
`GET /api/admin/conflicts` | `AdminRegistrationController.listConflicts` | `ADMIN` | `Long eventId` | `List<RegistrationDto.ConflictView>` | AdminConflictsPage.jsx | Direct
`GET /api/admin/dashboard` | `AdminRegistrationController.getDashboard` | `ADMIN` | — | `AdminDashboardDto` | AdminDashboardPage.jsx | Direct
`GET /api/admin/email/status` | `AdminRegistrationController.getEmailStatus` | `ADMIN` | — | `Map<String, Object>` | AdminDashboardPage.jsx | Check
`GET /api/admin/events/venue-warnings` | `AdminEventController.getVenueWarnings` | `ADMIN` | — | `List<EventDto.VenueConflictWarning>` | AdminEventsPage.jsx | Direct
`GET /api/admin/events` | `AdminEventController.getAllEvents` | `ADMIN` | — | `List<EventDto.EventView>` | AdminAuditLogsPage.jsx, AdminEventsPage.jsx, AdminParticipantsPage.jsx, AdminTestsPage.jsx, AdminUsersPage.jsx | Check
`GET /api/admin/question-banks/{id}` | `AdminQuestionBankController.details` | `ADMIN` | `Long id` | `Map<String, Object>` | AdminTestsPage.jsx | Check
`GET /api/admin/question-banks` | `AdminQuestionBankController.list` | `ADMIN` | `String status, Long eventId` | `List<QuestionBankDto.BankSummary>` | AdminTestsPage.jsx | Check
`GET /api/admin/registrations/export` | `AdminRegistrationController.exportToExcel` | `ADMIN` | `String query, Long eventId, RegistrationSource source, RegistrationStatus status` | `ResponseEntity<byte[]>` | AdminParticipantsPage.jsx | Direct
`GET /api/admin/registrations` | `AdminRegistrationController.listRegistrations` | `ADMIN` | `String query, Long eventId, RegistrationSource source, RegistrationStatus status` | `List<RegistrationDto.RegistrationView>` | AdminParticipantsPage.jsx | Check
`GET /api/admin/tests/{id}/live-monitor` | `AdminTestController.liveMonitor` | `ADMIN` | `Long id` | `Map<String, Object>` | AdminTestsPage.jsx | Check
`GET /api/admin/tests/{id}/results` | `AdminTestController.results` | `ADMIN` | `Long id` | `List<ExamDto.ResultItem>` | AdminTestsPage.jsx | Check
`GET /api/admin/tests` | `AdminTestController.listAll` | `ADMIN` | — | `List<ExamDto.TestSummary>` | AdminTestsPage.jsx | Check
`GET /api/admin/users` | `AdminUserController.listUsers` | `ADMIN` | `RoleName role` | `List<UserManagementDto.UserView>` | AdminUsersPage.jsx | Direct
`GET /api/admin/venues` | `AdminEventController.listVenues` | `ADMIN` | — | `List<VenueDto.VenueResponse>` | AdminEventsPage.jsx | Check
`GET /api/auth/me` | `AuthController.me` | `JWT` | — | `Map<String, Object>` | — | Direct
`GET /api/event-lead/conflicts` | `EventLeadController.listConflicts` | `EVENT_HEAD` | — | `List<RegistrationDto.ConflictView>` | EventLeadConflictsPage.jsx | Check
`GET /api/event-lead/dashboard` | `EventLeadController.dashboard` | `EVENT_HEAD` | — | `Map<String, Object>` | EventLeadDashboardPage.jsx, EventLeadMessagesPage.jsx, EventLeadQuestionsPage.jsx, EventLeadRegistrationsPage.jsx | Check
`GET /api/event-lead/question-banks/{id}` | `EventLeadQuestionController.details` | `EVENT_HEAD` | `Long id` | `Map<String, Object>` | EventLeadQuestionsPage.jsx | Check
`GET /api/event-lead/question-banks` | `EventLeadQuestionController.list` | `EVENT_HEAD` | — | `List<QuestionBankDto.BankSummary>` | EventLeadQuestionsPage.jsx | Check
`GET /api/event-lead/registrations` | `EventLeadController.listRegistrations` | `EVENT_HEAD` | `RegistrationStatus status` | `List<RegistrationDto.RegistrationView>` | EventLeadRegistrationsPage.jsx | Check
`GET /api/messages/admin/all` | `MessagingController.listAllForAdmin` | `ADMIN` | — | `List<MessageDto.MessageView>` | AdminAuditLogsPage.jsx | Direct
`GET /api/messages/event/{eventId}` | `MessagingController.listByEvent` | `JWT` | `Long eventId` | `List<MessageDto.MessageView>` | EventMessagesPanel.jsx, MessageThreadModal.jsx | Check
`GET /api/messages/registration/{registrationId}` | `MessagingController.listByRegistration` | `Admin or assigned staff` | `Long registrationId` | `List<MessageDto.MessageView>` | MessageThreadModal.jsx | Check
`GET /api/public/events/{id}` | `PublicEventController.getPublicEventDetails` | `Public` | `Long id` | `EventDto.EventView` | EventDetailPage.jsx | Check
`GET /api/public/events` | `PublicEventController.getOpenEvents` | `Public` | — | `List<EventDto.EventView>` | EventsPage.jsx, RegisterPage.jsx, EventsSection.jsx | Check
`GET /api/public/health` | `PublicHealthController.health` | `Public` | — | `ResponseEntity<Map<String, Object>>` | — | Check
`GET /api/public/schedule` | `PublicEventController.getSchedule` | `Public` | — | `Map<String, Object>` | SchedulePage.jsx, ScheduleSection.jsx | Check
`GET /api/public/teams/{accessToken}` | `PublicRegistrationController.getTeamPage` | `Public` | `String accessToken` | `RegistrationDto.TeamPageView` | TeamLeadPage.jsx | Check
`GET /api/student/attempts/{attemptId}/status` | `StudentExamController.attemptStatus` | `STUDENT` | `Long attemptId` | `Map<String, Object>` | StudentExamPage.jsx | Check
`GET /api/student/dashboard` | `StudentExamController.dashboard` | `STUDENT` | — | `Map<String, Object>` | StudentDashboardPage.jsx | Direct
`GET /api/student/results` | `StudentExamController.results` | `STUDENT` | — | `List<ExamDto.ResultItem>` | — | Direct
`PATCH /api/admin/events/{id}/toggle` | `AdminEventController.toggleEventStatus` | `ADMIN` | `Long id` | `EventDto.EventView` | AdminEventsPage.jsx | Check
`PATCH /api/admin/question-banks/{id}/approve` | `AdminQuestionBankController.approve` | `ADMIN` | `Long id, QuestionBankDto.ReviewRequest body` | `QuestionBankDto.BankSummary` | — | Check
`PATCH /api/admin/question-banks/{id}/reject` | `AdminQuestionBankController.reject` | `ADMIN` | `Long id, QuestionBankDto.ReviewRequest body` | `QuestionBankDto.BankSummary` | — | Check
`PATCH /api/admin/question-banks/{id}/request-changes` | `AdminQuestionBankController.requestChanges` | `ADMIN` | `Long id, QuestionBankDto.ReviewRequest body` | `QuestionBankDto.BankSummary` | — | Check
`PATCH /api/admin/registrations/{id}/check-in` | `AdminRegistrationController.markCheckIn` | `ADMIN` | `Long id, WorkflowDto.CheckInRequest req` | `RegistrationDto.RegistrationView` | AdminParticipantsPage.jsx | Check
`PATCH /api/admin/registrations/{id}/override` | `AdminRegistrationController.overrideStatus` | `ADMIN` | `Long id, WorkflowDto.AdminOverrideRequest req` | `Map<String, Object>` | AdminParticipantsPage.jsx | Check
`PATCH /api/admin/registrations/{id}/qualify` | `AdminRegistrationController.qualifyFinalist` | `ADMIN` | `Long id, WorkflowDto.QualifyRequest req` | `RegistrationDto.RegistrationView` | AdminParticipantsPage.jsx | Check
`PATCH /api/admin/tests/{id}/schedule` | `AdminTestController.schedule` | `ADMIN` | `Long id, ExamDto.ScheduleTestRequest req` | `ExamDto.TestSummary` | — | Check
`PATCH /api/admin/tests/{id}/toggle-active` | `AdminTestController.toggleActive` | `ADMIN` | `Long id` | `ExamDto.TestSummary` | — | Check
`PATCH /api/admin/users/{id}/toggle-active` | `AdminUserController.toggleActive` | `ADMIN` | `Long id` | `UserManagementDto.UserView` | AdminUsersPage.jsx | Check
`PATCH /api/event-lead/registrations/{id}/cancel` | `EventLeadController.cancelRegistration` | `EVENT_HEAD` | `Long id, WorkflowDto.CancelRequest body` | `RegistrationDto.RegistrationView` | EventLeadRegistrationsPage.jsx | Check
`PATCH /api/event-lead/registrations/{id}/check-in` | `EventLeadController.markCheckIn` | `EVENT_HEAD` | `Long id, WorkflowDto.CheckInRequest body` | `RegistrationDto.RegistrationView` | EventLeadRegistrationsPage.jsx | Check
`PATCH /api/event-lead/registrations/{id}/qualify` | `EventLeadController.qualifyFinalist` | `EVENT_HEAD` | `Long id, WorkflowDto.QualifyRequest body` | `RegistrationDto.RegistrationView` | EventLeadRegistrationsPage.jsx | Check
`POST /api/admin/auth/login` | `AdminAuthController.login` | `Public` | `LoginRequest request` | `LoginResponse` | AdminLoginPage.jsx | Check
`POST /api/admin/conflicts/{id}/resolve` | `AdminRegistrationController.resolveConflict` | `ADMIN` | `Long id, WorkflowDto.ResolveConflictRequest req` | `Map<String, Object>` | ConflictsListView.jsx | Check
`POST /api/admin/email/broadcast` | `AdminRegistrationController.broadcastEmail` | `ADMIN` | `BroadcastEmailRequest body` | `Map<String, Object>` | AdminDashboardPage.jsx | Check
`POST /api/admin/events` | `AdminEventController.createEvent` | `ADMIN` | `EventDto.SaveEventRequest req` | `EventDto.EventSaveResult` | AdminEventsPage.jsx, AdminParticipantsPage.jsx, AdminTestsPage.jsx, AdminUsersPage.jsx | Check
`POST /api/admin/import/csv` | `AdminRegistrationController.importCsv` | `ADMIN` | `boolean dryRun, MultipartFile file` | `Map<String, Object>` | AdminParticipantsPage.jsx | Direct
`POST /api/admin/import/google-sheet` | `AdminRegistrationController.syncGoogleSheet` | `ADMIN` | boolean dryRun | `Map<String, Object>` | AdminParticipantsPage.jsx | Direct
`POST /api/admin/question-banks/{id}/import` | `AdminQuestionBankController.importFile` | `ADMIN` | `Long id, MultipartFile file, boolean dryRun` | `QuestionBankDto.ImportResult` | AdminTestsPage.jsx | Check
`POST /api/admin/question-banks/{id}/questions` | `AdminQuestionBankController.addQuestion` | `ADMIN` | `Long id, QuestionBankDto.QuestionRequest req` | `QuestionBankDto.QuestionItem` | AdminTestsPage.jsx | Check
`POST /api/admin/question-banks` | `AdminQuestionBankController.create` | `ADMIN` | `QuestionBankDto.CreateBankRequest req` | `QuestionBankDto.BankSummary` | AdminTestsPage.jsx | Direct
`POST /api/admin/registrations` | `AdminRegistrationController.adminCreateRegistration` | `ADMIN` | `RegistrationDto.RegisterRequest req` | `RegistrationDto.RegisterBatchResponse` | AdminParticipantsPage.jsx | Check
`POST /api/admin/tests/{id}/cancel` | `AdminTestController.cancel` | `ADMIN` | `Long id` | `ExamDto.TestSummary` | — | Check
`POST /api/admin/tests/{id}/end` | `AdminTestController.end` | `ADMIN` | `Long id` | `ExamDto.TestSummary` | — | Check
`POST /api/admin/tests/{id}/pause` | `AdminTestController.pause` | `ADMIN` | `Long id` | `ExamDto.TestSummary` | — | Check
`POST /api/admin/tests/{id}/publish-results` | `AdminTestController.publishResults` | `ADMIN` | `Long id` | `ExamDto.TestSummary` | — | Check
`POST /api/admin/tests/{id}/resume` | `AdminTestController.resume` | `ADMIN` | `Long id` | `ExamDto.TestSummary` | — | Check
`POST /api/admin/tests/{id}/start` | `AdminTestController.start` | `ADMIN` | `Long id` | `ExamDto.TestSummary` | — | Check
`POST /api/admin/tests` | `AdminTestController.create` | `ADMIN` | `ExamDto.CreateTestRequest req` | `ExamDto.TestSummary` | AdminTestsPage.jsx | Direct
`POST /api/admin/users` | `AdminUserController.createUser` | `ADMIN` | `UserManagementDto.CreateUserRequest req` | `Map<String, Object>` | AdminEventsPage.jsx, AdminUsersPage.jsx | Direct
`POST /api/admin/venues` | `AdminEventController.createVenue` | `ADMIN` | `VenueDto.VenueRequest req` | `VenueDto.VenueResponse` | AdminEventsPage.jsx | Check
`POST /api/auth/otp` | `AuthController.send` | Public | OtpRequest | Generic response | LoginPage.jsx | Direct
`POST /api/auth/login` | `AuthController.login` | `Public` | `LoginRequest request` | `LoginResponse` | LoginPage.jsx | Direct
`POST /api/auth/logout` | `AuthController.logout` | `JWT` | — | `Map<String, Object>` | PortalShell.jsx | Check
`POST /api/event-lead/question-banks/{id}/import` | `EventLeadQuestionController.importFile` | `EVENT_HEAD` | `Long id, MultipartFile file, boolean dryRun` | `QuestionBankDto.ImportResult` | EventLeadQuestionsPage.jsx | Check
`POST /api/event-lead/question-banks/{id}/questions` | `EventLeadQuestionController.addQuestion` | `EVENT_HEAD` | `Long id, QuestionBankDto.QuestionRequest req` | `QuestionBankDto.QuestionItem` | EventLeadQuestionsPage.jsx | Check
`POST /api/event-lead/question-banks/{id}/submit` | `EventLeadQuestionController.submit` | `EVENT_HEAD` | `Long id` | `QuestionBankDto.BankSummary` | EventLeadQuestionsPage.jsx | Check
`POST /api/event-lead/question-banks` | `EventLeadQuestionController.create` | `EVENT_HEAD` | `QuestionBankDto.CreateBankRequest req` | `QuestionBankDto.BankSummary` | EventLeadQuestionsPage.jsx | Check
`POST /api/event-lead/registrations/manual` | `EventLeadController.addManualRegistration` | `EVENT_HEAD` | `RegistrationDto.RegisterRequest req` | `RegistrationDto.RegisterBatchResponse` | EventLeadRegistrationsPage.jsx | Direct
`POST /api/integrations/google-form` | `IntegrationController.handleGoogleForm` | `X-FORM-SECRET` | `GoogleFormRequest formReq` | `org.springframework.http.ResponseEntity<Map<String, Object>>` | — | Direct
`POST /api/messages` | `MessagingController.sendMessage` | `Admin or assigned staff` | `MessageDto.SendMessageRequest req` | `MessageDto.MessageView` | EventMessagesPanel.jsx, MessageThreadModal.jsx | Direct
`POST /api/public/registrations/history` | `PublicRegistrationController.lookupHistory` | `Public` | `LookupRequest request` | `List<RegistrationDto.PublicRegistration>` | StatusPage.jsx | Check
`POST /api/public/registrations` | `PublicRegistrationController.register` | `Public` | `RegistrationDto.RegisterRequest request` | `RegistrationDto.PublicBatchResponse` | RegisterPage.jsx | Direct
`POST /api/student/attempts/{attemptId}/submit` | `StudentExamController.submitAttempt` | `STUDENT` | `Long attemptId` | `ExamDto.ResultItem` | StudentExamPage.jsx | Check
`POST /api/student/attempts/{attemptId}/violations` | `StudentExamController.recordViolation` | `STUDENT` | `Long attemptId, ExamDto.ViolationRequest req` | `Map<String, Object>` | StudentExamPage.jsx | Check
`POST /api/student/tests/{testId}/start` | `StudentExamController.startTest` | `STUDENT` | `Long testId` | `ExamDto.AttemptSession` | StudentDashboardPage.jsx | Check
`PUT /api/admin/events/{id}` | `AdminEventController.updateEvent` | `ADMIN` | `Long id, EventDto.SaveEventRequest req` | `EventDto.EventSaveResult` | AdminEventsPage.jsx | Check
`PUT /api/admin/question-banks/{id}/questions/{questionId}` | `AdminQuestionBankController.updateQuestion` | `ADMIN` | `Long id, Long questionId, QuestionBankDto.QuestionRequest req` | `QuestionBankDto.QuestionItem` | — | Check
`PUT /api/admin/registrations/{id}` | `AdminRegistrationController.updateParticipant` | `ADMIN` | `Long id, ParticipantUpdateRequest req` | `RegistrationDto.RegistrationView` | — | Check
`PUT /api/admin/users/events/{eventId}/assign-roles` | `AdminUserController.assignEventRoles` | `ADMIN` | `Long eventId, UserManagementDto.AssignEventRolesRequest req` | `Map<String, String>` | AdminUsersPage.jsx | Check
`PUT /api/admin/users/{id}` | `AdminUserController.updateUser` | `ADMIN` | `Long id, UserManagementDto.UpdateUserRequest req` | `UserManagementDto.UserView` | AdminUsersPage.jsx | Check
`PUT /api/admin/venues/{id}` | `AdminEventController.updateVenue` | `ADMIN` | `Long id, VenueDto.VenueRequest req` | `VenueDto.VenueResponse` | — | Check
`PUT /api/student/attempts/{attemptId}/answer` | `StudentExamController.saveAnswer` | `STUDENT` | `Long attemptId, ExamDto.SaveAnswerRequest req` | `Map<String, Object>` | StudentExamPage.jsx | Check
`POST /api/admin/head-access/{id}` | `HeadAccessController.send` | ADMIN | Event ID | Delivery status | HeadAccess.jsx | Direct
`PUT /api/admin/tests/{id}/results/{resultId}/answers/{questionId}` | `AdminTestController.grade` | ADMIN | GradeRequest with boolean correct | ExamDto.ResultItem | AdminTestsPage.jsx | Direct

## Event Head workflow additions

The protected `/api/event-lead` prefix remains stable. The role is EVENT_HEAD. See [the API guide](API_DOCUMENTATION.md) for request bodies and permissions.

| Method | Relative route | Purpose |
| --- | --- | --- |
| PATCH | `/registrations/{id}/approve` or `/registrations/{id}/reject` | Decide an entry |
| POST | `/registrations/bulk-confirm` | Approve a batch atomically |
| GET | `/registrations/export` | Export assigned event |
| GET | `/tests` and `/tests/{id}/results` | Inspect tests and results |
| GET | `/retests` | Review disqualifications |
| POST | `/retests/{id}` | Request an admin decision |
