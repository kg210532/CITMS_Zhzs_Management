import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import { fileURLToPath, URL } from 'node:url'

// 开发服务器（npm run dev，默认 http://localhost:5173）
// 端口绑定 / 主机 / 代理三要素说明：
//   1) port: 5173          —— 本地开发固定端口
//   2) host: '0.0.0.0'     —— 监听所有网卡，既可用 localhost:5173 也可局域网访问
//   3) strictPort: true    —— 端口被占用时直接报错退出，避免静默改用 5174 导致地址漂移
//   4) proxy /dev-api      —— 浏览器与 Vite 同源(:5173)，由代理转发到后端 RuoYi(:8081)。
//      这是“跨域”的解决方案：浏览器视角下 API 仍是同域 /dev-api，无需后端开启 CORS、无需 JWT。
//      Shiro 的 JSESSIONID 会话 Cookie 随代理透传，登录态正常。
//   注：按迁移要求后端改用 8081（原 8080 不让占用），故 target 指向 8081；
//       用 127.0.0.1 而非 localhost，规避 macOS 上 localhost 偶发解析到 IPv6(::1) 的问题。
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
    strictPort: true,
    proxy: {
      '/dev-api': {
        target: 'http://127.0.0.1:8081',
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
