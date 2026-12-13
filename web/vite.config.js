import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import path from 'path'
import { fileURLToPath } from 'url'

const __filename = fileURLToPath(import.meta.url)
const __dirname = path.dirname(__filename)

export default defineConfig({
  plugins: [vue()],
  // polyfill Node global for browser-only packages (sockjs-client, @stomp/stompjs)
  define: {
    global: 'globalThis',
  },
  // 配置 @ 路径别名，与管理端 cms-frontend 保持一致
  resolve: {
    alias: {
      '@': path.resolve(__dirname, './src'),
    },
  },
  // 开发服务器代理，/api 转发到后端 8081 端口
  // （后端端口从 8888 改到 8081，因为 8888 会被 Windows 动态保留段圈住绑不上）
  server: {
    port: 5174,
    proxy: {
      '/api': {
        target: 'http://localhost:8080',
        changeOrigin: true,
        rewrite: (path) => path.replace(/^\/api/, ''),
      },
      '/sitemap.xml': {
        target: 'http://localhost:8080',
        changeOrigin: true,
      },
      '/robots.txt': {
        target: 'http://localhost:8080',
        changeOrigin: true,
      },      // 阶段 3.3：WebSocket（SockJS/STOMP）也要走网关，否则 5174 收到 /ws 会 404
      '/ws': {
        target: 'http://localhost:8080',
        changeOrigin: true,
        ws: true,
      },
    },
  },
})