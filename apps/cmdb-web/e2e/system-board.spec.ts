import { type Page, expect, test } from '@playwright/test'
import { changePassword, login, loginAsAdmin, requirePassword } from './helpers.ts'

/** 게시판 만들기, 글, 첨부, 댓글, 작성자와 관리자의 차이. `core.spec.ts`가 먼저 관리자의 비밀번호를 바꾼다. */
test.describe.configure({ mode: 'serial' })

const run = Date.now().toString(36)
const board = `소식 ${run}`
const title = `회의록 ${run}`
const member = { id: `member-${run}`, name: `회원 ${run}`, password: 'Member-Pass-2026' }

test.beforeAll(requirePassword)

const save = (page: Page) => page.getByRole('button', { name: '저장', exact: true }).click()

async function openBoard(page: Page) {
  await page.getByRole('link', { name: '게시판', exact: true }).click()
  await page.getByRole('navigation', { name: '게시판' }).getByRole('link', { name: board }).click()
  await expect(page.getByRole('heading', { name: board })).toBeVisible()
}

test('관리자가 게시판과 회원을 만든다', async ({ page, browser }) => {
  await loginAsAdmin(page)
  await page.getByRole('link', { name: '게시판 관리' }).click()
  await page.getByRole('link', { name: '등록' }).click()
  await page.getByLabel(/^게시판명/).fill(board)
  for (const name of ['댓글 허용', '첨부 허용']) {
    await page.getByRole('radiogroup', { name }).getByRole('radio', { name: '예', exact: true }).click()
  }
  await save(page)
  await expect(page.getByRole('heading', { name: board })).toBeVisible()

  await page.goto('/objects/User/new')
  await page.getByLabel(/^로그인 ID/).fill(member.id)
  await page.getByLabel(/^이름/).fill(member.name)
  await save(page)
  await page.getByRole('button', { name: '비밀번호 발급' }).click()
  await page.getByRole('alertdialog').getByRole('button', { name: '발급' }).click()
  const temporary = await page.getByRole('status').textContent()
  const context = await browser.newContext()
  const other = await context.newPage()
  await login(other, member.id, temporary!)
  await changePassword(other, temporary!, member.password)
  await context.close()
})

test('회원이 서식과 첨부가 있는 글을 쓰고 고친다', async ({ page }) => {
  await login(page, member.id, member.password)
  await openBoard(page)
  await expect(page.getByText('아직 글이 없습니다')).toBeVisible()
  await expect(page.getByRole('link', { name: '게시판 설정' })).toBeHidden()
  await page.getByRole('link', { name: '글쓰기' }).click()
  await expect(page.getByLabel('공지로 목록 위에 보여 주기')).toBeHidden()
  await save(page)
  await expect(page.getByText('필수 항목입니다.')).toHaveCount(2)

  await page.getByLabel('제목', { exact: true }).fill(title)
  const editor = page.getByRole('textbox', { name: '본문' })
  await editor.click()
  await page.getByRole('button', { name: '제목 2' }).click()
  await page.keyboard.type('안건')
  await page.keyboard.press('Enter')
  await page.getByRole('button', { name: '굵게' }).click()
  await page.keyboard.type('예산 검토')
  await page.keyboard.press('Enter')
  await page.getByRole('button', { name: '링크' }).click()
  await page.getByLabel('링크 주소').fill('example.com/doc')
  await page.keyboard.press('Enter')
  await page.locator('#post-files').setInputFiles({ name: '자료.txt', mimeType: 'text/plain', buffer: Buffer.from('내용') })
  await expect(page.getByRole('button', { name: '자료.txt 빼기' })).toBeVisible()
  await save(page)

  const article = page.getByRole('article')
  await expect(article.getByRole('heading', { name: title })).toBeVisible()
  await expect(article.getByRole('heading', { name: '안건', level: 2 })).toBeVisible()
  await expect(article.locator('strong')).toHaveText('예산 검토')
  await expect(article.getByRole('link', { name: 'example.com/doc' })).toHaveAttribute('href', 'https://example.com/doc')
  const download = page.waitForEvent('download')
  await article.getByRole('button', { name: /^자료.txt/ }).click()
  expect((await download).suggestedFilename()).toBe('자료.txt')

  await article.getByRole('link', { name: '수정' }).click()
  await expect(page.getByRole('textbox', { name: '본문' })).toContainText('예산 검토')
  await page.getByLabel('제목', { exact: true }).fill(`${title} 최종`)
  await save(page)
  await expect(article.getByRole('heading', { name: `${title} 최종` })).toBeVisible()
  await expect(article.locator('strong')).toHaveText('예산 검토')
})

test('본문을 검색하고 댓글을 쓰고 고친다', async ({ page }) => {
  await login(page, member.id, member.password)
  await openBoard(page)
  await page.getByLabel('검색').fill('없는 말')
  await expect(page.getByText('조건에 맞는 글이 없습니다')).toBeVisible()
  await page.getByLabel('검색').fill('예산')
  await page.getByRole('link', { name: `${title} 최종` }).click()
  await page.getByLabel('댓글 쓰기').fill('확인했습니다')
  await page.getByRole('button', { name: '등록' }).click()
  const comment = page.getByRole('listitem').filter({ hasText: '확인했습니다' })
  await comment.getByRole('button', { name: '수정' }).click()
  await page.getByLabel('댓글 수정').fill('다시 확인했습니다')
  await page.getByRole('button', { name: '저장' }).click()
  await expect(page.getByText('다시 확인했습니다')).toBeVisible()
  await expect(page.getByText('(수정됨)')).toBeVisible()
})

test('관리자가 공지로 올리고 남의 글을 지운다', async ({ page }) => {
  await loginAsAdmin(page)
  await openBoard(page)
  await page.getByRole('link', { name: `${title} 최종` }).click()
  await page.getByRole('article').getByRole('link', { name: '수정' }).click()
  await page.getByLabel('공지로 목록 위에 보여 주기').click()
  await save(page)
  await expect(page.getByRole('article').getByText('공지', { exact: true })).toBeVisible()
  await openBoard(page)
  await expect(page.getByRole('link', { name: `${title} 최종` })).toHaveCount(2)
  await page.getByRole('link', { name: `${title} 최종` }).first().click()
  await page.getByRole('article').getByRole('button', { name: '삭제' }).click()
  await page.getByRole('alertdialog').getByRole('button', { name: '삭제' }).click()
  await expect(page.getByText('아직 글이 없습니다')).toBeVisible()
})
