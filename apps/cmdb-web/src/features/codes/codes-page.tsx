import { Pencil, Plus } from 'lucide-react'
import { Link, useSearchParams } from 'react-router'
import { EmptyState, ErrorState, Loading, PageHeader } from '@/components/feedback'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from '@/components/ui/table'
import { useAllObjects, useReorder } from '@/features/objects/hierarchy'
import { OrderButtons } from '@/features/objects/order-buttons'
import { nextOrder } from '@/lib/ordering'
import { usePermissions } from '@/lib/permissions'
import { useClasses } from '@/lib/queries'
import type { CiObject } from '@/lib/types'
import { cn } from '@/lib/utils'

/** 코드 그룹을 고르고 그 안의 코드를 관리하는 화면. */
export function CodesPage() {
  const classes = useClasses()
  const [params] = useSearchParams()
  const { canClass } = usePermissions()
  const groupClass = classes.data?.find((item) => item.definition.code === 'CodeGroup')?.definition
  const codeClass = classes.data?.find((item) => item.definition.code === 'Code')?.definition
  const readable = !!groupClass && !!codeClass && canClass(groupClass, 'READ') && canClass(codeClass, 'READ')
  const groups = useAllObjects('CodeGroup', { sort: 'name', enabled: readable })
  if (classes.isPending) return <Loading />
  if (classes.isError) return <ErrorState error={classes.error} onRetry={classes.refetch} />
  if (!readable) return <EmptyState title="권한이 없습니다">코드 그룹과 코드의 조회 권한이 필요합니다.</EmptyState>
  if (groups.isPending) return <Loading />
  if (groups.isError) return <ErrorState error={groups.error} onRetry={groups.refetch} />

  const selected = groups.data.find((group) => group.id === params.get('group')) ?? groups.data[0]
  return (
    <>
      <PageHeader title="공통 코드" description="속성의 자료형을 공통 코드로 정하면 여기 있는 코드 중에서 고르게 됩니다.">
        {canClass(groupClass, 'CREATE') && (
          <Button asChild variant="outline">
            <Link to="/objects/CodeGroup/new" state={{ returnTo: '/codes' }}>
              <Plus />
              그룹 만들기
            </Link>
          </Button>
        )}
      </PageHeader>
      {!selected ? (
        <EmptyState title="등록된 코드 그룹이 없습니다" />
      ) : (
        <div className="flex flex-col gap-5 lg:flex-row">
          <nav aria-label="코드 그룹" className="max-h-60 shrink-0 overflow-y-auto rounded-lg border bg-surface p-2 lg:max-h-none lg:w-60 lg:self-start">
            <ul>
              {groups.data.map((group) => (
                <li key={group.id}>
                  <Link
                    to={`/codes?group=${group.id}`}
                    aria-current={group.id === selected.id ? 'true' : undefined}
                    className={cn('block rounded-md px-2.5 py-1.5 hover:bg-accent', group.id === selected.id && 'bg-accent font-medium')}
                  >
                    {group.name}
                    <span className="block font-mono text-xs font-normal text-muted-foreground">{String(group.values.groupCode)}</span>
                  </Link>
                </li>
              ))}
            </ul>
          </nav>
          <CodeList key={selected.id} group={selected} can={(action) => canClass(codeClass, action)} />
        </div>
      )}
    </>
  )
}

function CodeList({ group, can }: { group: CiObject; can: (action: 'CREATE' | 'UPDATE') => boolean }) {
  const codes = useAllObjects('Code', { filter: `codeGroup:eq:${group.id}` })
  const reorder = useReorder()
  const returnTo = `/codes?group=${group.id}`
  if (codes.isError) return <ErrorState error={codes.error} onRetry={codes.refetch} />
  return (
    <section className="min-w-0 flex-1">
      <div className="mb-3 flex items-center justify-between gap-3">
        <h2 className="min-w-0 text-base font-semibold">
          <Link to={`/objects/CodeGroup/${group.id}`} className="hover:underline">
            {group.name}
          </Link>
        </h2>
        {can('CREATE') && codes.data && (
          <Button asChild>
            <Link
              to="/objects/Code/new"
              state={{
                values: {
                  codeGroup: { id: group.id, name: group.name, classCode: 'CodeGroup' },
                  sortOrder: nextOrder(codes.data),
                },
                returnTo,
              }}
            >
              <Plus />
              코드 만들기
            </Link>
          </Button>
        )}
      </div>
      {codes.isPending ? (
        <Loading rows={3} />
      ) : codes.data.length === 0 ? (
        <EmptyState title="이 그룹에 코드가 없습니다" />
      ) : (
        <Table>
          <TableHeader>
            <TableRow>
              <TableHead>코드명</TableHead>
              <TableHead>코드 값</TableHead>
              <TableHead>사용</TableHead>
              <TableHead>
                <span className="sr-only">순서와 수정</span>
              </TableHead>
            </TableRow>
          </TableHeader>
          <TableBody>
            {codes.data.map((code, index) => (
              <TableRow key={code.id}>
                <TableCell>
                  <Link to={`/objects/Code/${code.id}`} className="font-medium text-primary hover:underline">
                    {code.name}
                  </Link>
                </TableCell>
                <TableCell className="font-mono text-xs">{String(code.values.codeValue)}</TableCell>
                <TableCell>{code.values.enabled ? '예' : <Badge variant="outline">사용 안 함</Badge>}</TableCell>
                <TableCell>
                  {can('UPDATE') && (
                    <span className="flex justify-end">
                      <OrderButtons siblings={codes.data} index={index} reorder={reorder} />
                      <Button asChild variant="ghost" size="icon-sm" aria-label={`${code.name} 수정`}>
                        <Link to={`/objects/Code/${code.id}/edit`} state={{ returnTo }}>
                          <Pencil />
                        </Link>
                      </Button>
                    </span>
                  )}
                </TableCell>
              </TableRow>
            ))}
          </TableBody>
        </Table>
      )}
    </section>
  )
}
