import { ChevronDown, ChevronRight, Plus } from 'lucide-react'
import { useState } from 'react'
import { Link } from 'react-router'
import { EmptyState, ErrorState, Loading } from '@/components/feedback'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { type TreeNode, nextOrder, toTree } from '@/lib/ordering'
import { usePermissions } from '@/lib/permissions'
import type { CiClass } from '@/lib/types'
import { useAllObjects, useReorder } from './hierarchy'
import { OrderButtons } from './order-buttons'

/** 부서나 메뉴를 계층으로 보여 주고 순서를 바꾼다. */
export function TreeView({ ciClass: { definition } }: { ciClass: CiClass }) {
  const objects = useAllObjects(definition.code)
  const { canClass } = usePermissions()
  const reorder = useReorder()
  const [collapsed, setCollapsed] = useState<ReadonlySet<string>>(new Set())
  if (objects.isPending) return <Loading />
  if (objects.isError) return <ErrorState error={objects.error} onRetry={objects.refetch} />
  if (objects.data.length === 0) return <EmptyState title={`등록된 ${definition.name}이(가) 없습니다`} />

  const toggle = (id: string) => {
    const next = new Set(collapsed)
    if (!next.delete(id)) next.add(id)
    setCollapsed(next)
  }
  const renderNodes = (nodes: TreeNode[], depth: number) => {
    const siblings = nodes.map((node) => node.object)
    return (
      <ul>
        {nodes.map(({ object, children }, index) => {
          const open = !collapsed.has(object.id)
          return (
            <li key={object.id}>
              <div className="flex min-h-11 items-center gap-2 border-t pr-2 hover:bg-muted/40" style={{ paddingLeft: `${depth * 24 + 8}px` }}>
                {children.length > 0 ? (
                  <Button variant="ghost" size="icon-sm" aria-expanded={open} aria-label={`${object.name} 하위`} onClick={() => toggle(object.id)}>
                    {open ? <ChevronDown /> : <ChevronRight />}
                  </Button>
                ) : (
                  <span className="w-8 shrink-0" />
                )}
                <Link to={`/objects/${object.classCode}/${object.id}`} className="min-w-0 truncate font-medium text-primary hover:underline">
                  {object.name}
                </Link>
                {object.values.enabled === false && <Badge variant="outline">사용 안 함</Badge>}
                <span className="ml-auto flex shrink-0 items-center">
                  {canClass(definition, 'UPDATE') && <OrderButtons siblings={siblings} index={index} reorder={reorder} />}
                  {canClass(definition, 'CREATE') && (
                    <Button asChild variant="ghost" size="icon-sm" aria-label={`${object.name} 아래에 등록`}>
                      <Link
                        to={`/objects/${definition.code}/new`}
                        state={{
                          values: {
                            parent: { id: object.id, name: object.name, classCode: object.classCode },
                            sortOrder: nextOrder(children.map((child) => child.object)),
                          },
                          returnTo: `/objects/${definition.code}`,
                        }}
                      >
                        <Plus />
                      </Link>
                    </Button>
                  )}
                </span>
              </div>
              {open && children.length > 0 && renderNodes(children, depth + 1)}
            </li>
          )
        })}
      </ul>
    )
  }
  return <div className="overflow-hidden rounded-lg border bg-surface [&>ul>li:first-child>div]:border-t-0">{renderNodes(toTree(objects.data), 0)}</div>
}
