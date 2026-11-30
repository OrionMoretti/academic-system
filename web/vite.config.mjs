import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import { fileURLToPath, URL } from 'node:url'

// 开发期把 /api 代理到本地 Spring Boot，避免浏览器跨域；生产由 Nginx 反代。
export default defineConfig({
  plugins: [vue()],
  resolve: {
    alias: {
      '@': fileURLToPath(new URL('./src', import.meta.url))
    }
  },
  server: {
    port: 5173,
    watch: {
      // 编辑器原子写入会在源码目录留下临时目录，Windows 下 Vite 监听它可能 EBUSY 崩溃。
      ignored: ['**/*.tmpdir/**', '**/.tmp/**', '**/dist/**']
    },
    proxy: {
      '/api': {
        target: 'http://127.0.0.1:8080',
        changeOrigin: true
      }
    }
  }
})