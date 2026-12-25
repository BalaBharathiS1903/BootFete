import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: {
      '/api': {
        target: 'http://127.0.0.1:' + (process.env.BOOTFETE_DEV_PORT || '8080'),
        // Preserve the browser host for same-origin registration and sign-in requests.
        changeOrigin: false,
      },
    },
  },
});
