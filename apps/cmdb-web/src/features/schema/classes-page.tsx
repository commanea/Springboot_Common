import { Plus } from 'lucide-react'
import { Link } from 'react-router'
import { PageHeader } from '@/components/feedback'
import { Icon } from '@/components/icon'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from '@/components/ui/table'
import { usePermissions } from '@/lib/permissions'
import { useClasses } from '@/lib/queries'
import type { CiClass } from '@/lib/types'

function ordered(classes: CiClass[], parentCode: string | null, depth = 0): { item: CiClass; depth: number }[] {
  return classes
    .filter((item) => item.parentCode === parentCode)
    .flatMap((item) => [{ item, depth }, ...ordered(classes, item.definition.code, depth + 1)])
}

/** 클래스를 상속 관계대로 보여 주는 목록. */
export function ClassesPage() {
  const classes = useClasses().data ?? []
  const { can } = usePermissions()
  return (
    <>
      <PageHeader title="개체유형" description="속성을 골라 이름을 붙인 묶음입니다. 개체유형을 만들면 등록, 검색, 이력 화면이 함께 생깁니다.">
        {can('schema', 'CREATE') && (
          <Button asChild>
            <Link to="/classes/new">
              <Plus />
              개체유형 만들기
            </Link>
          </Button>
        )}
      </PageHeader>
      <Table>
        <TableHeader>
          <TableRow>
            <TableHead>이름</TableHead>
            <TableHead>코드</TableHead>
            <TableHead>항목</TableHead>
            <TableHead>설명</TableHead>
          </TableRow>
        </TableHeader>
        <TableBody>
          {ordered(classes, null).map(({ item: { definition, fields }, depth }) => (
            <TableRow key={definition.id}>
              <TableCell style={{ paddingLeft: `${depth * 22 + 12}px` }}>
                <span className="flex items-center gap-2">
                  <Icon name={definition.icon} className="size-4 shrink-0 text-muted-foreground" />
                  <Link to={`/classes/${definition.code}`} className="font-medium text-primary hover:underline">
                    {definition.name}
                  </Link>
                  {definition.abstractClass && <Badge variant="outline">추상</Badge>}
                  {definition.system && <Badge variant="secondary">시스템</Badge>}
                </span>
              </TableCell>
              <TableCell className="font-mono text-xs">{definition.code}</TableCell>
              <TableCell className="tabular-nums">{fields.length}</TableCell>
              <TableCell className="text-muted-foreground">{definition.description}</TableCell>
            </TableRow>
          ))}
        </TableBody>
      </Table>
    </>
  )
}
