import { type FormEvent, useState } from 'react'
import { FieldMessage } from '@/components/feedback'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { ApiError, api } from '@/lib/api'

const FIELDS = [
  { name: 'currentPassword', label: '지금 비밀번호', autoComplete: 'current-password' },
  { name: 'newPassword', label: '새 비밀번호', autoComplete: 'new-password' },
  { name: 'confirm', label: '새 비밀번호 확인', autoComplete: 'new-password' },
] as const

type Values = Record<(typeof FIELDS)[number]['name'], string>

/** 비밀번호 변경 양식. 바꾸면 모든 곳에서 로그아웃된다. */
export function PasswordForm({ onChanged }: { onChanged: () => void }) {
  const [values, setValues] = useState<Values>({ currentPassword: '', newPassword: '', confirm: '' })
  const [errors, setErrors] = useState<Record<string, string>>({})
  const [pending, setPending] = useState(false)

  const submit = async (event: FormEvent) => {
    event.preventDefault()
    if (values.newPassword !== values.confirm) {
      setErrors({ confirm: '새 비밀번호와 다릅니다.' })
      return
    }
    setPending(true)
    try {
      await api.post('/me/password', { currentPassword: values.currentPassword, newPassword: values.newPassword })
      onChanged()
    } catch (e) {
      const fieldErrors = e instanceof ApiError ? e.fieldErrors : {}
      setErrors(Object.keys(fieldErrors).length ? fieldErrors : { confirm: (e as Error).message })
      setPending(false)
    }
  }

  return (
    <form onSubmit={submit} className="space-y-4">
      {FIELDS.map(({ name, label, autoComplete }) => (
        <div key={name} className="space-y-1.5">
          <Label htmlFor={name}>{label}</Label>
          <Input
            id={name}
            type="password"
            required
            autoComplete={autoComplete}
            aria-invalid={!!errors[name]}
            aria-describedby={`${name}-message`}
            value={values[name]}
            onChange={(e) => setValues({ ...values, [name]: e.target.value })}
          />
          <FieldMessage id={`${name}-message`}>{errors[name]}</FieldMessage>
        </div>
      ))}
      <p className="text-xs text-muted-foreground">
        10자 이상으로, 대문자, 소문자, 숫자, 특수문자 중 3종류를 씁니다. 바꾸면 모든 기기에서 다시 로그인해야 합니다.
      </p>
      <Button type="submit" className="w-full" disabled={pending}>
        비밀번호 바꾸기
      </Button>
    </form>
  )
}
