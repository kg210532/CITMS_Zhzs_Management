import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import { fileURLToPath, URL } from 'node:url'

// 开发代理：浏览器只与 Vite(:5173) 同源通信，由代理转发到后端 RuoYi(:8080)。
// 这样 Shiro 的 JSESSIONID 会话 Cookie 可随代理透传，无需后端任何改造（无 CORS、无 JWT）。
export default defineConfig({
  plugins: [vue()],
  resolve: {
    alias: {
      '@': fileURLToPath(new URL('./src', import.meta.url))
    }
  },
  server: {
    host: '0.0.0.0',
    port: 5173,
    proxy: {
      '/dev-api': {
        target: 'http://localhost:8080',
        changeOrigin: true,
        // 去掉 /dev-api 前缀，后端实际路径为 /login、/captcha/captchaImage 等
        rewrite: (path) => path.replace(/^\/dev-api/, '')
      }
    }
  },
  build: {
    outDir: 'dist',
    chunkSizeWarningLimit: 1500
  }
})
