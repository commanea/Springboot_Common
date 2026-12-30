import { useSearchParams } from 'react-router'
import { EmptyState, ErrorState, Loading, PageHeader } from '@/components/feedback'
import { Pagination } from '@/components/pagination'
import { SearchInput } from '@/components/search-input'
import { usePermissions } from '@/lib/permissions'
import { changeParam } from '@/lib/utils'
import { SessionTable } from './session-table'
import { useOwnSessions, useRevokeSession, useSessions } from './session-queries'

/** 모든 사용자의 접속 중인 세션. */
export function SessionsPage() {
  const { can } = usePermissions()
  if (!can('security', 'READ')) return <EmptyState title="권한이 없습니다">보안 조회 권한이 필요합니다.</EmptyState>
  return <Sessions />
}

function Sessions() {
  const [params, setParams] = useSearchParams()
  const sessions = useSessions(params.toString())
  const currentId = useOwnSessions().data?.currentId
  const revoke = useRevokeSession()
  return (
    <>
      <PageHeader title="접속 세션" description="지금 로그인해 있는 브라우저입니다. 끊으면 바로 로그아웃됩니다." />
      <div className="mb-3">
        <SearchInput
          value={params.get('keyword') ?? ''}
          onChange={(value) => setParams(changeParam(params, 'keyword', value), { replace: true })}
          placeholder="사용자 이름이나 접속 주소"
        />
      </div>
      {sessions.isPending ? (
        <Loading />
      ) : sessions.isError ? (
        <ErrorState error={sessions.error} onRetry={sessions.refetch} />
      ) : sessions.data.total === 0 ? (
        <EmptyState title="찾은 세션이 없습니다" />
      ) : (
        <>
          <SessionTable showUser sessions={sessions.data.items} currentId={currentId} onRevoke={revoke} />
          <Pagination page={sessions.data} onChange={(page) => setParams(changeParam(params, 'page', String(page)))} />
        </>
      )}
    </>
  )
}
