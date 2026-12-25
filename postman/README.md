# Local Postman verification

Run the BOOTFETE collection only against a disposable loopback stack. It creates a synthetic Debugging - BUGQUEST registration and replays its delivery. Each Newman run supplies a different run ID. Leave Google Sheets unconfigured to test its expected configuration error. Use mock or disabled mail.

Install the runner from the repository root with `npm install --prefix backend/target/postman-runner --no-save --ignore-scripts --no-audit --no-fund newman@6`. A Maven clean removes this local installation.

For Spring integration tests set RUN_POSTMAN=true and execute Maven test in backend. The workflow suite passes its ephemeral server URL and test credentials to Newman.

Request an OTP for admin on the test login screen. Supply BASE_URL (http://127.0.0.1 plus the published port), ADMIN_OTP (a fresh single-use code) and FORM_SECRET through the process environment. Run `node postman/run.cjs` in the repository root. The expected result is 15 requests and 37 assertions with zero failures. No request bodies or credential values should be logged.

The collection can also be imported directly. Set baseUrl, adminOtp and formSecret in a private local environment. Run all requests in order so login and delivery replay use the same session. Avoid syncing local credentials or authorization tokens to shared workspaces.
