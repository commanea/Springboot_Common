import { useQuery, useQueryClient } from '@tanstack/react-query'
import { type FormEvent, useState } from 'react'
import { toast } from 'sonner'
import { EmptyState, ErrorState, FieldMessage, Loading, PageHeader } from '@/components/feedback'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { ApiError, api } from '@/lib/api'
import { keys } from '@/lib/queries'
import type { TwoFactorStatus } from '@/lib/types'
import { TwoFactorSetup } from './two-factor-setup'

/** 본인의 2단계 인증을 켜고 끄는 화면. */
export function TwoFactorPage() {
  const queryClient = useQueryClient()
  const status = useQuery({ queryKey: keys.twoFactor, queryFn: () => api.get<TwoFactorStatus>('/me/two-factor') })
  const refresh = () => queryClient.invalidateQueries({ queryKey: keys.twoFactor })
  if (status.isPending) return <Loading rows={2} />
  if (status.isError) return <ErrorState error={status.error} onRetry={status.refetch} />
  const { available, enabled, required, recoveryCodesLeft } = status.data
  return (
    <>
      <PageHeader title="2단계 인증" description="비밀번호가 새어 나가도 휴대전화가 없으면 로그인할 수 없게 합니다." />
      {!available && !enabled ? (
        <EmptyState title="이 서버에서는 쓸 수 없습니다">서버 관리자가 암호화 키를 설정해야 합니다.</EmptyState>
      ) : (
        <div className="max-w-xl rounded-lg border bg-surface p-5">
          {enabled ? (
            <>
              <p className="font-medium">켜져 있습니다. 남은 복구 코드는 {recoveryCodesLeft}개입니다.</p>
              <p className="mt-1.5 mb-5 text-muted-foreground">
                휴대전화를 바꾸거나 복구 코드를 새로 받으려면 끈 뒤 다시 켜세요.{required && ' 끄면 다시 켤 때까지 다른 기능을 쓸 수 없습니다.'}
              </p>
              <DisableForm
                onDisabled={async () => {
                  toast.success('2단계 인증을 껐습니다.')
                  await Promise.all([refresh(), queryClient.invalidateQueries({ queryKey: keys.me })])
                }}
              />
            </>
          ) : (
            <TwoFactorSetup onDone={refresh} />
          )}
        </div>
      )}
    </>
  )
}

function DisableForm({ onDisabled }: { onDisabled: () => Promise<unknown> }) {
  const [password, setPassword] = useState('')
  const [code, setCode] = useState('')
  const [errors, setErrors] = useState<Record<string, string>>({})
  const [pending, setPending] = useState(false)

  const submit = async (event: FormEvent) => {
    event.preventDefault()
    setPending(true)
    try {
      await api.post('/me/two-factor/disable', { password, code })
      await onDisabled()
    } catch (e) {
      const fieldErrors = e instanceof ApiError ? e.fieldErrors : {}
      setErrors(Object.keys(fieldErrors).length ? fieldErrors : { code: (e as Error).message })
      setPending(false)
    }
  }

  return (
    <form onSubmit={submit} className="space-y-4">
      <div className="space-y-1.5">
        <Label htmlFor="disable-password">지금 비밀번호</Label>
        <Input id="disable-password" type="password" autoComplete="current-password" required aria-invalid={!!errors.currentPassword} value={password} onChange={(e) => setPassword(e.target.value)} />
        <FieldMessage>{errors.currentPassword}</FieldMessage>
      </div>
      <div className="space-y-1.5">
        <Label htmlFor="disable-code">인증 코드나 복구 코드</Label>
        <Input id="disable-code" autoComplete="one-time-code" required maxLength={50} aria-invalid={!!errors.code} value={code} onChange={(e) => setCode(e.target.value)} />
        <FieldMessage>{errors.code}</FieldMessage>
      </div>
      <Button type="submit" variant="outline" className="text-destructive" disabled={pending}>
        2단계 인증 끄기
      </Button>
    </form>
  )
}
