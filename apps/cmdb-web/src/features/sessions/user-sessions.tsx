import { EmptyState, ErrorState, Loading } from '@/components/feedback'
import { useOwnSessions, useRevokeSession, useSessions } from './session-queries'
import { SessionTable } from './session-table'

/** 사용자 한 명의 세션. */
export function UserSessions({ userId }: { userId: string }) {
  const sessions = useSessions(new URLSearchParams({ userId, size: '100' }).toString())
  const currentId = useOwnSessions().data?.currentId
  const revoke = useRevokeSession()
  if (sessions.isPending) return <Loading rows={2} />
  if (sessions.isError) return <ErrorState error={sessions.error} onRetry={sessions.refetch} />
  if (sessions.data.total === 0) return <EmptyState title="접속 중인 세션이 없습니다" />
  return <SessionTable sessions={sessions.data.items} currentId={currentId} onRevoke={revoke} />
}
