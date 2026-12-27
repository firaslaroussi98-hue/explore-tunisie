import tailwindcss from '@tailwindcss/vite';
import react from '@vitejs/plugin-react';
import { fileURLToPath, URL } from 'node:url';
import { defineConfig } from 'vitest/config';

// Served by the gateway at /backoffice/, so login and the API share one origin.
export default defineConfig({
  base: '/backoffice/',
  plugins: [react(), tailwindcss()],
  resolve: {
    alias: {
      '@shared': fileURLToPath(new URL('../shared', import.meta.url)),
      '@': fileURLToPath(new URL('./src', import.meta.url)),
    },
  },
  // The gateway connects over IPv4; plain `localhost` may listen on IPv6 only.
  server: {
    host: '127.0.0.1', port: 3001, strictPort: true,
    // Live reloading adds inline code. The built files get the strict policy of the gateway instead.
    headers: { 'Content-Security-Policy': "default-src 'self' 'unsafe-inline' 'unsafe-eval' data: ws: http://localhost:8333; frame-ancestors 'none'" },
  },
  preview: { host: '127.0.0.1', port: 3001, strictPort: true, headers: {} },
  // The first test also starts everything, which takes long on a busy computer.
  test: { environment: 'jsdom', testTimeout: 20_000, setupFiles: ['./src/test/setup.ts'] },
});
