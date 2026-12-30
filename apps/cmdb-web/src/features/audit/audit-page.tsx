import { keepPreviousData, useMutation, useQuery } from '@tanstack/react-query'
import { FileSpreadsheet } from 'lucide-react'
import { Link, useSearchParams } from 'react-router'
import { toast } from 'sonner'
import { EmptyState, ErrorState, Loading, PageHeader } from '@/components/feedback'
import { Pagination } from '@/components/pagination'
import { SearchInput } from '@/components/search-input'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select'
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from '@/components/ui/table'
import { api } from '@/lib/api'
import { AUDIT_EVENT_LABELS, formatDateTimeSeconds } from '@/lib/labels'
import { usePermissions } from '@/lib/permissions'
import { useClasses } from '@/lib/queries'
import type { AuditEntry, Page } from '@/lib/types'
import { changeParam, timeZone, todayStamp } from '@/lib/utils'
import { toAuditQuery } from './audit-query'

const ALL = 'ALL'

/** 감사 기록 조회. */
export function AuditPage() {
  const { can } = usePermissions()
  if (!can('audit', 'READ')) return <EmptyState title="권한이 없습니다">감사 기록 조회 권한이 필요합니다.</EmptyState>
  return <AuditList />
}

function AuditList() {
  const [params, setParams] = useSearchParams()
  const classes = useClasses().data ?? []
  const query = toAuditQuery(params)
  const logs = useQuery({
    queryKey: ['audit', query],
    queryFn: ({ signal }) => api.get<Page<AuditEntry>>(`/audit-logs?${query}`, signal),
    placeholderData: keepPreviousData,
    // 기록은 계속 쌓이므로 열 때마다 새로 받는다.
    staleTime: 0,
  })
  const exporting = useMutation({
    mutationFn: () => {
      const conditions = new URLSearchParams(query)
      conditions.delete('page')
      conditions.set('zone', timeZone())
      return api.save(`/audit-logs/excel?${conditions}`, `감사기록_${todayStamp()}.xlsx`)
    },
    onError: (error) => toast.error(error.message),
  })
  const change = (name: string, value: string) =>
    setParams(changeParam(name, value === ALL ? '' : value), { replace: name === 'keyword' })
  const target = (entry: AuditEntry) => {
    const type = classes.find((item) => item.definition.code === entry.targetType)?.definition
    const name = [type?.name, entry.targetName].filter(Boolean).join(' ')
    if (!entry.targetName || !type) return name || '-'
    return (
      <Link to={`/objects/${type.code}/${entry.targetId}`} className="text-primary hover:underline">
        {name}
      </Link>
    )
  }

  return (
    <>
      <PageHeader title="감사 기록" description="로그인, 권한, 데이터 변경을 남긴 기록입니다. 고치거나 지울 수 없습니다.">
        <Button variant="outline" disabled={exporting.isPending || !logs.data?.total} onClick={() => exporting.mutate()}>
          <FileSpreadsheet />
          엑셀로 내보내기
        </Button>
      </PageHeader>
      <div className="mb-3 flex flex-wrap items-end gap-2">
        <SearchInput value={params.get('keyword') ?? ''} onChange={(value) => change('keyword', value)} placeholder="사용자, 접속 주소, 대상 ID" />
        <Select value={params.get('event') ?? ALL} onValueChange={(value) => change('event', value)}>
          <SelectTrigger className="w-44" aria-label="사건">
            <SelectValue />
          </SelectTrigger>
          <SelectContent>
            <SelectItem value={ALL}>모든 사건</SelectItem>
            {Object.entries(AUDIT_EVENT_LABELS).map(([event, label]) => (
              <SelectItem key={event} value={event}>
                {label}
              </SelectItem>
            ))}
          </SelectContent>
        </Select>
        <Select value={params.get('success') ?? ALL} onValueChange={(value) => change('success', value)}>
          <SelectTrigger className="w-32" aria-label="결과">
            <SelectValue />
          </SelectTrigger>
          <SelectContent>
            <SelectItem value={ALL}>모든 결과</SelectItem>
            <SelectItem value="true">성공</SelectItem>
            <SelectItem value="false">실패</SelectItem>
          </SelectContent>
        </Select>
        {[
          { name: 'from', label: '시작일' },
          { name: 'to', label: '종료일' },
        ].map(({ name, label }) => (
          <div key={name} className="flex items-center gap-2">
            <Label htmlFor={`audit-${name}`} className="font-normal">
              {label}
            </Label>
            <Input id={`audit-${name}`} type="date" className="w-fit" value={params.get(name) ?? ''} onChange={(e) => change(name, e.target.value)} />
          </div>
        ))}
      </div>
      {logs.isPending ? (
        <Loading />
      ) : logs.isError ? (
        <ErrorState error={logs.error} onRetry={logs.refetch} />
      ) : logs.data.total === 0 ? (
        <EmptyState title="조건에 맞는 기록이 없습니다" />
      ) : (
        <>
          <Table className="min-w-[52rem]">
            <TableHeader>
              <TableRow>
                <TableHead>때</TableHead>
                <TableHead>사건</TableHead>
                <TableHead>사용자</TableHead>
                <TableHead>대상</TableHead>
                <TableHead>내용</TableHead>
                <TableHead>접속 주소</TableHead>
              </TableRow>
            </TableHeader>
            <TableBody>
              {logs.data.items.map((entry) => (
                <TableRow key={entry.id}>
                  <TableCell className="whitespace-nowrap tabular-nums">{formatDateTimeSeconds(entry.occurredAt)}</TableCell>
                  <TableCell className="whitespace-nowrap">
                    {AUDIT_EVENT_LABELS[entry.eventType] ?? entry.eventType}
                    {!entry.success && (
                      <Badge variant="warning" className="ml-2">
                        실패
                      </Badge>
                    )}
                  </TableCell>
                  <TableCell>{entry.actorName ?? '-'}</TableCell>
                  <TableCell>{target(entry)}</TableCell>
                  <TableCell className="text-muted-foreground">{entry.detail}</TableCell>
                  <TableCell className="tabular-nums">{entry.clientIp}</TableCell>
                </TableRow>
              ))}
            </TableBody>
          </Table>
          <Pagination page={logs.data} onChange={(page) => change('page', String(page))} />
        </>
      )}
    </>
  )
}
