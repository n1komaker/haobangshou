import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

// Vite配置：前端5173代理到后端8080；/api走后端接口，/uploads走后端静态资源
export default defineConfig({
  plugins: [vue()],
  server: {
    port: 5173,
    proxy: {
      '/api': 'http://localhost:8080',
      '/uploads': 'http://localhost:8080',
    },
  },
})
