import { readFile } from 'node:fs/promises'
import { type Page, expect, test } from '@playwright/test'
import { choose, loginAsAdmin, pick, requirePassword } from './helpers.ts'

/** 기본 구성 설치, 자산과 관계도, 엑셀, 위젯. `core.spec.ts`가 먼저 관리자의 비밀번호를 바꾼다. */
test.describe.configure({ mode: 'serial' })

const run = Date.now().toString(36)
const vendor = `한빛상사 ${run}`
const computer = `개발용 노트북 ${run}`
const number = `PC-${run}`

test.beforeAll(requirePassword)

const save = (page: Page) => page.getByRole('button', { name: '저장', exact: true }).click()

async function exportList(page: Page) {
  const download = page.waitForEvent('download')
  await page.getByRole('button', { name: '엑셀' }).click()
  await page.getByRole('menuitem', { name: '지금 조건으로 내보내기' }).click()
  const file = await download
  expect(file.suggestedFilename()).toMatch(/^컴퓨터_\d{8}\.xlsx$/)
  return readFile(await file.path())
}

test('기본 구성을 설치하면 메뉴와 위젯이 생긴다', async ({ page }) => {
  await loginAsAdmin(page)
  await page.getByRole('link', { name: '기본 구성', exact: true }).click()
  for (const name of ['자산관리', '아이템관리']) {
    const pack = page.getByRole('listitem').filter({ has: page.getByRole('heading', { name }) })
    const install = pack.getByRole('button', { name: '설치' })
    await expect(install.or(pack.getByText('설치됨'))).toBeVisible()
    if (await install.isVisible()) {
      await install.click()
      await page.getByRole('alertdialog').getByRole('button', { name: '설치' }).click()
    }
    await expect(pack.getByText('설치됨')).toBeVisible()
  }
  await expect(page.getByRole('navigation', { name: '메뉴' }).getByRole('link', { name: '컴퓨터' })).toBeVisible()
  await page.goto('/')
  await expect(page.getByRole('region', { name: '전체 자산' })).toBeVisible()
})

test('자산을 등록하고 관계도에서 이동한다', async ({ page }) => {
  await loginAsAdmin(page)
  await page.goto('/objects/Vendor/new')
  await page.getByLabel(/^거래처명/).fill(vendor)
  await save(page)
  await expect(page.getByRole('heading', { name: vendor })).toBeVisible()

  await page.goto('/objects/Computer/new')
  await page.getByLabel(/^자산명/).fill(computer)
  await page.getByLabel(/^자산 번호/).fill(number)
  await choose(page, '상태', '사용 중')
  await pick(page, /^구입처/, vendor)
  await page.getByLabel(/^구입가/).fill('1,890,000')
  await save(page)
  await expect(page.getByRole('heading', { name: computer })).toBeVisible()

  await page.getByRole('tab', { name: '관계도' }).click()
  const graph = page.getByRole('region', { name: '관계도' })
  await expect(graph.getByText('구입처')).toBeVisible()
  await page.getByRole('button', { name: '2단계' }).click()
  await graph.getByRole('link', { name: vendor }).click()
  await expect(page.getByRole('heading', { name: vendor })).toBeVisible()
  await page.getByRole('tab', { name: '관계도' }).click()
  await expect(graph.getByRole('link', { name: computer })).toBeVisible()
})

test('엑셀로 내보낸 파일을 다시 가져온다', async ({ page }) => {
  await loginAsAdmin(page)
  await page.goto(`/objects/Computer?keyword=${encodeURIComponent(run)}`)
  await expect(page.getByRole('link', { name: computer })).toBeVisible()
  const content = await exportList(page)

  const load = async (buffer: Buffer) => {
    await page.getByRole('button', { name: '엑셀' }).click()
    await page.getByRole('menuitem', { name: '가져오기' }).click()
    await page.getByLabel(/^엑셀 파일/).setInputFiles({ name: '자산.xlsx', mimeType: 'application/octet-stream', buffer })
  }
  await load(content)
  const dialog = page.getByRole('dialog')
  await expect(dialog.getByText('등록 0건, 수정 0건, 그대로 1건입니다.')).toBeVisible()
  await expect(dialog.getByRole('button', { name: '가져오기' })).toBeDisabled()
  await dialog.getByRole('button', { name: '닫기' }).first().click()

  await load(Buffer.from('엑셀이 아닌 파일'))
  await expect(dialog.getByText('읽을 수 없는 파일입니다')).toBeVisible()
  await dialog.getByRole('button', { name: '닫기' }).first().click()

  // 내보낸 뒤에 고치면 내보낸 파일의 값으로 되돌릴 때 버전이 달라 거부한다.
  await page.getByRole('link', { name: computer }).click()
  await page.getByRole('link', { name: '수정', exact: true }).click()
  await page.getByLabel(/^구입가/).fill('1500000')
  await save(page)
  await expect(page.getByText('1,500,000')).toBeVisible()
  await page.goto('/objects/Computer')
  await load(content)
  await expect(dialog.getByText(/틀린 곳이 1개/)).toBeVisible()
})

test('출고를 등록하면 재고가 줄고 재고보다 많으면 막는다', async ({ page }) => {
  const item = `복사 용지 ${run}`
  await loginAsAdmin(page)
  await page.goto('/objects/Item/new')
  await page.getByLabel(/^아이템명/).fill(item)
  await page.getByLabel(/^아이템 코드/).fill(`I-${run}`)
  await choose(page, '단위', '상자')
  await page.getByLabel(/^재고 수량/).fill('10')
  await save(page)
  await expect(page.getByRole('heading', { name: item })).toBeVisible()
  const itemUrl = page.url()

  await page.goto('/objects/StockMovement/new')
  await page.getByLabel(/^제목/).fill(`출고 ${run}`)
  await pick(page, /^아이템/, item)
  await choose(page, '종류', '출고')
  await page.getByLabel(/^수량/).fill('11')
  await page.getByLabel(/^날짜/).fill('2027-01-31')
  await save(page)
  await expect(page.getByText('재고가 부족합니다. 지금 재고는 10입니다.')).toBeVisible()
  await page.getByLabel(/^수량/).fill('4')
  await save(page)
  await expect(page.getByRole('heading', { name: `출고 ${run}` })).toBeVisible()
  await page.goto(itemUrl)
  await expect(page.getByRole('definition').filter({ hasText: /^6$/ })).toBeVisible()
})

test('위젯을 더하고 막대로 목록을 연다', async ({ page }) => {
  await loginAsAdmin(page)
  const name = `구입처별 자산 ${run}`
  await page.getByRole('button', { name: '위젯 추가' }).click()
  await page.getByLabel('이름', { exact: true }).fill(name)
  await choose(page, '대상 개체유형', '자산')
  await choose(page, '모양', '막대')
  await choose(page, '나눌 항목', '구입처')
  await choose(page, '계산할 값', '구입가 합계')
  await save(page)
  const widget = page.getByRole('region', { name, exact: true })
  await widget.getByRole('link', { name: vendor }).click()
  await expect(page.getByRole('link', { name: computer })).toBeVisible()

  await page.goto('/')
  await page.getByRole('button', { name: `${name} 위젯 수정` }).click()
  await page.getByRole('button', { name: '삭제' }).click()
  await page.getByRole('alertdialog').getByRole('button', { name: '삭제' }).click()
  await expect(widget).toBeHidden()
})
