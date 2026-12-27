import { defineConfig, devices } from '@playwright/test';

/** Prepares the data of load/booking-race.js. See load/README.md. */
export default defineConfig({
  testDir: 'e2e',
  testMatch: 'load.prepare.ts',
  timeout: 600_000,
  reporter: process.env.CI ? [['list'], ['github']] : 'list',
  use: { ...devices['Desktop Chrome'], baseURL: process.env.E2E_URL ?? 'http://localhost:8080', actionTimeout: 60_000 },
});
