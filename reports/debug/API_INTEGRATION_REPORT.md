# API integration map

103 Spring mappings and 88 distinct JSX method/path combinations. All 88 matched after resolving action names, variable IDs, composed paths and shared components. The other 15 have no identified direct JSX caller. Google Forms is external. Source match means routing only. Payload and authorization coverage is limited to executed scenarios.

The current source passes reportedRoutesRequireTheCorrectRole. Admin reads of users, conflicts and all messages returned JSON arrays. Anonymous calls returned 401 and lead calls 403. Sheets POST returned 403 for a lead and 400 for an admin without GOOGLE_SHEET_ID, confirming handler selection. No live import was attempted. AdminParticipantsPage.jsx:135–136 sends dryRun for previews.

HEAD 7f2199c lacks these four mappings. The working tree adds two untracked controllers and changes AdminRegistrationController. This explains how mixing builds can reproduce the symptoms. There is no trace identifying the original server. Spring logs showed root context, Nginx preserves /api, and the client removes the redundant base suffix. No fallback was added.

JSX names reference frontend/src pages or components. Java names reference backend/src/main/java/com/bhc/bootfeet/controller. Numbers indicate source lines. Dependencies include directly referenced repositories and helpers.

| Frontend functionality | API endpoint | Backend controller | Service or dependency | Status |
|---|---|---|---|---|
| AdminEventsPage:175 | DELETE /api/admin/events/{id} | AdminEventController:51 | EventScheduleService | Source match |
| No JSX caller | DELETE /api/admin/question-banks/{id}/questions/{questionId} | AdminQuestionBankController:75 | QuestionBankService | Backend only |
| No JSX caller | DELETE /api/admin/registrations/{id} | AdminRegistrationController:200 | RegistrationRepository, AuditService | Backend only |
| No JSX caller | DELETE /api/admin/venues/{id} | AdminEventController:80 | EventScheduleService | Backend only |
| EventLeadQuestionsPage:136 | DELETE /api/event-lead/question-banks/{id}/questions/{questionId} | EventLeadQuestionController:55 | QuestionBankService | Source match |
| No JSX caller | GET /api/admin/analytics | AdminRegistrationController:120 | RegistrationRepository, RegistrationConflictRepository, QuestionBankRepository, ExamTestRepository, ResultRepository | Backend only |
| AdminAuditLogsPage:31 | GET /api/admin/audit-logs | AdminRegistrationController:274 | AuditService | Source match |
| AdminAuditLogsPage:30 | GET /api/admin/audit-logs/overrides | AdminRegistrationController:279 | AuditService | Source match |
| AdminConflictsPage:8 | GET /api/admin/conflicts | AdminRegistrationController:213 | RegistrationService | Source match |
| AdminDashboardPage:35 | GET /api/admin/dashboard | AdminRegistrationController:90 | RegistrationRepository, StudentEventRepository, EventRepository, RegistrationConflictRepository, EventScheduleService | Source match |
| AdminDashboardPage:36 | GET /api/admin/email/status | AdminRegistrationController:249 | EmailService | Source match |
| AdminAuditLogsPage:33, AdminEventsPage:60, AdminParticipantsPage:70, AdminTestsPage:82, AdminUsersPage:72 | GET /api/admin/events | AdminEventController:25 | EventScheduleService | Source match |
| AdminEventsPage:62 | GET /api/admin/events/venue-warnings | AdminEventController:59 | EventScheduleService | Source match |
| AdminTestsPage:81 | GET /api/admin/question-banks | AdminQuestionBankController:26 | QuestionBankService | Source match |
| AdminTestsPage:200 | GET /api/admin/question-banks/{id} | AdminQuestionBankController:41 | QuestionBankService | Source match |
| AdminParticipantsPage:69 | GET /api/admin/registrations | AdminRegistrationController:134 | RegistrationService | Source match |
| AdminParticipantsPage:152 | GET /api/admin/registrations/export | AdminRegistrationController:259 | RegistrationService, ExcelExportService | Source match |
| AdminTestsPage:80 | GET /api/admin/tests | AdminTestController:24 | ExamService | Source match |
| AdminTestsPage:151 | GET /api/admin/tests/{id}/live-monitor | AdminTestController:94 | ExamService | Source match |
| AdminTestsPage:187 | GET /api/admin/tests/{id}/results | AdminTestController:106 | ExamService | Source match |
| AdminEventsPage:63, AdminUsersPage:71 | GET /api/admin/users | AdminUserController:27 | UserManagementService | Source match |
| AdminEventsPage:61 | GET /api/admin/venues | AdminEventController:64 | EventScheduleService | Source match |
| No JSX caller | GET /api/auth/me | AuthController:41 | AuthService | Backend only |
| CoordinatorConflictsPage:8 | GET /api/coordinator/conflicts | CoordinatorController:100 | RegistrationService | Source match |
| CoordinatorApprovalsPage:41, CoordinatorDashboardPage:25, CoordinatorMessagesPage:11 | GET /api/coordinator/dashboard | CoordinatorController:51 | EventAccessGuard, EventScheduleService, RegistrationService, RegistrationConflictRepository | Source match |
| CoordinatorApprovalsPage:42 | GET /api/coordinator/registrations | CoordinatorController:76 | RegistrationService | Source match |
| CoordinatorApprovalsPage:103 | GET /api/coordinator/registrations/export | CoordinatorController:105 | EventAccessGuard, RegistrationService, ExcelExportService | Source match |
| EventLeadConflictsPage:8 | GET /api/event-lead/conflicts | EventLeadController:118 | RegistrationService | Source match |
| EventLeadDashboardPage:25, EventLeadMessagesPage:11, EventLeadQuestionsPage:58, EventLeadRegistrationsPage:67 | GET /api/event-lead/dashboard | EventLeadController:44 | EventAccessGuard, EventScheduleService, RegistrationService, RegistrationConflictRepository | Source match |
| EventLeadQuestionsPage:59 | GET /api/event-lead/question-banks | EventLeadQuestionController:26 | QuestionBankService | Source match |
| EventLeadQuestionsPage:48 | GET /api/event-lead/question-banks/{id} | EventLeadQuestionController:39 | QuestionBankService | Source match |
| EventLeadRegistrationsPage:68 | GET /api/event-lead/registrations | EventLeadController:71 | RegistrationService | Source match |
| AdminAuditLogsPage:32 | GET /api/messages/admin/all | MessagingController:46 | MessagingService | Source match |
| EventMessagesPanel:55, MessageThreadModal:81 | GET /api/messages/event/{eventId} | MessagingController:39 | MessagingService | Source match |
| MessageThreadModal:80 | GET /api/messages/registration/{registrationId} | MessagingController:32 | MessagingService | Source match |
| EventsSection:14, EventsPage:21, RegisterPage:67 | GET /api/public/events | PublicEventController:30 | EventScheduleService | Source match |
| EventDetailPage:20 | GET /api/public/events/{id} | PublicEventController:35 | EventScheduleService | Source match |
| No JSX caller | GET /api/public/health | PublicHealthController:35 | JdbcTemplate, ApplicationAvailability | Backend only |
| ScheduleSection:18, SchedulePage:16 | GET /api/public/schedule | PublicEventController:40 | EventScheduleService | Source match |
| TeamLeadPage:29 | GET /api/public/teams/{accessToken} | PublicRegistrationController:44 | RegistrationService | Source match |
| StudentExamPage:74 | GET /api/student/attempts/{attemptId}/status | StudentExamController:35 | ExamService | Source match |
| StudentDashboardPage:29 | GET /api/student/dashboard | StudentExamController:23 | ExamService | Source match |
| No JSX caller | GET /api/student/results | StudentExamController:65 | ExamService | Backend only |
| AdminEventsPage:165 | PATCH /api/admin/events/{id}/toggle | AdminEventController:46 | EventScheduleService | Source match |
| AdminTestsPage:269 | PATCH /api/admin/question-banks/{id}/approve | AdminQuestionBankController:84 | QuestionBankService | Source match |
| No JSX caller | PATCH /api/admin/question-banks/{id}/reject | AdminQuestionBankController:92 | QuestionBankService | Backend only |
| AdminTestsPage:269 | PATCH /api/admin/question-banks/{id}/request-changes | AdminQuestionBankController:100 | QuestionBankService | Source match |
| AdminParticipantsPage:120 | PATCH /api/admin/registrations/{id}/check-in | AdminRegistrationController:192 | ApprovalService | Source match |
| AdminParticipantsPage:96 | PATCH /api/admin/registrations/{id}/override | AdminRegistrationController:176 | ApprovalService | Source match |
| AdminParticipantsPage:111 | PATCH /api/admin/registrations/{id}/qualify | AdminRegistrationController:184 | ApprovalService | Source match |
| No JSX caller | PATCH /api/admin/tests/{id}/schedule | AdminTestController:37 | ExamService | Backend only |
| No JSX caller | PATCH /api/admin/tests/{id}/toggle-active | AdminTestController:87 | ExamService | Backend only |
| AdminUsersPage:144 | PATCH /api/admin/users/{id}/toggle-active | AdminUserController:59 | UserManagementService | Source match |
| CoordinatorApprovalsPage:66 | PATCH /api/coordinator/registrations/{id}/approve | CoordinatorController:83 | ApprovalService | Source match |
| CoordinatorApprovalsPage:88 | PATCH /api/coordinator/registrations/{id}/reject | CoordinatorController:91 | ApprovalService | Source match |
| EventLeadRegistrationsPage:106 | PATCH /api/event-lead/registrations/{id}/cancel | EventLeadController:94 | ApprovalService | Source match |
| EventLeadRegistrationsPage:132 | PATCH /api/event-lead/registrations/{id}/check-in | EventLeadController:110 | ApprovalService | Source match |
| EventLeadRegistrationsPage:120 | PATCH /api/event-lead/registrations/{id}/qualify | EventLeadController:102 | ApprovalService | Source match |
| EventLeadRegistrationsPage:91 | PATCH /api/event-lead/registrations/{id}/send-to-coordinator | EventLeadController:86 | ApprovalService | Source match |
| AdminLoginPage:21 | POST /api/admin/auth/login | AdminAuthController:20 | AuthService | Source match |
| ConflictsListView:55 | POST /api/admin/conflicts/{id}/resolve | AdminRegistrationController:220 | ImportService | Source match |
| AdminDashboardPage:56 | POST /api/admin/email/broadcast | AdminRegistrationController:254 | EmailService | Source match |
| AdminEventsPage:150 | POST /api/admin/events | AdminEventController:30 | EventScheduleService | Source match |
| AdminParticipantsPage:135 | POST /api/admin/import/csv | AdminRegistrationController:228 | ImportService | Source match |
| AdminParticipantsPage:135 | POST /api/admin/import/google-sheet | AdminRegistrationController:235 | ImportService, AuditService | Source match |
| AdminTestsPage:210 | POST /api/admin/question-banks | AdminQuestionBankController:33 | QuestionBankService | Source match |
| AdminTestsPage:256 | POST /api/admin/question-banks/{id}/import | AdminQuestionBankController:57 | QuestionBankService | Source match |
| AdminTestsPage:228 | POST /api/admin/question-banks/{id}/questions | AdminQuestionBankController:48 | QuestionBankService | Source match |
| AdminParticipantsPage:168 | POST /api/admin/registrations | AdminRegistrationController:143 | RegistrationService | Source match |
| AdminTestsPage:111 | POST /api/admin/tests | AdminTestController:29 | ExamService | Source match |
| AdminTestsPage:136 | POST /api/admin/tests/{id}/cancel | AdminTestController:73 | ExamService | Source match |
| AdminTestsPage:136 | POST /api/admin/tests/{id}/end | AdminTestController:66 | ExamService | Source match |
| AdminTestsPage:136 | POST /api/admin/tests/{id}/pause | AdminTestController:52 | ExamService | Source match |
| AdminTestsPage:136 | POST /api/admin/tests/{id}/publish-results | AdminTestController:80 | ExamService | Source match |
| AdminTestsPage:136 | POST /api/admin/tests/{id}/resume | AdminTestController:59 | ExamService | Source match |
| AdminTestsPage:136 | POST /api/admin/tests/{id}/start | AdminTestController:45 | ExamService | Source match |
| AdminUsersPage:97 | POST /api/admin/users | AdminUserController:32 | UserManagementService | Source match |
| AdminUsersPage:132 | POST /api/admin/users/import-csv | AdminUserController:75 | UserManagementService | Source match |
| AdminUsersPage:39 | POST /api/admin/users/{id}/temporary-password | AdminUserController:44 | UserManagementService | Source match |
| AdminEventsPage:186 | POST /api/admin/venues | AdminEventController:69 | EventScheduleService | Source match |
| ChangePasswordPage:30 | POST /api/auth/change-password | AuthController:34 | AuthService | Source match |
| LoginPage:21 | POST /api/auth/login | AuthController:24 | AuthService | Source match |
| PortalShell:31 | POST /api/auth/logout | AuthController:29 | AuthService | Source match |
| EventLeadQuestionsPage:92 | POST /api/event-lead/question-banks | EventLeadQuestionController:31 | QuestionBankService | Source match |
| EventLeadQuestionsPage:149 | POST /api/event-lead/question-banks/{id}/import | EventLeadQuestionController:64 | QuestionBankService | Source match |
| EventLeadQuestionsPage:111 | POST /api/event-lead/question-banks/{id}/questions | EventLeadQuestionController:46 | QuestionBankService | Source match |
| EventLeadQuestionsPage:160 | POST /api/event-lead/question-banks/{id}/submit | EventLeadQuestionController:73 | QuestionBankService | Source match |
| EventLeadRegistrationsPage:148 | POST /api/event-lead/registrations/manual | EventLeadController:78 | RegistrationService | Source match |
| No JSX caller | POST /api/integrations/google-form | IntegrationController:21 | ImportService | Backend only |
| EventMessagesPanel:75, MessageThreadModal:107 | POST /api/messages | MessagingController:24 | MessagingService | Source match |
| RegisterPage:154 | POST /api/public/registrations | PublicRegistrationController:29 | RegistrationService | Source match |
| StatusPage:33 | POST /api/public/registrations/history | PublicRegistrationController:38 | RegistrationService | Source match |
| StudentExamPage:47 | POST /api/student/attempts/{attemptId}/submit | StudentExamController:50 | ExamService | Source match |
| StudentExamPage:98 | POST /api/student/attempts/{attemptId}/violations | StudentExamController:57 | ExamService | Source match |
| StudentDashboardPage:46 | POST /api/student/tests/{testId}/start | StudentExamController:28 | ExamService | Source match |
| AdminEventsPage:151 | PUT /api/admin/events/{id} | AdminEventController:38 | EventScheduleService | Source match |
| No JSX caller | PUT /api/admin/question-banks/{id}/questions/{questionId} | AdminQuestionBankController:66 | QuestionBankService | Backend only |
| No JSX caller | PUT /api/admin/registrations/{id} | AdminRegistrationController:151 | RegistrationRepository, StudentRepository, RegistrationViewMapper, AuditService | Backend only |
| AdminTestsPage:176 | PUT /api/admin/tests/{id}/results/{resultId}/answers/{questionId} | AdminTestController:99 | ExamService | Source match |
| AdminUsersPage:155 | PUT /api/admin/users/events/{eventId}/assign-roles | AdminUserController:66 | UserManagementService | Source match |
| No JSX caller | PUT /api/admin/users/{id} | AdminUserController:51 | UserManagementService | Backend only |
| No JSX caller | PUT /api/admin/venues/{id} | AdminEventController:75 | EventScheduleService | Backend only |
| StudentExamPage:36 | PUT /api/student/attempts/{attemptId}/answer | StudentExamController:42 | ExamService | Source match |
