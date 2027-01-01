import { expect, test } from '@playwright/test'
import { changePassword, choose, login, loginAsAdmin, pick, requirePassword } from './helpers.ts'

/** 알림 위젯과 제한한 항목. `system-assets.spec.ts`가 먼저 기본 구성을 설치한다. */
test.describe.configure({ mode: 'serial' })

const run = Date.now().toString(36)
const item = `모자란 볼펜 ${run}`
const computer = `제한 확인용 노트북 ${run}`
const clerk = { role: `자산 담당 ${run}`, id: `clerk-${run}`, name: `담당 ${run}`, password: 'Member-Pass-2026' }

test.beforeAll(requirePassword)

test('안전 재고 이하인 아이템을 첫 화면에서 알린다', async ({ page }) => {
  await loginAsAdmin(page)
  await page.goto('/objects/Item/new')
  await page.getByLabel(/^아이템명/).fill(item)
  await page.getByLabel(/^아이템 코드/).fill(`P-${run}`)
  await choose(page, '단위', '개')
  await page.getByLabel(/^재고 수량/).fill('1')
  await page.getByLabel(/^안전 재고/).fill('100000')
  await page.getByRole('button', { name: '저장', exact: true }).click()
  await expect(page.getByRole('heading', { name: item })).toBeVisible()
  await page.goto('/')
  await expect(page.getByRole('region', { name: '안전 재고 이하' }).getByText('재고 수량 1 / 안전 재고 100,000').first()).toBeVisible()

  const name = `구입한 날 ${run}`
  await page.getByRole('button', { name: '위젯 추가' }).click()
  await page.getByLabel('이름', { exact: true }).fill(name)
  await choose(page, '대상 개체유형', '자산')
  await choose(page, '모양', '다가오는 날짜')
  await choose(page, '살필 항목', '구입일')
  await page.getByLabel('며칠 전부터').fill('7')
  await pick(page, '메일을 받을 역할', 'ADMIN')
  await page.getByRole('button', { name: '저장', exact: true }).click()
  await expect(page.getByRole('region', { name })).toBeVisible()
  await page.getByRole('button', { name: `${name} 위젯 수정` }).click()
  await expect(page.getByRole('button', { name: 'ADMIN 빼기' })).toBeVisible()
  await page.getByRole('button', { name: '삭제' }).click()
  await page.getByRole('alertdialog').getByRole('button', { name: '삭제' }).click()
  await expect(page.getByRole('region', { name })).toBeHidden()
})

test('제한한 항목은 허용한 역할만 본다', async ({ page, browser }) => {
  await loginAsAdmin(page)
  await page.goto('/objects/Computer/new')
  await page.getByLabel(/^자산명/).fill(computer)
  await page.getByLabel(/^자산 번호/).fill(`L-${run}`)
  await choose(page, '상태', '사용 중')
  await page.getByLabel(/^구입가/).fill('1234567')
  await page.getByRole('button', { name: '저장', exact: true }).click()
  await expect(page.getByRole('heading', { name: computer })).toBeVisible()

  await page.goto('/classes/Asset')
  const restricted = page.getByRole('checkbox', { name: '구입가 제한' })
  await restricted.click()
  await page.getByRole('button', { name: '저장', exact: true }).click()
  await expect(page.getByText('개체유형을 저장했습니다.')).toBeVisible()

  await page.goto('/objects/Role/new')
  await page.getByLabel(/^역할명/).fill(clerk.role)
  await page.getByRole('button', { name: '저장', exact: true }).click()
  await page.getByRole('tab', { name: '권한' }).click()
  await page.getByLabel('컴퓨터 조회', { exact: true }).click()
  await page.getByLabel('컴퓨터 수정', { exact: true }).click()
  await page.getByRole('button', { name: '권한 저장' }).click()
  await expect(page.getByText('권한을 저장했습니다.')).toBeVisible()
  const roleUrl = page.url()
  await page.goto('/objects/User/new')
  await page.getByLabel(/^로그인 ID/).fill(clerk.id)
  await page.getByLabel(/^이름/).fill(clerk.name)
  await pick(page, /^역할/, clerk.role)
  await page.getByRole('button', { name: '저장', exact: true }).click()
  await page.getByRole('button', { name: '비밀번호 발급' }).click()
  await page.getByRole('alertdialog').getByRole('button', { name: '발급' }).click()
  const temporary = await page.getByRole('status').textContent()

  const context = await browser.newContext()
  const other = await context.newPage()
  await login(other, clerk.id, temporary!)
  await changePassword(other, temporary!, clerk.password)
  await login(other, clerk.id, clerk.password)
  await other.getByRole('main').getByRole('link', { name: '컴퓨터' }).click()
  await other.getByRole('link', { name: computer }).click()
  await expect(other.getByText('자산 번호')).toBeVisible()
  await expect(other.getByText('구입가')).toBeHidden()

  await page.goto(roleUrl)
  await page.getByRole('tab', { name: '권한' }).click()
  await page.getByLabel('자산의 구입가 조회').click()
  await page.getByRole('button', { name: '권한 저장' }).click()
  await expect(page.getByText('권한을 저장했습니다.')).toBeVisible()
  await other.reload()
  await expect(other.getByText('1,234,567')).toBeVisible()
  await other.getByRole('link', { name: '수정', exact: true }).click()
  await expect(other.getByLabel(/^자산 번호/)).toBeVisible()
  await expect(other.getByLabel(/^구입가/)).toBeHidden()
  await context.close()

  await page.goto('/classes/Asset')
  await restricted.click()
  await page.getByRole('button', { name: '저장', exact: true }).click()
  await expect(page.getByText('개체유형을 저장했습니다.')).toBeVisible()
})
