import { expect, test } from '@playwright/test'
import { loginAsAdmin, requirePassword } from './helpers.ts'

/** 되살리기, 조회 기록, 감사 기록 내보내기. `core.spec.ts`가 먼저 관리자의 비밀번호를 바꾼다. */
test.describe.configure({ mode: 'serial' })

const name = `되살릴 부서 ${Date.now().toString(36)}`

test.beforeAll(requirePassword)

test('삭제한 항목을 되살린다', async ({ page }) => {
  await loginAsAdmin(page)
  await page.goto('/objects/Department/new')
  await page.getByLabel(/^부서명/).fill(name)
  await page.getByLabel(/^부서 코드/).fill(`R${Date.now().toString(36)}`)
  await page.getByRole('button', { name: '저장', exact: true }).click()
  await expect(page.getByRole('heading', { name })).toBeVisible()
  await page.getByRole('button', { name: '삭제', exact: true }).click()
  await page.getByRole('alertdialog').getByRole('button', { name: '삭제' }).click()

  await page.getByRole('link', { name: '삭제한 항목' }).click()
  const row = page.getByRole('row').filter({ hasText: name })
  await row.getByRole('button', { name: '되살리기' }).click()
  await page.getByRole('alertdialog').getByRole('button', { name: '되살리기' }).click()
  await expect(page.getByRole('heading', { name })).toBeVisible()
})

test('사용자 조회가 감사 기록에 남고 엑셀로 내보낸다', async ({ page }) => {
  await loginAsAdmin(page)
  await page.goto('/objects/User?view=list')
  await expect(page.getByRole('table')).toBeVisible()
  await page.goto('/audit-logs?event=VIEW')
  await expect(page.getByRole('cell', { name: /^목록 \d+건$/ }).first()).toBeVisible()
  const download = page.waitForEvent('download')
  await page.getByRole('button', { name: '엑셀로 내보내기' }).click()
  expect((await download).suggestedFilename()).toMatch(/^감사기록_\d{8}\.xlsx$/)
})
