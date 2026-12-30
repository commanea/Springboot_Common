import { usePermissions } from '@/lib/permissions'
import { type TreeNode, toTree } from '@/lib/ordering'
import { useClasses } from '@/lib/queries'
import { cn } from '@/lib/utils'
import { useAllObjects } from './hierarchy'

const PREFIX = 'department:eq:'

/** 사용자 목록 옆에서 부서를 골라 그 부서의 사용자만 보게 한다. */
export function DepartmentFilter({ filters, onChange }: { filters: string[]; onChange: (filters: string[]) => void }) {
  const { canClass } = usePermissions()
  const department = useClasses().data?.find((item) => item.definition.code === 'Department')
  const readable = !!department && canClass(department.definition, 'READ')
  const objects = useAllObjects('Department', { enabled: readable })
  if (!readable || !objects.data?.length) return null

  const selected = filters.find((filter) => filter.startsWith(PREFIX))?.slice(PREFIX.length)
  const others = filters.filter((filter) => !filter.startsWith(PREFIX))
  const item = (id: string | undefined, name: string, depth: number) => (
    <button
      type="button"
      aria-pressed={selected === id}
      style={{ paddingLeft: `${depth * 14 + 10}px` }}
      className={cn('w-full truncate rounded-md py-1.5 pr-2 text-left hover:bg-accent', selected === id && 'bg-accent font-medium')}
      onClick={() => onChange(id ? [...others, PREFIX + id] : others)}
    >
      {name}
    </button>
  )
  const renderNodes = (nodes: TreeNode[], depth: number) => (
    <ul>
      {nodes.map(({ object, children }) => (
        <li key={object.id}>
          {item(object.id, object.name, depth)}
          {children.length > 0 && renderNodes(children, depth + 1)}
        </li>
      ))}
    </ul>
  )
  return (
    <aside aria-label="부서" className="max-h-60 shrink-0 overflow-y-auto rounded-lg border bg-surface p-2 lg:max-h-none lg:w-52 lg:self-start">
      {item(undefined, '모든 부서', 0)}
      {renderNodes(toTree(objects.data), 0)}
    </aside>
  )
}
