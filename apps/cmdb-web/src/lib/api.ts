/** 서버가 알려 준 오류. */
export class ApiError extends Error {
  readonly status: number
  readonly code: string
  /** 항목 코드별 문구. */
  readonly fieldErrors: Record<string, string>

  constructor(status: number, code: string, message: string, fieldErrors: Record<string, string> = {}) {
    super(message)
    this.status = status
    this.code = code
    this.fieldErrors = fieldErrors
  }
}

interface RequestOptions {
  method?: 'GET' | 'POST' | 'PUT' | 'DELETE'
  body?: unknown
  signal?: AbortSignal
}

const BASE = '/api/v1'
/** 새로 고침하면 사라지도록 메모리에만 둔다. 로그인은 HttpOnly 쿠키로 이어진다. */
let accessToken: string | null = null
let refreshing: Promise<boolean> | null = null
let onSessionEnd: () => void = () => {}

/** 세션이 끝났을 때 할 일을 정한다. */
export function setSessionEndHandler(handler: () => void) {
  onSessionEnd = handler
}

/** 끝난 세션의 액세스 토큰을 지운다. 남아 있으면 로그인 화면의 요청이 만료된 토큰으로 거부된다. */
export function forgetToken() {
  accessToken = null
}

async function toError(response: Response): Promise<ApiError> {
  const problem = await response.json().catch(() => null)
  if (!problem?.code) {
    return new ApiError(response.status, 'NETWORK', '서버에 연결하지 못했습니다. 잠시 후 다시 시도해 주세요.')
  }
  const errors: { field: string; message: string }[] = problem.errors ?? []
  return new ApiError(
    response.status,
    problem.code,
    problem.detail,
    Object.fromEntries(errors.map((error) => [error.field, error.message])),
  )
}

async function send(path: string, { method = 'GET', body, signal }: RequestOptions): Promise<Response> {
  const headers = new Headers({ 'X-Requested-With': 'cmdb-web' })
  if (accessToken) headers.set('Authorization', `Bearer ${accessToken}`)
  const isForm = body instanceof FormData
  if (body !== undefined && !isForm) headers.set('Content-Type', 'application/json')
  try {
    return await fetch(BASE + path, {
      method,
      headers,
      signal,
      body: body === undefined ? undefined : isForm ? body : JSON.stringify(body),
    })
  } catch (error) {
    if (signal?.aborted) throw error
    throw new ApiError(0, 'NETWORK', '서버에 연결하지 못했습니다. 잠시 후 다시 시도해 주세요.')
  }
}

async function requestToken(): Promise<boolean> {
  accessToken = null
  const response = await send('/auth/refresh', { method: 'POST' })
  if (response.status === 401 || response.status === 400) return false
  if (!response.ok) throw await toError(response)
  accessToken = (await response.json()).accessToken
  return true
}

/**
 * 쿠키로 액세스 토큰을 다시 받는다. 리프레시 토큰은 한 번만 쓸 수 있으므로 같은 탭에서는 한 번만 부르고,
 * 다른 탭과는 잠금으로 순서를 정한다.
 *
 * @returns 로그인이 이어지면 `true`
 */
export function refreshSession(): Promise<boolean> {
  refreshing ??= (
    navigator.locks ? navigator.locks.request('cmdb-refresh', requestToken) : requestToken()
  ).finally(() => {
    refreshing = null
  })
  return refreshing
}

async function request(path: string, options: RequestOptions): Promise<Response> {
  // 토큰을 다시 받는 중이면 토큰 없이 보내지 않도록 기다린다. 실패는 아래의 요청이 알린다.
  if (refreshing) await refreshing.catch(() => false)
  const usedToken = accessToken
  let response = await send(path, options)
  if (response.status === 401 && usedToken) {
    // 다른 요청이 이미 새 토큰을 받았으면 그것을 쓴다.
    if ((accessToken && accessToken !== usedToken) || (await refreshSession())) {
      response = await send(path, options)
    }
    if (response.status === 401) {
      accessToken = null
      onSessionEnd()
    }
  }
  if (!response.ok) throw await toError(response)
  return response
}

async function json<T>(path: string, options: RequestOptions = {}): Promise<T> {
  const response = await request(path, options)
  return response.status === 204 ? (undefined as T) : response.json()
}

/** 서버 API. 토큰을 붙이고, 만료되면 한 번 다시 받아 재시도하고, 실패하면 {@link ApiError}를 던진다. */
export const api = {
  get: <T>(path: string, signal?: AbortSignal) => json<T>(path, { signal }),
  post: <T>(path: string, body?: unknown) => json<T>(path, { method: 'POST', body }),
  put: <T>(path: string, body: unknown) => json<T>(path, { method: 'PUT', body }),
  delete: (path: string) => json<void>(path, { method: 'DELETE' }),

  /**
   * 로그인하고 액세스 토큰을 메모리에 둔다.
   *
   * @returns 2단계 인증이 남았으면 {@link completeLogin}에 넘길 토큰, 끝났으면 `null`
   */
  async login(loginId: string, password: string): Promise<string | null> {
    accessToken = null
    const response = await request('/auth/login', { method: 'POST', body: { loginId, password } })
    const result = await response.json()
    accessToken = result.accessToken
    return result.challenge
  },

  /** 2단계 인증의 코드로 로그인을 마친다. */
  async completeLogin(challenge: string, code: string) {
    accessToken = null
    const response = await request('/auth/two-factor', { method: 'POST', body: { challenge, code } })
    accessToken = (await response.json()).accessToken
  },

  /** 서버의 세션을 끊는다. 서버에 닿지 않아도 이 탭의 토큰은 지운다. */
  async logout() {
    accessToken = null
    await send('/auth/logout', { method: 'POST' }).catch(() => {})
  },

  /** 파일을 올린다. */
  upload<T>(file: File, path = '/files') {
    const form = new FormData()
    form.append('file', file)
    return json<T>(path, { method: 'POST', body: form })
  },

  /** 올린 파일을 받아 저장한다. */
  download: (fileId: string, name: string) => api.save(`/files/${fileId}/content`, name),

  /** 토큰이 필요한 주소의 내용을 파일로 저장한다. */
  async save(path: string, name: string) {
    const response = await request(path, {})
    const url = URL.createObjectURL(await response.blob())
    const link = Object.assign(document.createElement('a'), { href: url, download: name })
    link.click()
    setTimeout(() => URL.revokeObjectURL(url), 10_000)
  },
}
