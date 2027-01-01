import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { ArrowDown, ArrowUp, ChevronDown, History, Plus } from 'lucide-react'
import type { ReactNode } from 'react'
import { Link, useNavigate, useParams, useSearchParams } from 'react-router'
import { EmptyState, ErrorState, Loading, PageHeader } from '@/components/feedback'
import { Pagination } from '@/components/pagination'
import { SearchInput } from '@/components/search-input'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { DropdownMenu, DropdownMenuContent, DropdownMenuItem, DropdownMenuTrigger } from '@/components/ui/dropdown-menu'
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from '@/components/ui/table'
import { ExcelMenu } from '@/features/excel/excel-menu'
import { api } from '@/lib/api'
import { formatDateTime } from '@/lib/labels'
import { usePermissions } from '@/lib/permissions'
import { keys, useClasses, withDescendants } from '@/lib/queries'
import type { Action, CiClass, CiObject, ClassField, Page } from '@/lib/types'
import { currentParams } from '@/lib/utils'
import { DepartmentFilter } from './department-filter'
import { FilterBar } from './filter-bar'
import { isTreeClass } from './hierarchy'
import { TreeView } from './tree-view'
import { ValueText } from './value-text'

const VIEWS = [
  { value: 'tree', label: '계층' },
  { value: 'list', label: '목록' },
]

/** 클래스와 하위 클래스의 객체를 찾는 목록 화면. 조건은 모두 주소에 둔다. */
export function ObjectListPage() {
  const { classCode = '' } = useParams()
  const classes = useClasses()
  if (classes.isPending) return <Loading />
  if (classes.isError) return <ErrorState error={classes.error} onRetry={classes.refetch} />
  const ciClass = classes.data.find((item) => item.definition.code === classCode)
  if (!ciClass) return <EmptyState title="볼 수 없는 개체유형입니다">개체유형이 없거나 조회 권한이 없습니다.</EmptyState>
  return <ObjectPage key={classCode} ciClass={ciClass} family={withDescendants(classes.data, classCode)} />
}

/** 제목 아래에 목록이나 계층을 보여 준다. 시스템 클래스는 계층을 먼저 보여 준다. */
function ObjectPage({ ciClass, family }: { ciClass: CiClass; family: CiClass[] }) {
  const { definition } = ciClass
  const [params, setParams] = useSearchParams()
  const { canClass } = usePermissions()
  const hasTree = isTreeClass(ciClass)
  const view = hasTree ? (params.get('view') ?? (definition.system ? 'tree' : 'list')) : 'list'
  const creatable = family.filter((item) => !item.definition.abstractClass && canClass(item.definition, 'CREATE'))
  return (
    <>
      <PageHeader title={definition.name} description={definition.description}>
        {hasTree && (
          <div role="group" aria-label="보기" className="flex gap-1">
            {VIEWS.map(({ value, label }) => (
              <Button key={value} variant={view === value ? 'secondary' : 'ghost'} aria-pressed={view === value} onClick={() => setParams({ view: value })}>
                {label}
              </Button>
            ))}
          </div>
        )}
        {creatable.length > 0 && (
          <Button variant="ghost" asChild>
            <Link to={`/objects/${definition.code}/deleted`}>
              <History />
              삭제한 항목
            </Link>
          </Button>
        )}
        <ExcelMenu
          definition={definition}
          query={view === 'list' ? params : new URLSearchParams()}
          canImport={family.some((item) => ['CREATE', 'UPDATE'].some((action) => canClass(item.definition, action as Action)))}
        />
        <CreateButton classes={creatable} />
      </PageHeader>
      {view === 'tree' ? <TreeView ciClass={ciClass} /> : <ObjectList ciClass={ciClass} family={family} canCreate={creatable.length > 0} />}
    </>
  )
}

interface ObjectListProps {
  ciClass: CiClass
  family: CiClass[]
  canCreate: boolean
}

function ObjectList({ ciClass: { definition, fields }, family, canCreate }: ObjectListProps) {
  const [params, setParams] = useSearchParams()
  const conditions = new URLSearchParams(params)
  conditions.delete('view')
  const query = conditions.toString()
  const objects = useQuery({
    queryKey: [...keys.objects, definition.code, query],
    queryFn: ({ signal }) => api.get<Page<CiObject>>(`/classes/${definition.code}/objects?${query}`, signal),
    placeholderData: keepPreviousData,
  })
  const change = (name: string, values: string[], replace = false) => {
    const next = currentParams()
    next.delete(name)
    if (name !== 'page') next.delete('page')
    values.filter(Boolean).forEach((value) => next.append(name, value))
    setParams(next, { replace })
  }
  const columns = fields.filter((field) => field.listed && !field.title)
  const title = fields.find((field) => field.title)
  const hasCondition = params.has('keyword') || params.has('filter')
  const sort = params.get('sort') ?? 'updatedAt,desc'

  const list = (
    <div className="min-w-0 flex-1">
      <div className="mb-3 flex flex-wrap items-center gap-2">
        <SearchInput value={params.get('keyword') ?? ''} onChange={(value) => change('keyword', [value], true)} placeholder="이름과 검색 항목" />
        <FilterBar fields={fields} filters={params.getAll('filter')} onChange={(filters) => change('filter', filters)} />
      </div>
      {objects.isPending ? (
        <Loading />
      ) : objects.isError ? (
        <ErrorState error={objects.error} onRetry={objects.refetch} />
      ) : objects.data.total === 0 ? (
        <EmptyState title={hasCondition ? '조건에 맞는 결과가 없습니다' : `등록된 ${definition.name}이(가) 없습니다`}>
          {hasCondition ? '검색어나 조건을 바꿔 보세요.' : canCreate && '오른쪽 위의 등록 버튼으로 추가하세요.'}
        </EmptyState>
      ) : (
        <>
          <Table>
            <TableHeader>
              <TableRow>
                <SortHead code="name" sort={sort} onSort={(value) => change('sort', [value])}>
                  {title?.name}
                </SortHead>
                {family.length > 1 && <TableHead>개체유형</TableHead>}
                {columns.map((field) =>
                  isSortable(field) ? (
                    <SortHead key={field.id} code={field.code} sort={sort} onSort={(value) => change('sort', [value])}>
                      {field.name}
                    </SortHead>
                  ) : (
                    <TableHead key={field.id}>{field.name}</TableHead>
                  ),
                )}
                <SortHead code="updatedAt" sort={sort} onSort={(value) => change('sort', [value])}>
                  수정한 때
                </SortHead>
              </TableRow>
            </TableHeader>
            <TableBody>
              {objects.data.items.map((object) => (
                <TableRow key={object.id}>
                  <TableCell>
                    <Link to={`/objects/${object.classCode}/${object.id}`} className="font-medium text-primary hover:underline">
                      {object.name}
                    </Link>
                  </TableCell>
                  {family.length > 1 && (
                    <TableCell>
                      <Badge variant="secondary">{object.className}</Badge>
                    </TableCell>
                  )}
                  {columns.map((field) => (
                    <TableCell key={field.id}>
                      <ValueText field={field} value={object.values[field.code]} compact />
                    </TableCell>
                  ))}
                  <TableCell className="whitespace-nowrap text-muted-foreground">{formatDateTime(object.updatedAt)}</TableCell>
                </TableRow>
              ))}
            </TableBody>
          </Table>
          <Pagination page={objects.data} onChange={(page) => change('page', [String(page)])} />
        </>
      )}
    </div>
  )
  if (definition.code !== 'User') return list
  return (
    <div className="flex flex-col gap-5 lg:flex-row">
      <DepartmentFilter filters={params.getAll('filter')} onChange={(filters) => change('filter', filters)} />
      {list}
    </div>
  )
}

function isSortable(field: ClassField) {
  return !field.multiple && !['LONG_TEXT', 'RICH_TEXT', 'FILE'].includes(field.dataType)
}

interface SortHeadProps {
  code: string
  sort: string
  onSort: (sort: string) => void
  children: ReactNode
}

function SortHead({ code, sort, onSort, children }: SortHeadProps) {
  const [current, direction] = sort.split(',')
  const active = current === code
  const descending = active && direction === 'desc'
  return (
    <TableHead aria-sort={active ? (descending ? 'descending' : 'ascending') : undefined}>
      <button type="button" className="inline-flex items-center gap-1 hover:text-foreground" onClick={() => onSort(active && !descending ? `${code},desc` : code)}>
        {children}
        {active && (descending ? <ArrowDown className="size-3" aria-hidden /> : <ArrowUp className="size-3" aria-hidden />)}
      </button>
    </TableHead>
  )
}

function CreateButton({ classes }: { classes: CiClass[] }) {
  const navigate = useNavigate()
  if (classes.length === 0) return null
  if (classes.length === 1) {
    return (
      <Button asChild>
        <Link to={`/objects/${classes[0].definition.code}/new`}>
          <Plus />
          등록
        </Link>
      </Button>
    )
  }
  return (
    <DropdownMenu>
      <DropdownMenuTrigger asChild>
        <Button>
          <Plus />
          등록
          <ChevronDown />
        </Button>
      </DropdownMenuTrigger>
      <DropdownMenuContent align="end">
        {classes.map(({ definition }) => (
          <DropdownMenuItem key={definition.id} onSelect={() => navigate(`/objects/${definition.code}/new`)}>
            {definition.name}
          </DropdownMenuItem>
        ))}
      </DropdownMenuContent>
    </DropdownMenu>
  )
}
