import { type FormEvent, useState } from 'react'
import { FieldMessage } from '@/components/feedback'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { api } from '@/lib/api'
import { AuthLayout } from './auth-layout'

/** 로그인 화면. */
export function LoginPage({ notice, onLogin }: { notice?: string; onLogin: () => void }) {
  const [loginId, setLoginId] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState<string>()
  const [pending, setPending] = useState(false)

  const submit = async (event: FormEvent) => {
    event.preventDefault()
    setPending(true)
    setError(undefined)
    try {
      await api.login(loginId, password)
      onLogin()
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
      </form>
    </AuthLayout>
  )
}
