import type { ReactNode } from 'react'
import { Link } from 'react-router'
import { formatDateTime, formatNumber } from '@/lib/labels'
import type { Widget, WidgetBar } from '@/lib/types'
import { cn } from '@/lib/utils'

/** 위젯 하나. 막대와 숫자를 누르면 그 조건의 목록으로 간다. */
export function WidgetCard({ widget, action }: { widget: Widget; action?: ReactNode }) {
  return (
    <section aria-label={widget.name} className="flex h-full flex-col rounded-lg border bg-surface p-4">
      <header className="mb-2 flex min-h-7 items-center justify-between gap-2">
        <h2 className="font-medium">
          {widget.name}
          {widget.view === 'BAR' && widget.sumName && <span className="ml-1.5 font-normal text-muted-foreground">{widget.sumName} 합계</span>}
        </h2>
        {action}
      </header>
      {widget.view === 'NUMBER' && (
        <Link to={`/objects/${widget.classCode}`} className="text-3xl font-semibold hover:text-primary">
          {formatNumber(widget.total)}
        </Link>
      )}
      {widget.view === 'BAR' && <Bars widget={widget} />}
      {widget.view === 'RECENT' && <Recent widget={widget} />}
    </section>
  )
}

const Nothing = () => <p className="py-4 text-muted-foreground">아직 데이터가 없습니다.</p>

function Bars({ widget }: { widget: Widget }) {
  if (widget.bars.length === 0) return <Nothing />
  const max = Math.max(...widget.bars.map((bar) => bar.value), 0)
  return (
    <ul className="space-y-0.5">
      {widget.bars.map((bar, index) => {
        const label = bar.rest ? '나머지' : (bar.label ?? '값 없음')
        const share = widget.total > 0 && bar.value >= 0 ? ` (${Math.round((bar.value / widget.total) * 100)}%)` : ''
        const className = 'grid grid-cols-[minmax(0,7.5rem)_1fr_auto] items-center gap-3 rounded-sm px-1 py-1 outline-none'
        const content = (
          <>
            <span className="truncate">{label}</span>
            <span className="h-3">
              <span
                className={cn('block h-full rounded-r-sm', bar.key ? 'bg-chart' : 'bg-chart-muted')}
                style={{ width: max > 0 ? `${Math.max(0, (bar.value / max) * 100)}%` : 0, minWidth: bar.value > 0 ? 2 : 0 }}
              />
            </span>
            <span className="text-right tabular-nums">{formatNumber(bar.value)}</span>
          </>
        )
        return (
          <li key={bar.key ?? `none-${index}`} title={`${label} ${formatNumber(bar.value)}${share}`}>
            {bar.key ? (
              <Link to={toList(widget, bar)} className={cn(className, 'hover:bg-accent focus-visible:ring-2 focus-visible:ring-ring')}>
                {content}
              </Link>
            ) : (
              <div className={cn(className, 'text-muted-foreground')}>{content}</div>
            )}
          </li>
        )
      })}
    </ul>
  )
}

function toList(widget: Widget, bar: WidgetBar) {
  if (!widget.groupField) return `/objects/${bar.key}`
  return `/objects/${widget.classCode}?${new URLSearchParams({ filter: `${widget.groupField}:eq:${bar.key}` })}`
}

function Recent({ widget }: { widget: Widget }) {
  if (widget.recent.length === 0) return <Nothing />
  return (
    <ul className="divide-y">
      {widget.recent.map((item) => (
        <li key={item.id} className="flex items-baseline justify-between gap-3 py-2">
          <Link to={`/objects/${item.classCode}/${item.id}`} className="min-w-0 truncate font-medium text-primary hover:underline">
            {item.name}
          </Link>
          <span className="shrink-0 text-xs text-muted-foreground">
            {item.updatedByName} {formatDateTime(item.updatedAt)}
          </span>
        </li>
      ))}
    </ul>
  )
}
