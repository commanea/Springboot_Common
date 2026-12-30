import { beforeEach, expect, test, vi } from 'vitest'
import { ApiError, api, refreshSession, setSessionEndHandler } from './api'

const fetchMock = vi.fn<typeof fetch>()
const reply = (status: number, body?: unknown) =>
  new Response(body === undefined ? null : JSON.stringify(body), { status })
const paths = () => fetchMock.mock.calls.map(([path]) => String(path).replace('/api/v1', ''))
const tokenOf = (call: number) => new Headers(fetchMock.mock.calls[call][1]?.headers).get('Authorization')

beforeEach(async () => {
  fetchMock.mockReset()
  vi.stubGlobal('fetch', fetchMock)
  fetchMock.mockResolvedValueOnce(reply(200, { accessToken: 'old' }))
  await api.login('a', 'b')
  fetchMock.mockClear()
})

test('토큰이 만료되면 한 번만 다시 받아 모든 요청을 재시도한다', async () => {
  fetchMock.mockImplementation(async (path, init) => {
    if (String(path).endsWith('/auth/refresh')) return reply(200, { accessToken: 'new' })
    return new Headers(init?.headers).get('Authorization') === 'Bearer new' ? reply(200, 'ok') : reply(401)
  })
  await expect(Promise.all([api.get('/a'), api.get('/b')])).resolves.toEqual(['ok', 'ok'])
  expect(paths().filter((path) => path === '/auth/refresh')).toHaveLength(1)
})

test('토큰을 다시 받는 동안 시작한 요청은 새 토큰을 기다린다', async () => {
  fetchMock.mockImplementation(async (path) =>
    String(path).endsWith('/auth/refresh') ? reply(200, { accessToken: 'new' }) : reply(200, 'ok'),
  )
  const refresh = refreshSession()
  await api.get('/a')
  await refresh
  expect(tokenOf(1)).toBe('Bearer new')
})

test('다시 받지 못하면 세션이 끝났다고 알린다', async () => {
  const ended = vi.fn()
  setSessionEndHandler(ended)
  fetchMock.mockImplementation(async () => reply(401, { code: 'UNAUTHENTICATED', detail: '로그인', errors: [] }))
  await expect(api.get('/a')).rejects.toMatchObject({ status: 401, code: 'UNAUTHENTICATED' })
  expect(ended).toHaveBeenCalledOnce()
})

test('항목별 오류를 코드로 찾을 수 있게 바꾼다', async () => {
  fetchMock.mockResolvedValueOnce(
    reply(400, { code: 'VALIDATION_FAILED', detail: '확인', errors: [{ field: 'name', message: '필수' }] }),
  )
  const error = await api.post('/a', {}).catch((e: ApiError) => e)
  expect(error).toBeInstanceOf(ApiError)
  expect((error as ApiError).fieldErrors).toEqual({ name: '필수' })
  expect(tokenOf(0)).toBe('Bearer old')
})

test('본문이 JSON이 아닌 오류도 문구로 알린다', async () => {
  fetchMock.mockResolvedValueOnce(new Response('<html>', { status: 502 }))
  await expect(api.get('/a')).rejects.toMatchObject({ status: 502, code: 'NETWORK' })
})
