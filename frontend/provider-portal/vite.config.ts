import tailwindcss from '@tailwindcss/vite';
import react from '@vitejs/plugin-react';
import { fileURLToPath, URL } from 'node:url';
import { defineConfig } from 'vitest/config';

// Served by the gateway at /provider/, so login and the API share one origin.
export default defineConfig({
  base: '/provider/',
  plugins: [react(), tailwindcss()],
  resolve: {
    alias: {
      '@shared': fileURLToPath(new URL('../shared', import.meta.url)),
      '@': fileURLToPath(new URL('./src', import.meta.url)),
    },
  },
  // The gateway connects over IPv4; plain `localhost` may listen on IPv6 only.
  server: { host: '127.0.0.1', port: 3003, strictPort: true },
  preview: { host: '127.0.0.1', port: 3003, strictPort: true },
  test: { environment: 'jsdom', globals: true, setupFiles: ['./src/test/setup.ts'] },
});
