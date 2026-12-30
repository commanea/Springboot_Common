import { createHmac } from 'node:crypto'
import { existsSync, readFileSync } from 'node:fs'
import { type Page, expect, test } from '@playwright/test'
import { changePassword, login, loginAsAdmin, requirePassword } from './helpers.ts'

/** 2단계 인증과 메일로 비밀번호 재설정. 서버에 `CMDB_ENCRYPTION_KEY`가 있어야 한다. */
test.describe.configure({ mode: 'serial' })

const run = Date.now().toString(36)
const member = { id: `secure-${run}`, name: `보안 ${run}`, email: `secure-${run}@example.com`, password: 'Member-Pass-2026' }
/** 시험용 메일 서버가 받은 메일을 적는 파일. 없으면 메일 시험을 건너뛴다. */
const mailFile = process.env.CMDB_MAIL_FILE ?? ''
let secret = ''
let recoveryCode = ''

test.beforeAll(requirePassword)

/** 인증 앱처럼 코드를 만든다. 같은 코드는 두 번 쓸 수 없으므로 구간을 달리한다. */
function totp(offset: number) {
  const alphabet = 'ABCDEFGHIJKLMNOPQRSTUVWXYZ234567'
  const bits = [...secret].map((char) => alphabet.indexOf(char).toString(2).padStart(5, '0')).join('')
  const key = Buffer.from(bits.match(/.{8}/g)!.map((byte) => parseInt(byte, 2)))
  const counter = Buffer.alloc(8)
  counter.writeBigInt64BE(BigInt(Math.floor(Date.now() / 30_000) + offset))
  const hash = createHmac('sha1', key).update(counter).digest()
  return String((hash.readUInt32BE(hash[19] & 15) & 0x7fffffff) % 1_000_000).padStart(6, '0')
}

async function submitCode(page: Page, code: string) {
  await page.getByLabel('인증 코드').fill(code)
  await page.getByRole('button', { name: '확인' }).click()
}

test('2단계 인증을 켜고 코드로 로그인한다', async ({ page, browser }) => {
  await loginAsAdmin(page)
  await page.goto('/objects/User/new')
  await page.getByLabel(/^로그인 ID/).fill(member.id)
  await page.getByLabel(/^이름/).fill(member.name)
  await page.getByLabel(/^이메일/).fill(member.email)
  await page.getByRole('button', { name: '저장', exact: true }).click()
  await page.getByRole('button', { name: '비밀번호 발급' }).click()
  await page.getByRole('alertdialog').getByRole('button', { name: '발급' }).click()
  const temporary = await page.getByRole('status').textContent()

  const context = await browser.newContext()
  const other = await context.newPage()
  await login(other, member.id, temporary!)
  await changePassword(other, temporary!, member.password)
  await login(other, member.id, member.password)
  await other.getByRole('button', { name: member.name }).click()
  await other.getByRole('menuitem', { name: '2단계 인증' }).click()
  await other.getByLabel('지금 비밀번호').fill(member.password)
  await other.getByRole('button', { name: '다음' }).click()
  await expect(other.getByRole('img', { name: '인증 앱에 등록할 QR 코드' })).toBeVisible()
  secret = (await other.getByTestId('secret').textContent())!.replace(/\s/g, '')
  await other.getByLabel('앱에 나온 6자리 코드').fill(totp(-1))
  await other.getByRole('button', { name: '확인하고 켜기' }).click()
  const codes = other.getByRole('list', { name: '복구 코드' }).getByRole('listitem')
  await expect(codes).toHaveCount(10)
  recoveryCode = (await codes.first().textContent())!
  await other.getByRole('button', { name: '보관했습니다' }).click()
  await expect(other.getByText('남은 복구 코드는 10개')).toBeVisible()
  await other.getByRole('button', { name: member.name }).click()
  await other.getByRole('menuitem', { name: '로그아웃' }).click()

  await login(other, member.id, member.password)
  await submitCode(other, 'wrong')
  await expect(other.getByText('인증 코드가 맞지 않거나')).toBeVisible()
  await submitCode(other, totp(0))
  await expect(other.getByRole('heading', { name: '안녕하세요' })).toBeVisible()
  await context.close()
})

test('메일의 링크로 비밀번호를 바꿔도 2단계 인증은 남는다', async ({ page }) => {
  test.skip(!mailFile, 'CMDB_MAIL_FILE이 없음')
  await page.goto('/')
  await page.getByRole('link', { name: '비밀번호를 잊었습니다' }).click()
  // 로그인 화면에도 같은 이름의 입력란이 있으므로 화면이 바뀐 뒤에 적는다.
  await expect(page.getByRole('heading', { name: '비밀번호 재설정' })).toBeVisible()
  await page.getByLabel('로그인 ID').fill(member.id)
  await page.getByRole('button', { name: '메일 보내기' }).click()
  await expect(page.getByRole('heading', { name: '메일을 확인해 주세요' })).toBeVisible()
  const findToken = () => {
    const mails = existsSync(mailFile) ? readFileSync(mailFile, 'utf8').split('=====') : []
    const mail = mails.filter((text) => text.includes(member.email)).map(decode).find((text) => text.includes('#token='))
    return mail?.match(/#token=([\w-]+)/)?.[1]
  }
  await expect.poll(findToken).toBeTruthy()
  await page.goto(`/password-reset#token=${findToken()}`)
  member.password = 'Member-Pass-2027'
  await page.getByLabel('새 비밀번호', { exact: true }).fill(member.password)
  await page.getByLabel('새 비밀번호 확인').fill(member.password)
  expect(page.url()).not.toContain('token')
  await page.getByRole('button', { name: '비밀번호 바꾸기' }).click()
  await expect(page.getByText('새 비밀번호로 로그인해 주세요')).toBeVisible()
  await login(page, member.id, member.password)
  await submitCode(page, recoveryCode)
  await expect(page.getByRole('heading', { name: '안녕하세요' })).toBeVisible()
})

/** 본문이 Base64나 quoted-printable이면 푼다. */
function decode(mail: string) {
  const [head, ...body] = mail.trimStart().split(/\n\n/)
  const text = body.join('\n\n')
  if (/base64/i.test(head)) return Buffer.from(text, 'base64').toString('utf8')
  if (/quoted-printable/i.test(head)) return text.replace(/=\n/g, '').replace(/=([0-9A-F]{2})/g, (_, hex) => String.fromCharCode(parseInt(hex, 16)))
  return text
}

test('관리자가 2단계 인증을 푼다', async ({ page, browser }) => {
  await loginAsAdmin(page)
  await page.goto('/objects/User')
  await page.getByLabel('검색').fill(member.id)
  await page.getByRole('link', { name: member.name }).click()
  await page.getByRole('tab', { name: '계정' }).click()
  await page.getByRole('button', { name: '2단계 인증 풀기' }).click()
  await page.getByRole('alertdialog').getByRole('button', { name: '풀기' }).click()
  await expect(page.getByText('꺼짐')).toBeVisible()
  const context = await browser.newContext()
  const other = await context.newPage()
  await login(other, member.id, member.password)
  await expect(other.getByRole('heading', { name: '안녕하세요' })).toBeVisible()
  await context.close()
})
