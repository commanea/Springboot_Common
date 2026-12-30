import { useQuery } from '@tanstack/react-query'
import { Pencil } from 'lucide-react'
import { useState } from 'react'
import { ErrorState, Loading } from '@/components/feedback'
import { Button } from '@/components/ui/button'
import { api } from '@/lib/api'
import { usePermissions } from '@/lib/permissions'
import { keys } from '@/lib/queries'
import type { Widget } from '@/lib/types'
import { cn } from '@/lib/utils'
import { WidgetCard } from './widget-card'
import { WIDGET_CLASS } from './widget-class'
import { WidgetDialog } from './widget-dialog'

/** 첫 화면의 위젯. 숫자는 한 줄에 여러 개, 막대와 목록은 넓게 놓는다. */
export function Dashboard() {
  const { canClass } = usePermissions()
  const [editing, setEditing] = useState<string>()
  const widgets = useQuery({ queryKey: keys.dashboard, queryFn: () => api.get<Widget[]>('/dashboard') })
  if (widgets.isPending) return <Loading rows={3} />
  if (widgets.isError) return <ErrorState error={widgets.error} onRetry={widgets.refetch} />
  const editable = canClass(WIDGET_CLASS, 'UPDATE')
  return (
    <>
      <ul className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
        {widgets.data.map((widget) => (
          <li key={widget.id} className={cn(widget.view !== 'NUMBER' && 'sm:col-span-2')}>
            <WidgetCard
              widget={widget}
              action={
                editable && (
                  <Button variant="ghost" size="icon-sm" aria-label={`${widget.name} 위젯 수정`} onClick={() => setEditing(widget.id)}>
                    <Pencil className="text-muted-foreground" />
                  </Button>
                )
              }
            />
          </li>
        ))}
      </ul>
      {editing && <WidgetDialog id={editing} onClose={() => setEditing(undefined)} />}
    </>
  )
}
