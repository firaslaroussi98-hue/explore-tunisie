import { defineConfig, devices } from '@playwright/test';

/** Prepares the data of load/booking-race.js. See load/README.md. */
export default defineConfig({
  testDir: 'e2e',
  testMatch: 'load.prepare.ts',
  timeout: 300_000,
  reporter: 'list',
  use: { ...devices['Desktop Chrome'], baseURL: process.env.E2E_URL ?? 'http://localhost:8080' },
});
