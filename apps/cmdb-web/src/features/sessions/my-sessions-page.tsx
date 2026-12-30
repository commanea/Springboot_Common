import { useQueryClient } from '@tanstack/react-query'
import { ConfirmDialog, ErrorState, Loading, PageHeader } from '@/components/feedback'
import { Button } from '@/components/ui/button'
import { api } from '@/lib/api'
import { keys } from '@/lib/queries'
import { SessionTable } from './session-table'
import { useOwnSessions } from './session-queries'

/** 자기가 로그인한 브라우저를 보고 끊는 화면. */
export function MySessionsPage() {
  const queryClient = useQueryClient()
  const sessions = useOwnSessions()
  const refresh = () => queryClient.invalidateQueries({ queryKey: keys.sessions })
  if (sessions.isPending) return <Loading />
  if (sessions.isError) return <ErrorState error={sessions.error} onRetry={sessions.refetch} />
  const { currentId, items } = sessions.data
  return (
    <>
      <PageHeader title="내 접속" description="내 계정으로 로그인한 브라우저입니다. 모르는 접속이 있으면 끊고 비밀번호를 바꾸세요.">
        {items.length > 1 && (
          <ConfirmDialog
            trigger={<Button variant="outline">다른 접속 모두 끊기</Button>}
            title="다른 접속을 모두 끊을까요?"
            description="지금 쓰는 브라우저만 남고 나머지는 로그아웃됩니다."
            actionLabel="모두 끊기"
            destructive
            onConfirm={async () => {
              await api.delete('/me/sessions')
              await refresh()
            }}
          />
        )}
      </PageHeader>
      <SessionTable
        sessions={items}
        currentId={currentId}
        onRevoke={async (session) => {
          await api.delete(`/me/sessions/${session.id}`)
          await refresh()
        }}
      />
    </>
  )
}
