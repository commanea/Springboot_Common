import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { useState } from 'react'
import { Link } from 'react-router'
import { EmptyState, ErrorState, Loading } from '@/components/feedback'
import { Pagination } from '@/components/pagination'
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from '@/components/ui/table'
import { api } from '@/lib/api'
import { keys } from '@/lib/queries'
import type { ObjectReference, Page } from '@/lib/types'

/** 이 객체를 가리키는 다른 객체의 목록. */
export function ReferencesPanel({ objectId }: { objectId: string }) {
  const [page, setPage] = useState(0)
  const references = useQuery({
    queryKey: [...keys.object(objectId), 'references', page],
    queryFn: () => api.get<Page<ObjectReference>>(`/objects/${objectId}/references?page=${page}`),
    placeholderData: keepPreviousData,
  })
  if (references.isPending) return <Loading rows={3} />
  if (references.isError) return <ErrorState error={references.error} onRetry={references.refetch} />
  if (references.data.total === 0) return <EmptyState title="이 객체를 참조하는 객체가 없습니다" />
  return (
    <>
      <Table>
        <TableHeader>
          <TableRow>
            <TableHead>이름</TableHead>
            <TableHead>개체유형</TableHead>
            <TableHead>연결한 항목</TableHead>
          </TableRow>
        </TableHeader>
        <TableBody>
          {references.data.items.map((item) => (
            <TableRow key={`${item.id}-${item.fieldName}`}>
              <TableCell>
                <Link to={`/objects/${item.classCode}/${item.id}`} className="font-medium text-primary hover:underline">
                  {item.name}
                </Link>
              </TableCell>
              <TableCell>{item.className}</TableCell>
              <TableCell>{item.fieldName}</TableCell>
            </TableRow>
          ))}
        </TableBody>
      </Table>
      <Pagination page={references.data} onChange={setPage} />
    </>
  )
}
