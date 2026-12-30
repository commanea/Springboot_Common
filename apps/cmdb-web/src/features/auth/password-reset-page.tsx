import { type FormEvent, useEffect, useState } from 'react'
import { Link, useLocation, useNavigate } from 'react-router'
import { FieldMessage } from '@/components/feedback'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { ApiError, api } from '@/lib/api'
import { AuthLayout } from './auth-layout'

const LoginLink = () => (
  <p className="mt-4 text-center">
    <Link to="/" className="text-primary hover:underline">
      로그인으로 돌아가기
    </Link>
  </p>
)

/** 비밀번호를 잊었을 때의 화면. 메일의 링크로 열면 새 비밀번호를 정하고, 그냥 열면 메일을 요청한다. */
export function PasswordResetPage({ onChanged }: { onChanged: () => void }) {
  const { hash, state } = useLocation()
  const navigate = useNavigate()
  const linked = new URLSearchParams(hash.slice(1)).get('token')
  const token: string | undefined = linked ?? state?.token
  // 토큰이 주소와 방문 기록에 남지 않게 옮긴다.
  useEffect(() => {
    if (linked) navigate('/password-reset', { replace: true, state: { token: linked } })
  }, [linked, navigate])
  if (!token) return <RequestForm />
  return <NewPasswordForm token={token} onChanged={onChanged} onRetry={() => navigate('/password-reset', { replace: true })} />
}

function RequestForm() {
  const [loginId, setLoginId] = useState('')
  const [sent, setSent] = useState(false)
  const [error, setError] = useState<string>()
  const [pending, setPending] = useState(false)

  const submit = async (event: FormEvent) => {
    event.preventDefault()
    setPending(true)
    setError(undefined)
    try {
      await api.post('/auth/password-reset', { loginId })
      setSent(true)
    } catch (e) {
      setError((e as Error).message)
      setPending(false)
    }
  }

  if (sent) {
    return (
      <AuthLayout title="메일을 확인해 주세요" description="계정에 이메일이 등록되어 있으면 재설정 주소를 보냈습니다. 30분 안에 열어 주세요.">
        <p className="text-muted-foreground">메일이 오지 않으면 스팸함을 확인하고, 그래도 없으면 관리자에게 임시 비밀번호를 요청하세요.</p>
        <LoginLink />
      </AuthLayout>
    )
  }
  return (
    <AuthLayout title="비밀번호 재설정" description="로그인 ID를 넣으면 등록된 이메일로 재설정 주소를 보냅니다.">
      <form onSubmit={submit} className="space-y-4">
        <div className="space-y-1.5">
          <Label htmlFor="loginId">로그인 ID</Label>
          <Input id="loginId" autoComplete="username" autoCapitalize="none" autoFocus required value={loginId} onChange={(e) => setLoginId(e.target.value)} />
        </div>
        <FieldMessage>{error}</FieldMessage>
        <Button type="submit" className="w-full" disabled={pending}>
          메일 보내기
        </Button>
      </form>
      <LoginLink />
    </AuthLayout>
  )
}

function NewPasswordForm({ token, onChanged, onRetry }: { token: string; onChanged: () => void; onRetry: () => void }) {
  const [password, setPassword] = useState('')
  const [confirm, setConfirm] = useState('')
  const [errors, setErrors] = useState<{ password?: string; confirm?: string; token?: string }>({})
  const [pending, setPending] = useState(false)

  const submit = async (event: FormEvent) => {
    event.preventDefault()
    if (password !== confirm) return setErrors({ confirm: '새 비밀번호와 다릅니다.' })
    setPending(true)
    try {
      await api.post('/auth/password-reset/confirm', { token, newPassword: password })
      onChanged()
    } catch (e) {
      const message = e instanceof ApiError ? e.fieldErrors.newPassword : undefined
      setErrors(message ? { password: message } : { token: (e as Error).message })
      setPending(false)
    }
  }

  return (
    <AuthLayout title="새 비밀번호" description="10자 이상으로, 대문자, 소문자, 숫자, 특수문자 중 3종류를 씁니다.">
      <form onSubmit={submit} className="space-y-4">
        <div className="space-y-1.5">
          <Label htmlFor="newPassword">새 비밀번호</Label>
          <Input id="newPassword" type="password" autoComplete="new-password" autoFocus required aria-invalid={!!errors.password} value={password} onChange={(e) => setPassword(e.target.value)} />
          <FieldMessage>{errors.password}</FieldMessage>
        </div>
        <div className="space-y-1.5">
          <Label htmlFor="confirm">새 비밀번호 확인</Label>
          <Input id="confirm" type="password" autoComplete="new-password" required aria-invalid={!!errors.confirm} value={confirm} onChange={(e) => setConfirm(e.target.value)} />
          <FieldMessage>{errors.confirm}</FieldMessage>
        </div>
        <FieldMessage>{errors.token}</FieldMessage>
        <Button type="submit" className="w-full" disabled={pending}>
          비밀번호 바꾸기
        </Button>
        {errors.token && (
          <Button variant="outline" className="w-full" onClick={onRetry}>
            메일 다시 요청
          </Button>
        )}
      </form>
    </AuthLayout>
  )
}
