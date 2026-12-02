import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

// Dev: proxy API + OAuth endpoints to Spring Boot so the session cookie is same-origin.
const backend = 'http://localhost:8080'
const proxy = { target: backend, xfwd: true }

export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: {
      '/api': proxy,
      '/oauth2': proxy,
      '/login': proxy,
    },
  },
})
