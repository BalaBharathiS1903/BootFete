import { defineConfig } from '@playwright/test';
export default defineConfig({
  testDir: 'qa',
  timeout: 90000,
  expect: { timeout: 15000 },
  outputDir: '../backend/target/playwright-results',
  use: {
    actionTimeout: 18000,
    baseURL: 'http://127.0.0.1:5187',
    launchOptions: { executablePath: process.env.CHROMIUM_PATH || undefined },
  },
  webServer: {
    command: 'node node_modules/vite/bin/vite.js --port 5187 --host 127.0.0.1 --strictPort',
    url: 'http://127.0.0.1:5187',
    env: { VITE_API_BASE_URL: 'http://127.0.0.1:18027' },
    reuseExistingServer: false,
  },
});
