import { keepPreviousData, useQuery, useQueryClient } from '@tanstack/react-query'
import { Undo2 } from 'lucide-react'
import { Link, useNavigate, useParams, useSearchParams } from 'react-router'
import { toast } from 'sonner'
import { ConfirmDialog, EmptyState, ErrorState, Loading, PageHeader } from '@/components/feedback'
import { Pagination } from '@/components/pagination'
import { Button } from '@/components/ui/button'
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from '@/components/ui/table'
import { api } from '@/lib/api'
import { formatDateTime } from '@/lib/labels'
import { usePermissions } from '@/lib/permissions'
import { keys, useClasses } from '@/lib/queries'
import type { CiClass, CiObject, DeletedObject, Page } from '@/lib/types'
import { changeParam } from '@/lib/utils'

/** 삭제한 객체를 찾아 되살리는 화면. */
export function DeletedPage() {
  const { classCode = '' } = useParams()
  const classes = useClasses()
  if (classes.isPending) return <Loading />
  if (classes.isError) return <ErrorState error={classes.error} onRetry={classes.refetch} />
  const ciClass = classes.data.find((item) => item.definition.code === classCode)
  if (!ciClass) return <EmptyState title="볼 수 없는 개체유형입니다">개체유형이 없거나 조회 권한이 없습니다.</EmptyState>
  return <DeletedList classes={classes.data} ciClass={ciClass} />
}

function DeletedList({ classes, ciClass: { definition } }: { classes: CiClass[]; ciClass: CiClass }) {
  const [params, setParams] = useSearchParams()
  const { canClass } = usePermissions()
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const page = params.get('page') ?? '0'
  const deleted = useQuery({
    queryKey: [...keys.objects, definition.code, 'deleted', page],
    queryFn: ({ signal }) => api.get<Page<DeletedObject>>(`/classes/${definition.code}/deleted?page=${page}`, signal),
    placeholderData: keepPreviousData,
  })
  const definitionOf = (code: string) => classes.find((item) => item.definition.code === code)?.definition
  const restore = async (item: DeletedObject) => {
    const { object, lostFiles } = await api.post<{ object: CiObject; lostFiles: number }>(`/objects/${item.id}/restore`)
    await queryClient.invalidateQueries({ queryKey: keys.objects })
    if (lostFiles > 0) toast.warning(`되살렸습니다. 보관 기간이 지난 첨부 ${lostFiles}개는 돌아오지 않았습니다.`)
    else toast.success('되살렸습니다.')
    navigate(`/objects/${object.classCode}/${object.id}`)
  }

  return (
    <>
      <PageHeader title={`삭제한 ${definition.name}`} description="되살리면 값과 변경 이력이 돌아옵니다. 첨부는 삭제한 뒤 30일까지 돌아옵니다.">
        <Button variant="outline" asChild>
          <Link to={`/objects/${definition.code}`}>목록</Link>
        </Button>
      </PageHeader>
      {deleted.isPending ? (
        <Loading />
      ) : deleted.isError ? (
        <ErrorState error={deleted.error} onRetry={deleted.refetch} />
      ) : deleted.data.total === 0 ? (
        <EmptyState title="삭제한 항목이 없습니다" />
      ) : (
        <>
          <Table>
            <TableHeader>
              <TableRow>
                <TableHead>이름</TableHead>
                <TableHead>개체유형</TableHead>
                <TableHead>삭제한 때</TableHead>
                <TableHead>삭제한 사람</TableHead>
                <TableHead>
                  <span className="sr-only">되살리기</span>
                </TableHead>
              </TableRow>
            </TableHeader>
            <TableBody>
              {deleted.data.items.map((item) => {
                const itemClass = definitionOf(item.classCode)
                return (
                  <TableRow key={item.id}>
                    <TableCell className="font-medium">{item.name}</TableCell>
                    <TableCell>{itemClass?.name ?? item.classCode}</TableCell>
                    <TableCell className="whitespace-nowrap tabular-nums">{formatDateTime(item.deletedAt)}</TableCell>
                    <TableCell>{item.deletedByName ?? '-'}</TableCell>
                    <TableCell className="text-right">
                      {itemClass && canClass(itemClass, 'CREATE') && (
                        <ConfirmDialog
                          trigger={
                            <Button variant="outline" size="sm">
                              <Undo2 />
                              되살리기
                            </Button>
                          }
                          title={`${item.name}을(를) 되살릴까요?`}
                          description={
                            item.classCode === 'User'
                              ? '삭제할 때의 값으로 돌아옵니다. 로그인하려면 비밀번호를 새로 발급해야 합니다.'
                              : '삭제할 때의 값으로 돌아옵니다.'
                          }
                          actionLabel="되살리기"
                          onConfirm={() => restore(item)}
                        />
                      )}
                    </TableCell>
                  </TableRow>
                )
              })}
            </TableBody>
          </Table>
          <Pagination page={deleted.data} onChange={(next) => setParams(changeParam('page', String(next)))} />
        </>
      )}
    </>
  )
}
