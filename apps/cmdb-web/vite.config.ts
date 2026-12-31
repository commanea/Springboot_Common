import { fileURLToPath } from 'node:url'
import tailwindcss from '@tailwindcss/vite'
import react from '@vitejs/plugin-react'
import { loadEnv } from 'vite'
import { defineConfig } from 'vitest/config'

export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), 'CMDB_')
  // 앞단의 프록시가 Origin을 바꾸는 체험 환경에서만 CMDB_PROXY_ORIGIN으로 서버에 보낼 Origin을 정한다.
  const headers = env.CMDB_PROXY_ORIGIN ? { origin: env.CMDB_PROXY_ORIGIN } : undefined
  const proxy = { '/api': { target: env.CMDB_API_TARGET ?? 'http://localhost:8090', headers } }
  return {
    plugins: [react(), tailwindcss()],
    resolve: { alias: { '@': fileURLToPath(new URL('./src', import.meta.url)) } },
    server: { port: 5173, strictPort: true, proxy },
    preview: { port: 5173, strictPort: true, proxy },
    test: { include: ['src/**/*.test.ts'] },
  }
})
