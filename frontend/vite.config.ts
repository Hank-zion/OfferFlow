import vue from '@vitejs/plugin-vue'
import { defineConfig } from 'vite'

// The frontend talks to same-origin /api in production. During `vite` and `vite preview`
// this proxy forwards those requests to the Spring Boot backend.
const apiTarget = process.env.VITE_API_PROXY ?? 'http://127.0.0.1:8080'

export default defineConfig({
  plugins: [vue()],
  server: {
    proxy: {
      '/api': { target: apiTarget, changeOrigin: true },
    },
  },
  preview: {
    proxy: {
      '/api': { target: apiTarget, changeOrigin: true },
    },
  },
})
