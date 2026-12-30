import { defineConfig, devices } from '@playwright/test'

/** 실제 cmdb-server(기본 포트 8090)와 화면을 함께 확인한다. */
export default defineConfig({
  testDir: 'e2e',
  // 같은 서버의 데이터를 차례로 만들며 확인하므로 순서대로 실행한다.
  workers: 1,
  timeout: 40_000,
  reporter: 'list',
  use: { actionTimeout: 8_000, baseURL: 'http://localhost:5173', locale: 'ko-KR', ...devices['Desktop Chrome'] },
  webServer: { command: 'npm run dev', url: 'http://localhost:5173', reuseExistingServer: true },
})
