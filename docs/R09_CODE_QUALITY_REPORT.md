# R09 · Compatibility and code quality

The root npm package delegates development and tests. Its separate ESLint 10 installation does not drive the app. The frontend uses ESLint 9, React and hooks rules plus globals for the browser and service worker. The check for trailing whitespace and final newlines is available as `npm --prefix frontend run format:check`. It introduces no formatter dependency and does not rewrite existing files.

- React 18.3.1, HeroUI 2 and Tailwind 3 own the portal. The OTP entry uses a separately bundled React 19, HeroUI 3 and Tailwind 4. Preserve both lockfiles. The old password module re-exports LoginPage and does not call a retired password API.
- Keep email and username OTP flows, /auth aliases, existing admin login compatibility and the bootfeet and bootfete storage keys. No approved external traffic record establishes that aliases can be removed. Clear both key families on logout.
- Axios client centralizes base URL, JWT injection, protected-path handling and user errors. Busy interceptors and the auth exemption list refer to paths without being request consumers. Service-worker handling, imports and downloads need separate lifecycle checks.
- The shared record editor, event operations, reports and announcements are reused by multiple paths. No duplicate screen was removed by filename. Existing tests guard role navigation, login sessions and legacy key behavior.
- BOOTFETE_DEV_PORT controls only the local Vite proxy target. A configured VITE_API_BASE_URL still takes precedence for direct client requests. Keep port 8080 as the default.

The initial frontend run after the updates passed ESLint, formatting checks, tsc, 16 Node tests, 2 Jest tests and the production build. For reproducibility use the frontend package scripts and a supported Node 20 or 22+ installation satisfying Vite's engine range. Root and frontend CLI versions should not be interchanged.

## Reproduction result

**IN_PROGRESS.** An isolated npm ci with lifecycle scripts disabled installed 794 packages from the frontend lock. Jest's direct CLI coverage run passed both cases and measured 100% lines and 75% branches for examRequest.js alone. The original npm wrapper consumed the coverage flags, so use the direct CLI when collecting that report. The production-only audit returned zero again. npm reports ESLint 9.39.5 is out of support. Test plugin compatibility as part of a planned lint upgrade. External use of aliases and compatibility keys remains unverified.
