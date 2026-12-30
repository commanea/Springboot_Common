import { type Page, expect } from '@playwright/test'

/** 서버를 처음 실행할 때 지정한 관리자의 비밀번호. */
export const INITIAL_PASSWORD = process.env.CMDB_ADMIN_PASSWORD ?? ''
/** 첫 로그인에서 바꾼 비밀번호. */
export const PASSWORD = `${INITIAL_PASSWORD}-New1`

/** 비밀번호를 지정하지 않고 실행하면 이유를 알리고 멈춘다. */
export function requirePassword() {
  expect(INITIAL_PASSWORD, 'CMDB_ADMIN_PASSWORD에 서버와 같은 값을 넣어야 합니다.').not.toBe('')
}

export async function login(page: Page, id: string, password: string) {
  await page.goto('/')
  await page.getByLabel('로그인 ID').fill(id)
  await page.getByLabel('비밀번호').fill(password)
  await page.getByRole('button', { name: '로그인' }).click()
}

export async function changePassword(page: Page, from: string, to: string) {
  await page.getByLabel('지금 비밀번호').fill(from)
  await page.getByLabel('새 비밀번호', { exact: true }).fill(to)
  await page.getByLabel('새 비밀번호 확인').fill(to)
  await page.getByRole('button', { name: '비밀번호 바꾸기' }).click()
  await expect(page.getByText('새 비밀번호로 로그인해 주세요')).toBeVisible()
}

export async function loginAsAdmin(page: Page) {
  await login(page, 'admin', PASSWORD)
  await expect(page.getByRole('heading', { name: '안녕하세요' })).toBeVisible()
}

export async function choose(page: Page, label: string, option: string) {
  await page.getByRole('combobox', { name: label, exact: true }).click()
  await page.getByRole('option', { name: option, exact: true }).click()
}

export async function pick(page: Page, label: string | RegExp, item: string) {
  await page.getByLabel(label).click()
  await page.getByRole('dialog').getByLabel('검색').fill(item)
  await page.getByRole('dialog').getByRole('button', { name: item }).first().click()
}
