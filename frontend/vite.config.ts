import react from '@vitejs/plugin-react';
import { defineConfig } from 'vite';

declare const process: { env: Record<string, string | undefined> };

// Backend for local development. When the dev server runs inside Docker, BACKEND_URL points at the host.
const inDocker = !!process.env.BACKEND_URL;
const backend = process.env.BACKEND_URL ?? 'http://localhost:8089';

export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    host: inDocker ? '0.0.0.0' : undefined,
    watch: inDocker ? { usePolling: true } : undefined,
    proxy: {
      '/api': backend,
      '/swagger-ui': backend,
      '/v3/api-docs': backend,
    },
  },
});
