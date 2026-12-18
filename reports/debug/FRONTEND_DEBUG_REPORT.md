# React frontend

VS Code reported “No problems have been detected in the workspace.” The integrated terminal instead showed npm ENOENT at the repository root. Run `npm ci --prefix frontend` for a fresh installation, then `npm run dev` from the root with Spring running on 8080. The existing local .env uses an absolute API base, bypassing Vite's proxy. The Docker site is independently accessible at http://127.0.0.1:18081.

The root launcher reached Vite ready. An initial HTTP probe failed. A fresh root launch served the React entry HTML over HTTP. Follow-up verified Vite HTTP 200 on 5173 and Spring login and CORS for that origin on 8080. Full browser checks used the Docker gateway. The production bundle compiled. The local Docker browser suite exercised public and admin routes listed in TESTING_REPORT.md. It checks page exceptions, HTTP errors, body size and navigation. It does not establish full console, form, keyboard or screen-reader coverage.

The client removes one trailing /api from the configured base. JSX calls already include /api. Tests cover session rotation, protected versus public headers, redirects, structured validation errors and queued exam writes. See FIXES_CHANGELOG.md for locations.


