import { useQuery } from '@tanstack/react-query'
import { type FormEvent, useState } from 'react'
import { Link } from 'react-router'
import { FieldMessage } from '@/components/feedback'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { ApiError, api } from '@/lib/api'
import { AuthLayout } from './auth-layout'

/** 로그인 화면. 2단계 인증을 켠 사용자에게는 이어서 코드를 묻는다. */
export function LoginPage({ notice, onLogin }: { notice?: string; onLogin: () => void }) {
  const [challenge, setChallenge] = useState<string | null>(null)
  const [expired, setExpired] = useState<string>()
  if (challenge) {
    return (
      <CodeForm
        challenge={challenge}
        onLogin={onLogin}
        onBack={(message) => {
          setExpired(message)
          setChallenge(null)
        }}
      />
    )
  }
  return (
    <CredentialForm
      notice={notice}
      initialError={expired}
      onVerified={(next) => {
        if (next) setChallenge(next)
        else onLogin()
      }}
    />
  )
}

function CredentialForm({ notice, initialError, onVerified }: { notice?: string; initialError?: string; onVerified: (challenge: string | null) => void }) {
  const options = useQuery({ queryKey: ['auth-options'], queryFn: () => api.get<{ passwordReset: boolean }>('/auth/options'), staleTime: Infinity })
  const [loginId, setLoginId] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState(initialError)
  const [pending, setPending] = useState(false)

  const submit = async (event: FormEvent) => {
    event.preventDefault()
    setPending(true)
    setError(undefined)
    try {
      onVerified(await api.login(loginId, password))
    } catch (e) {
      setError((e as Error).message)
      setPassword('')
      setPending(false)
    }
  }

  return (
    <AuthLayout title="CMDB 로그인" description={notice ?? '발급받은 계정으로 로그인하세요.'}>
      <form onSubmit={submit} className="space-y-4">
        <div className="space-y-1.5">
          <Label htmlFor="loginId">로그인 ID</Label>
          <Input id="loginId" autoComplete="username" autoCapitalize="none" autoFocus required value={loginId} onChange={(e) => setLoginId(e.target.value)} />
        </div>
        <div className="space-y-1.5">
          <Label htmlFor="password">비밀번호</Label>
          <Input id="password" type="password" autoComplete="current-password" required value={password} onChange={(e) => setPassword(e.target.value)} />
        </div>
        <FieldMessage>{error}</FieldMessage>
        <Button type="submit" className="w-full" disabled={pending}>
          로그인
        </Button>
        {options.data?.passwordReset && (
          <p className="text-center">
            <Link to="/password-reset" className="text-primary hover:underline">
              비밀번호를 잊었습니다
            </Link>
          </p>
        )}
      </form>
    </AuthLayout>
  )
}

function CodeForm({ challenge, onLogin, onBack }: { challenge: string; onLogin: () => void; onBack: (message?: string) => void }) {
  const [code, setCode] = useState('')
  const [error, setError] = useState<string>()
  const [pending, setPending] = useState(false)

  const submit = async (event: FormEvent) => {
    event.preventDefault()
    setPending(true)
    setError(undefined)
    try {
      await api.completeLogin(challenge, code)
      onLogin()
    } catch (e) {
      if (e instanceof ApiError && e.code === 'LOGIN_EXPIRED') return onBack(e.message)
      setError((e as Error).message)
      setCode('')
      setPending(false)
    }
  }

  return (
    <AuthLayout title="2단계 인증" description="인증 앱에 나온 6자리 코드를 넣으세요. 휴대전화가 없으면 복구 코드를 넣어도 됩니다.">
      <form onSubmit={submit} className="space-y-4">
        <div className="space-y-1.5">
          <Label htmlFor="code">인증 코드</Label>
          <Input id="code" autoComplete="one-time-code" autoCapitalize="none" autoFocus required maxLength={50} value={code} onChange={(e) => setCode(e.target.value)} />
        </div>
        <FieldMessage>{error}</FieldMessage>
        <Button type="submit" className="w-full" disabled={pending}>
          확인
        </Button>
        <Button variant="ghost" className="w-full" onClick={() => onBack()}>
          처음부터 다시 로그인
        </Button>
      </form>
    </AuthLayout>
  )
}
