import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    // Em desenvolvimento (npm run dev), repassa /api para o API Gateway local.
    // Em produção quem faz esse papel é o nginx (ver nginx.conf).
    proxy: {
      // ws: true repassa também o WebSocket das notificações e mensagens.
      '/api': { target: 'http://localhost:8080', ws: true },
    },
  },
});
