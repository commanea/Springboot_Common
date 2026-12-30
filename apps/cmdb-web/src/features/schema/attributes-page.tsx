import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { Plus } from 'lucide-react'
import { useState } from 'react'
import { useSearchParams } from 'react-router'
import { EmptyState, ErrorState, Loading, PageHeader } from '@/components/feedback'
import { Pagination } from '@/components/pagination'
import { SearchInput } from '@/components/search-input'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select'
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from '@/components/ui/table'
import { api } from '@/lib/api'
import { DATA_TYPE_LABELS, formatNumber } from '@/lib/labels'
import { usePermissions } from '@/lib/permissions'
import { keys } from '@/lib/queries'
import type { Attribute, Page } from '@/lib/types'
import { AttributeDialog } from './attribute-dialog'

function constraintText(attribute: Attribute) {
  const parts = [
    attribute.refClassCode && `대상 ${attribute.refClassCode}`,
    attribute.codeGroup && `그룹 ${attribute.codeGroup}`,
    attribute.maxLength && `${formatNumber(attribute.maxLength)}자까지`,
    attribute.minValue !== null && `${formatNumber(attribute.minValue)} 이상`,
    attribute.maxValue !== null && `${formatNumber(attribute.maxValue)} 이하`,
    attribute.pattern && '형식 지정',
  ]
  return parts.filter(Boolean).join(', ')
}

/** 속성 목록과 등록, 수정. */
export function AttributesPage() {
  const { can } = usePermissions()
  const [params, setParams] = useSearchParams()
  const [editing, setEditing] = useState<Attribute | 'new' | null>(null)
  const query = new URLSearchParams(params)
  const attributes = useQuery({
    queryKey: [...keys.attributes, query.toString()],
    queryFn: ({ signal }) => api.get<Page<Attribute>>(`/attributes?${query}`, signal),
    placeholderData: keepPreviousData,
  })
  const change = (name: string, value: string) => {
    const next = new URLSearchParams(params)
    if (value) next.set(name, value)
    else next.delete(name)
    if (name !== 'page') next.delete('page')
    setParams(next, { replace: name === 'keyword' })
  }

  return (
    <>
      <PageHeader title="속성" description="값의 자료형과 제약입니다. 클래스에서 이름을 붙여 여러 번 쓸 수 있습니다.">
        {can('schema', 'CREATE') && (
          <Button onClick={() => setEditing('new')}>
            <Plus />
            속성 만들기
          </Button>
        )}
      </PageHeader>
      <div className="mb-3 flex flex-wrap gap-2">
        <SearchInput value={params.get('keyword') ?? ''} onChange={(value) => change('keyword', value)} placeholder="이름이나 코드" />
        <Select value={params.get('dataType') ?? 'ALL'} onValueChange={(value) => change('dataType', value === 'ALL' ? '' : value)}>
          <SelectTrigger className="w-40" aria-label="자료형">
            <SelectValue />
          </SelectTrigger>
          <SelectContent>
            <SelectItem value="ALL">모든 자료형</SelectItem>
            {Object.entries(DATA_TYPE_LABELS).map(([type, label]) => (
              <SelectItem key={type} value={type}>
                {label}
              </SelectItem>
            ))}
          </SelectContent>
        </Select>
      </div>
      {attributes.isPending ? (
        <Loading />
      ) : attributes.isError ? (
        <ErrorState error={attributes.error} onRetry={attributes.refetch} />
      ) : attributes.data.items.length === 0 ? (
        <EmptyState title="찾은 속성이 없습니다">검색어나 자료형을 바꿔 보세요.</EmptyState>
      ) : (
        <>
          <Table>
            <TableHeader>
              <TableRow>
                <TableHead>이름</TableHead>
                <TableHead>코드</TableHead>
                <TableHead>자료형</TableHead>
                <TableHead>제약</TableHead>
              </TableRow>
            </TableHeader>
            <TableBody>
              {attributes.data.items.map((attribute) => (
                <TableRow key={attribute.id}>
                  <TableCell>
                    <button type="button" className="text-left font-medium text-primary hover:underline" onClick={() => setEditing(attribute)}>
                      {attribute.name}
                    </button>
                    {attribute.system && (
                      <Badge variant="secondary" className="ml-2">
                        시스템
                      </Badge>
                    )}
                  </TableCell>
                  <TableCell className="font-mono text-xs">{attribute.code}</TableCell>
                  <TableCell>{DATA_TYPE_LABELS[attribute.dataType]}</TableCell>
                  <TableCell className="text-muted-foreground">{constraintText(attribute)}</TableCell>
                </TableRow>
              ))}
            </TableBody>
          </Table>
          <Pagination page={attributes.data} onChange={(page) => change('page', String(page))} />
        </>
      )}
      {editing && <AttributeDialog attribute={editing === 'new' ? undefined : editing} onClose={() => setEditing(null)} />}
    </>
  )
}
