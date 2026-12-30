import { Link } from 'react-router'
import { ConfirmDialog } from '@/components/feedback'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from '@/components/ui/table'
import { formatDateTime } from '@/lib/labels'
import type { LoginSession } from '@/lib/types'
import { describeUserAgent } from '@/lib/user-agent'

interface SessionTableProps {
  sessions: LoginSession[]
  /** 지금 쓰는 세션. 끊기 버튼 대신 표시만 한다. */
  currentId?: string
  showUser?: boolean
  /** 없으면 끊기 버튼을 숨긴다. */
  onRevoke?: (session: LoginSession) => Promise<unknown>
}

/** 접속 중인 세션의 표. */
export function SessionTable({ sessions, currentId, showUser, onRevoke }: SessionTableProps) {
  return (
    <Table>
      <TableHeader>
        <TableRow>
          {showUser && <TableHead>사용자</TableHead>}
          <TableHead>브라우저</TableHead>
          <TableHead>접속 주소</TableHead>
          <TableHead>로그인한 때</TableHead>
          <TableHead>마지막 사용</TableHead>
          <TableHead>
            <span className="sr-only">끊기</span>
          </TableHead>
        </TableRow>
      </TableHeader>
      <TableBody>
        {sessions.map((session) => (
          <TableRow key={session.id}>
            {showUser && (
              <TableCell>
                <Link to={`/objects/User/${session.userId}`} className="font-medium text-primary hover:underline">
                  {session.userName}
                </Link>
              </TableCell>
            )}
            <TableCell title={session.userAgent ?? undefined}>{describeUserAgent(session.userAgent)}</TableCell>
            <TableCell className="tabular-nums">{session.clientIp}</TableCell>
            <TableCell className="whitespace-nowrap">{formatDateTime(session.createdAt)}</TableCell>
            <TableCell className="whitespace-nowrap">{formatDateTime(session.lastUsedAt)}</TableCell>
            <TableCell className="text-right">
              {session.id === currentId ? (
                <Badge variant="secondary">지금 쓰는 세션</Badge>
              ) : (
                onRevoke && (
                  <ConfirmDialog
                    trigger={
                      <Button variant="outline" size="sm">
                        끊기
                      </Button>
                    }
                    title={`${session.userName}의 세션을 끊을까요?`}
                    description="그 브라우저에서 바로 로그아웃됩니다. 저장하지 않은 입력은 사라질 수 있습니다."
                    actionLabel="끊기"
                    destructive
                    onConfirm={() => onRevoke(session)}
                  />
                )
              )}
            </TableCell>
          </TableRow>
        ))}
      </TableBody>
    </Table>
  )
}
