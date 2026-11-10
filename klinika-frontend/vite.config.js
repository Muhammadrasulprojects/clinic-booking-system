import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

// /api bilan boshlanadigan so'rovlar Spring Boot backendga (8080) yo'naltiriladi.
// Shuning uchun frontend kodida to'liq manzil yozish shart emas va CORS muammosi bo'lmaydi.
export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: {
      '/api': 'http://localhost:8080',
    },
  },
})
