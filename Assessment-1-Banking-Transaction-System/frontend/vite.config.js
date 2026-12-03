import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

export default defineConfig({
  plugins: [react()],
  server: {
    port: 3000,
    strictPort: true,
    proxy: {
      '/auth': {
        target: 'http://localhost:8082',
        changeOrigin: true,
      },
      '/admin': {
        target: 'http://localhost:8082',
        changeOrigin: true,
      },
      '/customer': {
        target: 'http://localhost:8082',
        changeOrigin: true,
      },
      '/process': {
        target: 'http://localhost:8082',
        changeOrigin: true,
      },
      '/transaction': {
        target: 'http://localhost:8081',
        changeOrigin: true,
      },
    },
  },
});
