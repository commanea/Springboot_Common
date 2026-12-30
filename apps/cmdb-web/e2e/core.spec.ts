import { type Page, expect, test } from '@playwright/test'

/**
 * 관리자가 클래스를 만들고, 객체를 관리하고, 권한이 적은 사용자를 만들어 확인하는 전체 흐름.
 * 다시 실행해도 겹치지 않게 만드는 것의 이름에 실행마다 다른 값을 붙인다.
 */
test.describe.configure({ mode: 'serial' })

const INITIAL_PASSWORD = process.env.CMDB_ADMIN_PASSWORD ?? ''
const PASSWORD = `${INITIAL_PASSWORD}-New1`
const run = Date.now().toString(36)
const asset = { code: `Asset${run}`, name: `자산 ${run}` }
const laptop = { code: `Laptop${run}`, name: `노트북 ${run}` }
const viewer = { id: `viewer-${run}`, name: `조회자 ${run}`, role: `조회 역할 ${run}`, password: 'Viewer-Pass-2026' }

async function login(page: Page, id: string, password: string) {
  await page.goto('/')
  await page.getByLabel('로그인 ID').fill(id)
  await page.getByLabel('비밀번호').fill(password)
  await page.getByRole('button', { name: '로그인' }).click()
}

async function changePassword(page: Page, from: string, to: string) {
  await page.getByLabel('지금 비밀번호').fill(from)
  await page.getByLabel('새 비밀번호', { exact: true }).fill(to)
  await page.getByLabel('새 비밀번호 확인').fill(to)
  await page.getByRole('button', { name: '비밀번호 바꾸기' }).click()
  await expect(page.getByText('새 비밀번호로 로그인해 주세요')).toBeVisible()
}

async function loginAsAdmin(page: Page) {
  await login(page, 'admin', PASSWORD)
  await expect(page.getByRole('heading', { name: '안녕하세요' })).toBeVisible()
}

async function choose(page: Page, label: string, option: string) {
  await page.getByRole('combobox', { name: label, exact: true }).click()
  await page.getByRole('option', { name: option, exact: true }).click()
}

async function pick(page: Page, label: string | RegExp, item: string) {
  await page.getByLabel(label).click()
  await page.getByRole('dialog').getByLabel('검색').fill(item)
  await page.getByRole('dialog').getByRole('button', { name: item }).first().click()
}

async function addField(page: Page, code: string, name: string, attribute: string, index: number) {
  await page.getByRole('button', { name: '항목 더하기' }).click()
  await page.getByLabel('항목 이름').last().fill(name)
  await page.getByLabel('항목 코드').last().fill(code)
  await page.getByRole('button', { name: `${name} 속성` }).click()
  await page.getByRole('dialog').getByLabel('검색').fill(attribute)
  await page.getByRole('dialog').getByRole('button', { name: attribute }).first().click()
  await expect(page.getByLabel('항목 코드')).toHaveCount(index)
}

test.beforeAll(() => {
  expect(INITIAL_PASSWORD, 'CMDB_ADMIN_PASSWORD에 서버와 같은 값을 넣어야 합니다.').not.toBe('')
})

test('첫 로그인에서 비밀번호를 바꾼다', async ({ page }) => {
  await login(page, 'admin', INITIAL_PASSWORD)
  const forced = page.getByRole('heading', { name: '비밀번호를 바꿔 주세요' })
  const failed = page.getByRole('alert')
  await expect(forced.or(failed)).toBeVisible()
  // 같은 서버에서 다시 실행하면 이미 바뀌어 있다.
  test.skip(await failed.isVisible(), '이미 바꾼 서버')
  await changePassword(page, INITIAL_PASSWORD, PASSWORD)
})

test('속성을 만들고 잘못된 입력은 항목 옆에 알린다', async ({ page }) => {
  await loginAsAdmin(page)
  await page.getByRole('link', { name: '속성' }).click()
  await page.getByRole('button', { name: '속성 만들기' }).click()
  await page.getByLabel('이름').fill(`가격 ${run}`)
  await page.getByLabel('코드').fill('1price')
  await choose(page, '자료형', '숫자')
  await page.getByLabel('최솟값').fill('0')
  await page.getByRole('button', { name: '저장' }).click()
  await expect(page.getByRole('dialog').getByRole('alert')).toBeVisible()
  await page.getByLabel('코드').fill(`price${run}`)
  await page.getByRole('button', { name: '저장' }).click()
  await expect(page.getByRole('dialog')).toBeHidden()
  await page.getByLabel('검색').fill(run)
  await expect(page.getByRole('row', { name: `가격 ${run}` }).getByText('0 이상')).toBeVisible()
})

test('상속하는 클래스를 만들면 메뉴에 나타난다', async ({ page }) => {
  await loginAsAdmin(page)
  await page.goto('/classes/new')
  await page.getByLabel('이름', { exact: true }).fill(asset.name)
  await page.getByLabel('코드', { exact: true }).fill(asset.code)
  await page.getByLabel('항목 이름').fill('자산명')
  await page.getByLabel('항목 코드').fill('name')
  await page.getByRole('button', { name: '자산명 속성' }).click()
  await page.getByRole('dialog').getByLabel('검색').fill('text')
  await page.getByRole('dialog').getByRole('button', { name: /^짧은 글/ }).click()
  await addField(page, 'price', '구매가', `가격 ${run}`, 2)
  await addField(page, 'owner', '담당 부서', '부서', 3)
  await page.getByRole('button', { name: '저장' }).click()
  await expect(page.getByRole('heading', { name: `${asset.name} 클래스` })).toBeVisible()

  await page.goto('/classes/new')
  await page.getByLabel('이름', { exact: true }).fill(laptop.name)
  await page.getByLabel('코드', { exact: true }).fill(laptop.code)
  await choose(page, '상위 클래스', asset.name)
  await addField(page, 'manual', '설명서', '파일', 1)
  await page.getByLabel('설명서 여러 값').click()
  await page.getByRole('button', { name: '저장' }).click()
  await expect(page.getByRole('navigation', { name: '메뉴' }).getByRole('link', { name: laptop.name })).toBeVisible()
})

test('객체를 등록, 검색, 수정하고 이력을 확인한다', async ({ page }) => {
  await loginAsAdmin(page)
  await page.goto('/objects/Department/new')
  await page.getByLabel(/^부서 코드/).fill(`D${run}`)
  await page.getByLabel(/^부서명/).fill(`개발팀 ${run}`)
  await page.getByRole('button', { name: '저장' }).click()
  await expect(page.getByRole('heading', { name: `개발팀 ${run}` })).toBeVisible()

  await page.goto(`/objects/${asset.code}`)
  await page.getByRole('button', { name: '등록' }).click()
  await page.getByRole('menuitem', { name: laptop.name }).click()
  await page.getByRole('button', { name: '저장' }).click()
  await expect(page.locator('#field-name-message')).toBeVisible()
  await page.getByLabel(/^자산명/).fill('그램 16')
  await page.getByLabel(/^구매가/).fill('1,890,000')
  await pick(page, /^담당 부서/, `개발팀 ${run}`)
  await page.locator('#field-manual').setInputFiles([
    { name: '설명서.txt', mimeType: 'text/plain', buffer: Buffer.from('사용법') },
    { name: '보증서.txt', mimeType: 'text/plain', buffer: Buffer.from('보증') },
  ])
  await expect(page.getByText('보증서.txt')).toBeVisible()
  await page.getByRole('button', { name: '저장' }).click()
  await expect(page.getByText('1,890,000')).toBeVisible()

  const download = page.waitForEvent('download')
  await page.getByRole('button', { name: /설명서\.txt/ }).click()
  expect((await download).suggestedFilename()).toBe('설명서.txt')

  await page.getByRole('link', { name: '수정', exact: true }).click()
  await page.getByLabel(/^구매가/).fill('1500000')
  await page.getByRole('button', { name: '저장' }).click()
  await page.getByRole('tab', { name: '변경 이력' }).click()
  await expect(page.locator('del')).toHaveText('1890000')
  await expect(page.locator('ins')).toHaveText('1500000')

  await page.goto(`/objects/${asset.code}`)
  await page.getByLabel('검색').fill('그램')
  await expect(page.getByRole('link', { name: '그램 16' })).toBeVisible()
  await page.getByRole('button', { name: '조건' }).click()
  await choose(page, '조건 항목', '구매가')
  await page.locator('#filter-value').fill('2000000')
  await page.getByRole('button', { name: '조건 더하기' }).click()
  await expect(page.getByText('조건에 맞는 결과가 없습니다')).toBeVisible()
  await page.reload()
  await expect(page.getByText('조건에 맞는 결과가 없습니다')).toBeVisible()
  await page.getByRole('button', { name: '구매가 조건 빼기' }).click()
  await expect(page.getByRole('link', { name: '그램 16' })).toBeVisible()
})

test('참조하는 객체가 있으면 삭제하지 못하고 연결된 객체로 보인다', async ({ page }) => {
  await loginAsAdmin(page)
  await page.goto(`/objects/Department?keyword=${encodeURIComponent(run)}`)
  await page.getByRole('link', { name: `개발팀 ${run}` }).click()
  await page.getByRole('tab', { name: '연결된 객체' }).click()
  await expect(page.getByRole('link', { name: '그램 16' })).toBeVisible()
  await page.getByRole('button', { name: '삭제' }).click()
  await page.getByRole('alertdialog').getByRole('button', { name: '삭제' }).click()
  await expect(page.locator('[data-sonner-toast]', { hasText: '참조' })).toBeVisible()
  await expect(page.getByRole('alertdialog')).toBeVisible()
})

test('조회 권한만 받은 사용자는 보기만 한다', async ({ page, browser }) => {
  await loginAsAdmin(page)
  await page.goto('/objects/Role/new')
  await page.getByLabel(/^역할명/).fill(viewer.role)
  await page.getByRole('button', { name: '저장' }).click()
  await page.getByRole('tab', { name: '권한' }).click()
  await page.getByLabel(`${asset.name} 조회`).click()
  await page.getByLabel(`${laptop.name} 조회`).click()
  await page.getByRole('button', { name: '권한 저장' }).click()
  await expect(page.getByText('권한을 저장했습니다.')).toBeVisible()

  await page.goto('/objects/User/new')
  await page.getByLabel(/^로그인 ID/).fill(viewer.id)
  await page.getByLabel(/^이름/).fill(viewer.name)
  await pick(page, /^역할/, viewer.role)
  await page.getByRole('radiogroup', { name: /사용/ }).getByRole('radio', { name: '예', exact: true }).click()
  await page.getByRole('button', { name: '저장' }).click()
  await page.getByRole('button', { name: '비밀번호 발급' }).click()
  await page.getByRole('alertdialog').getByRole('button', { name: '발급' }).click()
  const temporary = await page.getByRole('status').textContent()

  const context = await browser.newContext({ locale: 'ko-KR', baseURL: 'http://localhost:5173' })
  const other = await context.newPage()
  await login(other, viewer.id, temporary!)
  await changePassword(other, temporary!, viewer.password)
  await login(other, viewer.id, viewer.password)
  await other.getByRole('main').getByRole('link', { name: laptop.name }).click()
  await other.getByRole('link', { name: '그램 16' }).click()
  await expect(other.getByRole('tab', { name: '변경 이력' })).toBeVisible()
  await expect(other.getByRole('link', { name: '수정', exact: true })).toBeHidden()
  await expect(other.getByRole('button', { name: '삭제' })).toBeHidden()
  await other.goto('/classes')
  await expect(other.getByText('권한이 없습니다')).toBeVisible()
  await context.close()
})

test('새로 고쳐도 로그인이 이어지고 로그아웃하면 끝난다', async ({ page }) => {
  await loginAsAdmin(page)
  await page.reload()
  await expect(page.getByRole('heading', { name: '안녕하세요' })).toBeVisible()
  await page.getByRole('button', { name: '관리자' }).click()
  await page.getByRole('menuitem', { name: '로그아웃' }).click()
  await expect(page.getByLabel('로그인 ID')).toBeVisible()
  await page.reload()
  await expect(page.getByLabel('로그인 ID')).toBeVisible()
})
