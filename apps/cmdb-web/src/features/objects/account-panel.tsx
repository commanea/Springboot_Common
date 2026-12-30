import { useQuery, useQueryClient } from '@tanstack/react-query'
import { ConfirmDialog, ErrorState, Loading } from '@/components/feedback'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { UserSessions } from '@/features/sessions/user-sessions'
import { api } from '@/lib/api'
import { formatDateTime } from '@/lib/labels'
import { usePermissions } from '@/lib/permissions'
import type { AccountStatus } from '@/lib/types'

/** 사용자의 로그인 상태와 접속 중인 세션. */
export function AccountPanel({ userId, name }: { userId: string; name: string }) {
  const { can } = usePermissions()
  const queryClient = useQueryClient()
  const queryKey = ['account', userId]
  const account = useQuery({ queryKey, queryFn: () => api.get<AccountStatus>(`/users/${userId}/account`) })
  if (account.isPending) return <Loading rows={3} />
  if (account.isError) return <ErrorState error={account.error} onRetry={account.refetch} />
  const { passwordIssued, mustChangePassword, lockedUntil, lastLoginAt, twoFactorEnabled, dormant } = account.data
  const password = passwordIssued ? (mustChangePassword ? '임시 비밀번호를 아직 바꾸지 않음' : '사용 중') : '발급하지 않음'
  const rows = [
    { label: '비밀번호', value: password },
    { label: '마지막 로그인', value: lastLoginAt ? formatDateTime(lastLoginAt) : '없음' },
    {
      label: '잠금',
      value: lockedUntil ? (
        <span className="flex flex-wrap items-center gap-3">
          <Badge variant="warning">잠김</Badge>
          {formatDateTime(lockedUntil)}에 풀림
          {can('security', 'UPDATE') && (
            <ConfirmDialog
              trigger={
                <Button variant="outline" size="sm">
                  잠금 풀기
                </Button>
              }
              title={`${name}의 잠금을 풀까요?`}
              description="바로 다시 로그인할 수 있게 됩니다. 비밀번호는 바뀌지 않습니다."
              actionLabel="잠금 풀기"
              onConfirm={async () => {
                await api.post(`/users/${userId}/unlock`)
                await queryClient.invalidateQueries({ queryKey })
              }}
            />
          )}
        </span>
      ) : (
        '없음'
      ),
    },
    ...(dormant ? [{ label: '휴면', value: <Badge variant="warning">오래 로그인하지 않아 멈춤. 임시 비밀번호를 발급하면 풀립니다.</Badge> }] : []),
    {
      label: '2단계 인증',
      value: twoFactorEnabled ? (
        <span className="flex flex-wrap items-center gap-3">
          켜짐
          {can('security', 'UPDATE') && (
            <ConfirmDialog
              trigger={
                <Button variant="outline" size="sm">
                  2단계 인증 풀기
                </Button>
              }
              title={`${name}의 2단계 인증을 풀까요?`}
              description="휴대전화와 복구 코드를 모두 잃어버렸을 때만 풉니다. 먼저 본인이 맞는지 확인하세요."
              actionLabel="풀기"
              destructive
              onConfirm={async () => {
                await api.delete(`/users/${userId}/two-factor`)
                await queryClient.invalidateQueries({ queryKey })
              }}
            />
          )}
        </span>
      ) : (
        '꺼짐'
      ),
    },
  ]
  return (
    <div className="space-y-6">
      <dl className="divide-y rounded-lg border bg-surface">
        {rows.map(({ label, value }) => (
          <div key={label} className="grid gap-1 px-5 py-3 sm:grid-cols-[10rem_1fr] sm:gap-4">
            <dt className="text-muted-foreground">{label}</dt>
            <dd>{value}</dd>
          </div>
        ))}
      </dl>
      <section>
        <h2 className="mb-3 text-base font-semibold">접속 중인 세션</h2>
        <UserSessions userId={userId} />
      </section>
    </div>
  )
}
