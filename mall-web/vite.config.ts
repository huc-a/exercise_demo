import { fileURLToPath, URL } from 'node:url'
import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

// 本地开发时把 /api 代理到本机网关 8090；
// 线上由 nginx 做同样的代理（见 nginx.conf），前端代码只写相对路径。
export default defineConfig({
  plugins: [vue()],
  resolve: {
    alias: { '@': fileURLToPath(new URL('./src', import.meta.url)) }
  },
  server: {
    port: 5173,
    proxy: {
      '/api': { target: 'http://127.0.0.1:8090', changeOrigin: true }
    }
  },
  build: {
    outDir: 'dist',
    // 生产构建不输出 sourcemap，避免源码随产物暴露
    sourcemap: false
  }
})
