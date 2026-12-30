import { QRCodeSVG } from 'qrcode.react'
import { type FormEvent, useState } from 'react'
import { FieldMessage } from '@/components/feedback'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { ApiError, api } from '@/lib/api'

interface Setup {
  secret: string
  uri: string
}

const messageOf = (error: unknown, field: string) => (error instanceof ApiError && error.fieldErrors[field]) || (error as Error).message

/** 2단계 인증을 켜는 세 단계: 비밀번호 확인, 인증 앱에 등록, 복구 코드 보관. */
export function TwoFactorSetup({ onDone }: { onDone: () => void }) {
  const [setup, setSetup] = useState<Setup>()
  const [codes, setCodes] = useState<string[]>()
  const [input, setInput] = useState('')
  const [error, setError] = useState<string>()
  const [pending, setPending] = useState(false)

  if (codes) return <RecoveryCodes codes={codes} onDone={onDone} />

  const submit = async (event: FormEvent) => {
    event.preventDefault()
    setPending(true)
    setError(undefined)
    try {
      if (setup) {
        setCodes((await api.post<{ recoveryCodes: string[] }>('/me/two-factor/confirm', { code: input })).recoveryCodes)
      } else {
        setSetup(await api.post<Setup>('/me/two-factor', { password: input }))
      }
    } catch (e) {
      setError(messageOf(e, setup ? 'code' : 'currentPassword'))
    } finally {
      setInput('')
      setPending(false)
    }
  }

  return (
    <form onSubmit={submit} className="space-y-4">
      {setup && (
        <>
          <p>휴대전화의 인증 앱(Google Authenticator, Microsoft Authenticator 등)으로 QR 코드를 찍으세요.</p>
          <div className="w-fit rounded-lg border bg-white p-3">
            <QRCodeSVG value={setup.uri} size={176} title="인증 앱에 등록할 QR 코드" />
          </div>
          <p className="text-muted-foreground">
            찍을 수 없으면 이 키를 직접 넣으세요:
            <code className="mt-1 block font-mono text-foreground" data-testid="secret">
              {setup.secret.replace(/(.{4})(?=.)/g, '$1 ')}
            </code>
          </p>
        </>
      )}
      <div className="space-y-1.5">
        <Label htmlFor="two-factor-input">{setup ? '앱에 나온 6자리 코드' : '지금 비밀번호'}</Label>
        <Input
          key={setup ? 'code' : 'password'}
          id="two-factor-input"
          type={setup ? 'text' : 'password'}
          inputMode={setup ? 'numeric' : undefined}
          autoComplete={setup ? 'one-time-code' : 'current-password'}
          autoFocus
          required
          aria-invalid={!!error}
          value={input}
          onChange={(event) => setInput(event.target.value)}
        />
        <FieldMessage>{error}</FieldMessage>
      </div>
      <Button type="submit" disabled={pending}>
        {setup ? '확인하고 켜기' : '다음'}
      </Button>
    </form>
  )
}

function RecoveryCodes({ codes, onDone }: { codes: string[]; onDone: () => void }) {
  const save = () => {
    const url = URL.createObjectURL(new Blob([codes.join('\r\n')], { type: 'text/plain' }))
    Object.assign(document.createElement('a'), { href: url, download: 'cmdb-복구코드.txt' }).click()
    setTimeout(() => URL.revokeObjectURL(url), 10_000)
  }
  return (
    <div className="space-y-4">
      <p className="font-medium">2단계 인증을 켰습니다. 복구 코드를 안전한 곳에 보관하세요.</p>
      <p className="text-muted-foreground">휴대전화를 잃어버렸을 때 코드마다 한 번씩 쓸 수 있습니다. 이 화면을 벗어나면 다시 볼 수 없습니다.</p>
      <ul aria-label="복구 코드" className="grid gap-x-6 gap-y-1.5 rounded-lg border bg-surface p-4 font-mono sm:grid-cols-2">
        {codes.map((code) => (
          <li key={code}>{code}</li>
        ))}
      </ul>
      <div className="flex gap-2">
        <Button variant="outline" onClick={save}>
          파일로 저장
        </Button>
        <Button onClick={onDone}>보관했습니다</Button>
      </div>
    </div>
  )
}
