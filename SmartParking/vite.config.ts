import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

// https://vite.dev/config/
export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: {
      // Forward all /api/* and /Parking_Slot/* requests to the Java Tomcat backend
      '/api': {
        target: 'http://127.0.0.1:8080/Parking_Slot',
        changeOrigin: true,
        secure: false,
      },
      '/uploads': {
        target: 'http://127.0.0.1:8080/Parking_Slot',
        changeOrigin: true,
        secure: false,
      },
      '/Parking_Slot': {
        target: 'http://127.0.0.1:8080',
        changeOrigin: true,
        secure: false,
      },
    },
  },
})
