import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: {
      '/api': {
        target: 'http://localhost:8080',
        // Preserve the browser host for same-origin registration and sign-in requests.
        changeOrigin: false,
      },
    },
  },
});
