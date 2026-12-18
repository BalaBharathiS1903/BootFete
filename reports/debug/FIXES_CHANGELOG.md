# BOOTFETE 2027 · Issue inventory and changes

17 December 2026 · Working tree based on 7f2199c. Line references use the original file for removals and the new file for additions. Java controllers are under backend/src/main/java/com/bhc/bootfeet/controller/.

| Severity | File and line | Error or observation | Root cause | Change | Verification | Status |
|---|---|---|---|---|---|---|
| High | package.json:5 (previously absent) | ENOENT, Could not read package.json | VS Code terminal invoked npm run dev at root twice | Forward dev/build/test to frontend | Root Vite ready on 5173, build and tests passed | Fixed |
| Medium | frontend/package.json:8 | No test script | Node tests only available by direct invocation | Added node --test | 6 passed | Fixed |
| Low | frontend/package.json:25, frontend/package-lock.json:23 | Vite supplied only through plugin peer | Build and tests depend on Vite directly | Declared existing 7.3.8 and refreshed lock offline | npm ls and build | Fixed |
| Low | frontend/src/components/admin/ProtectedRoute.test.js:6,23 | useLayoutEffect does nothing on the server | MemoryRouter rendered to static markup | Use StaticRouter and explicit location | Node run clean | Fixed |
| Low | frontend/src/pages/eventlead/EventLeadDashboardPage.jsx:3 | CheckCircle2 unused | Unreferenced icon import | Removed specifier | Babel binding scan and build | Fixed |
| High | AdminUserController.java:18,27 | No static resource api/admin/users | Controller absent from HEAD | Retain working controller | Admin GET 200 in test | Pending release |
| High | AdminRegistrationController.java:235 | No static resource api/admin/import/google-sheet | HEAD line 241 has /sync-google-sheet | Retain working mapping | Admin POST reaches configuration check | Pending release |
| High | AdminRegistrationController.java:213 | No static resource api/admin/conflicts | Mapping absent from HEAD | Retain working mapping | Admin GET 200 in test | Pending release |
| High | MessagingController.java:46 | No static resource api/messages/admin/all | Controller absent from HEAD | Retain working controller | Admin GET 200 in test | Pending release |
| High | backend/src/main/resources/application.yml:68, backend/src/main/java/com/bhc/bootfeet/security/JwtUtil.java:23 | Could not resolve placeholder 'JWT_SECRET' | Maven launch did not load local credentials | backend/pom.xml:132 loads ignored backend/.env for local runs | Java 17 started on 8080, CORS and login 200 | Fixed |
| Medium | backend/src/main/resources/application.yml:83 | service-account-json-path unused | ImportService.java:151–165 selects token or public CSV | Documented supported paths, no authentication changes | Source search | Pending |

The four prior messages describe one release mismatch risk. The exact historical deployment is unavailable. No controller additions, migrations, credential edits, staging, commits or deployment were performed. Temporary development proxy settings were removed.
