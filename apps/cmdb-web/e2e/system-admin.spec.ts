import { type Page, expect, test } from '@playwright/test'
import { changePassword, login, loginAsAdmin, pick, requirePassword } from './helpers.ts'

/** 부서 계층, 공통 코드, 계정 잠금, 세션, 감사 기록. `core.spec.ts`가 먼저 관리자의 비밀번호를 바꾼다. */
test.describe.configure({ mode: 'serial' })

const run = Date.now().toString(36)
const user = { id: `staff-${run}`, name: `직원 ${run}`, password: 'Staff-Pass-2026' }

test.beforeAll(requirePassword)

const save = (page: Page) => page.getByRole('button', { name: '저장', exact: true }).click()

test('부서를 계층에 더하고 순서를 바꾼다', async ({ page }) => {
  await loginAsAdmin(page)
  await page.goto('/objects/Department/new')
  await page.getByLabel(/^부서명/).fill(`본부 ${run}`)
  await page.getByLabel(/^부서 코드/).fill(`H${run}`)
  await save(page)
  await expect(page.getByRole('heading', { name: `본부 ${run}` })).toBeVisible()
  for (const [index, name] of [`가팀 ${run}`, `나팀 ${run}`].entries()) {
    await page.goto('/objects/Department')
    await page.getByRole('link', { name: `본부 ${run} 아래에 등록` }).click()
    await expect(page.getByLabel(/^순서/)).toHaveValue(String((index + 1) * 10))
    await page.getByLabel(/^부서명/).fill(name)
    await page.getByLabel(/^부서 코드/).fill(`T${index}${run}`)
    await save(page)
    await expect(page.getByRole('link', { name, exact: true })).toBeVisible()
  }
  await page.getByRole('button', { name: `나팀 ${run} 위로` }).click()
  const names = page.getByRole('main').getByRole('link', { name: new RegExp(`^[가나]팀 ${run}$`) })
  await expect(names).toHaveText([`나팀 ${run}`, `가팀 ${run}`])
  await page.reload()
  await expect(names).toHaveText([`나팀 ${run}`, `가팀 ${run}`])
  await page.getByRole('button', { name: '목록', exact: true }).click()
  await expect(page.getByRole('columnheader', { name: '부서 코드' })).toBeVisible()
})

test('공통 코드를 그룹 안에서 만들고 순서를 바꾼다', async ({ page }) => {
  await loginAsAdmin(page)
  await page.getByRole('link', { name: '공통 코드' }).click()
  await page.getByRole('link', { name: '그룹 만들기' }).click()
  await page.getByLabel(/^그룹명/).fill(`상태 ${run}`)
  await page.getByLabel(/^그룹 코드/).fill(`S${run}`)
  await save(page)
  await page.getByRole('navigation', { name: '코드 그룹' }).getByRole('link', { name: `상태 ${run}` }).click()
  await expect(page.getByText('이 그룹에 코드가 없습니다')).toBeVisible()
  for (const name of ['대기', '완료']) {
    await page.getByRole('link', { name: '코드 만들기' }).click()
    await page.getByLabel(/^코드명/).fill(name)
    await page.getByLabel(/^코드 값/).fill(name === '대기' ? 'WAIT' : 'DONE')
    await save(page)
    await expect(page.getByRole('cell', { name, exact: true })).toBeVisible()
  }
  await page.getByRole('button', { name: '완료 위로' }).click()
  await expect(page.getByRole('row').nth(1)).toContainText('완료')
})

test('잠긴 계정을 풀고 세션을 끊는다', async ({ page, browser }) => {
  await loginAsAdmin(page)
  await page.goto('/objects/User/new')
  await page.getByLabel(/^로그인 ID/).fill(user.id)
  await page.getByLabel(/^이름/).fill(user.name)
  await pick(page, /^부서/, `가팀 ${run}`)
  await save(page)
  await page.getByRole('button', { name: '비밀번호 발급' }).click()
  await page.getByRole('alertdialog').getByRole('button', { name: '발급' }).click()
  const temporary = await page.getByRole('status').textContent()
  await page.keyboard.press('Escape')
  const userUrl = page.url()

  const context = await browser.newContext()
  const other = await context.newPage()
  await login(other, user.id, temporary!)
  await changePassword(other, temporary!, user.password)
  for (let i = 0; i < 5; i++) {
    await login(other, user.id, 'Wrong-Pass-2026')
    await expect(other.getByRole('alert')).toBeVisible()
  }
  await login(other, user.id, user.password)
  await expect(other.getByRole('alert')).toBeVisible()

  await page.goto(userUrl)
  await page.getByRole('tab', { name: '계정' }).click()
  await page.getByRole('button', { name: '잠금 풀기' }).click()
  await page.getByRole('alertdialog').getByRole('button', { name: '잠금 풀기' }).click()
  await expect(page.getByText('잠김')).toBeHidden()
  await login(other, user.id, user.password)
  await expect(other.getByRole('heading', { name: '안녕하세요' })).toBeVisible()

  await page.getByRole('link', { name: '접속 세션' }).click()
  await page.getByLabel('검색').fill(user.name)
  await expect(page.getByRole('row')).toHaveCount(2)
  await page.getByRole('button', { name: '끊기' }).click()
  await page.getByRole('alertdialog').getByRole('button', { name: '끊기' }).click()
  await expect(page.getByText('찾은 세션이 없습니다')).toBeVisible()
  await other.reload()
  await expect(other.getByLabel('로그인 ID')).toBeVisible()
  await context.close()
})

test('부서를 눌러 그 부서의 사용자만 본다', async ({ page }) => {
  await loginAsAdmin(page)
  await page.goto('/objects/User')
  await page.getByRole('complementary', { name: '부서' }).getByRole('button', { name: `가팀 ${run}` }).click()
  await expect(page.getByRole('row')).toHaveCount(2)
  await expect(page.getByRole('link', { name: user.name })).toBeVisible()
})

test('내 접속에서 다른 브라우저를 끊는다', async ({ page, browser }) => {
  const context = await browser.newContext()
  const other = await context.newPage()
  await login(other, user.id, user.password)
  await expect(other.getByRole('heading', { name: '안녕하세요' })).toBeVisible()
  await login(page, user.id, user.password)
  await page.getByRole('button', { name: user.name }).click()
  await page.getByRole('menuitem', { name: '내 접속' }).click()
  await expect(page.getByText('지금 쓰는 세션')).toBeVisible()
  await page.getByRole('button', { name: '다른 접속 모두 끊기' }).click()
  await page.getByRole('alertdialog').getByRole('button', { name: '모두 끊기' }).click()
  await expect(page.getByRole('row')).toHaveCount(2)
  await other.reload()
  await expect(other.getByLabel('로그인 ID')).toBeVisible()
  await context.close()
})

test('감사 기록에서 로그인 실패를 찾는다', async ({ page }) => {
  await loginAsAdmin(page)
  await page.getByRole('link', { name: '감사 기록' }).click()
  await page.getByLabel('검색').fill(user.name)
  await page.getByRole('combobox', { name: '결과' }).click()
  await page.getByRole('option', { name: '실패' }).click()
  // 다섯 번 틀리고, 잠긴 뒤 한 번 더 거부되었다.
  await expect(page.getByText('전체 6건')).toBeVisible()
  await page.getByLabel('종료일').fill('2020-01-01')
  await expect(page.getByText('조건에 맞는 기록이 없습니다')).toBeVisible()
})
