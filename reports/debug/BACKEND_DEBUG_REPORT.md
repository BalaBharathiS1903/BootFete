# Spring Boot and persistence

## Follow-up on local startup

The supplied stack trace ended with an unresolved JWT_SECRET at application.yml:68. JwtUtil.java:23 could not initialize, preventing JwtAuthFilter, SecurityConfig and Tomcat from starting. The Java 25 native-access warnings were separate. Maven now reads backend/.env through the plugin at backend/pom.xml:132. The file is excluded from Git and the Docker build. The local process uses Java 17, the existing Docker MySQL application account on port 13316 and Redis on 16386.

Spring started on port 8080 in 19.181 seconds. Flyway found schema version 13 with no pending migration. The health endpoint returned UP for the application, database and Redis. Public events returned eight records. Vite served HTTP 200 on 5173. The login preflight allowed http://localhost:5173. Admin login and authenticated reads of users, conflicts and all messages returned 200. Anonymous access to admin users returned 401. Login creates an audit record. Registration counts were four before and after startup.

Java 17 compiled 116 main sources using Spring Boot 3.3.5. All three test classes ran. A fresh isolated Maven output directory avoided cleaning backend/target, which also contains the running stack's local support files and Newman installation. The first sandbox test stalled during startup and was stopped after the independent rerun succeeded.

Flyway applied 13 migrations to H2 in MySQL mode. JPA initialized and Spring discovered 24 repositories. LegacyMigrationGuardTest also migrated a separate H2 schema to V9 and checked that a populated legacy table prevents V10. V10__bootfete_v2_schema.sql:16 onward contains DROP TABLE statements. LegacyMigrationGuard.java:44–58 checks legacy data, roles and duplicates. Do not run that upgrade on populated production data without a reviewed conversion and recovery plan. The isolated MySQL guard case was skipped.

RegistrationValidationTest covers duplicate prevention, a two-event ceiling, simultaneous requests, overlapping rounds, boundary times, named team member clashes and slot release. RoleAccessAndWorkflowTest covers registration and staff isolation, overrides and audit, messaging access, email generation, exams, cache serialization, webhook validation and imports. This does not establish every possible role and transition combination on MySQL.
