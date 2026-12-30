import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { useEffect, useMemo, useRef, useState } from 'react'
import { Link } from 'react-router'
import { EmptyState, ErrorState, Loading } from '@/components/feedback'
import { Icon } from '@/components/icon'
import { Button } from '@/components/ui/button'
import { api } from '@/lib/api'
import { keys } from '@/lib/queries'
import type { Graph } from '@/lib/types'
import { cn } from '@/lib/utils'
import { NODE, layoutGraph } from './graph-layout'

const DEPTHS = [1, 2, 3]
const PADDING = 24

/** 객체가 가리키거나 가리켜지는 관계를 그림으로 보여 준다. 상자를 누르면 그 객체로 간다. */
export function GraphPanel({ objectId }: { objectId: string }) {
  const [depth, setDepth] = useState(1)
  const graph = useQuery({
    queryKey: [...keys.object(objectId), 'graph', depth],
    queryFn: () => api.get<Graph>(`/objects/${objectId}/graph?depth=${depth}`),
    placeholderData: keepPreviousData,
  })
  if (graph.isPending) return <Loading rows={3} />
  if (graph.isError) return <ErrorState error={graph.error} onRetry={graph.refetch} />
  if (graph.data.nodes.length === 1) {
    return <EmptyState title="연결된 객체가 없습니다">다른 객체를 가리키는 항목을 채우면 여기에 그려집니다.</EmptyState>
  }
  return (
    <div className="space-y-3">
      <div className="flex flex-wrap items-center gap-x-4 gap-y-2">
        <div role="group" aria-label="보여 줄 단계" className="flex gap-1">
          {DEPTHS.map((value) => (
            <Button key={value} size="sm" variant={depth === value ? 'secondary' : 'ghost'} aria-pressed={depth === value} onClick={() => setDepth(value)}>
              {value}단계
            </Button>
          ))}
        </div>
        <p className="text-muted-foreground">
          객체 {graph.data.nodes.length}개. 화살표는 가리키는 방향입니다.
          {graph.data.truncated && ' 너무 많아 일부만 보여 줍니다.'}
        </p>
      </div>
      <GraphCanvas graph={graph.data} />
    </div>
  )
}

function GraphCanvas({ graph }: { graph: Graph }) {
  const layout = useMemo(() => layoutGraph(graph), [graph])
  const root = layout.nodes[0]
  const scroller = useRef<HTMLDivElement>(null)
  // 그림이 화면보다 크면 가운데 객체부터 보이게 한다.
  useEffect(() => {
    const element = scroller.current
    if (!element) return
    element.scrollLeft = root.x + PADDING + NODE.width / 2 - element.clientWidth / 2
    element.scrollTop = root.y + PADDING + NODE.height / 2 - element.clientHeight / 2
  }, [root])

  return (
    <div ref={scroller} role="region" aria-label="관계도" tabIndex={0} className="max-h-[70dvh] overflow-auto rounded-lg border bg-surface outline-none focus-visible:ring-2 focus-visible:ring-ring">
      <div className="relative mx-auto" style={{ width: layout.width + PADDING * 2, height: layout.height + PADDING * 2 }}>
        <svg className="absolute inset-0 size-full text-muted-foreground" aria-hidden>
          <defs>
            <marker id="graph-arrow" viewBox="0 0 8 8" refX="8" refY="4" markerWidth="7" markerHeight="7" orient="auto">
              <path d="M0,0 L8,4 L0,8 z" fill="currentColor" />
            </marker>
          </defs>
          <g transform={`translate(${PADDING},${PADDING})`}>
            {layout.edges.map((edge) => (
              <path key={edge.id} d={edge.path} fill="none" stroke="currentColor" strokeOpacity={0.6} markerEnd="url(#graph-arrow)" />
            ))}
            {layout.edges.map((edge) => (
              <text
                key={edge.id}
                x={edge.labelX}
                y={edge.labelY}
                dy="0.35em"
                textAnchor="middle"
                className="fill-muted-foreground text-xs"
                stroke="var(--surface)"
                strokeWidth={5}
                paintOrder="stroke"
              >
                {edge.label.length > 12 ? `${edge.label.slice(0, 11)}…` : edge.label}
              </text>
            ))}
          </g>
        </svg>
        <ul>
          {layout.nodes.map((node) => (
            <li key={node.id} className="absolute" style={{ left: node.x + PADDING, top: node.y + PADDING, ...NODE }}>
              <Link
                to={`/objects/${node.classCode}/${node.id}`}
                title={`${node.className} ${node.name}`}
                aria-current={node.id === root.id ? 'true' : undefined}
                className={cn(
                  'flex size-full items-center gap-2 rounded-md border bg-surface px-2.5 outline-none hover:border-ring focus-visible:ring-2 focus-visible:ring-ring',
                  node.id === root.id && 'border-2 border-primary bg-accent',
                )}
              >
                <Icon name={node.icon} className="size-4 shrink-0 text-primary" />
                <span className="min-w-0 leading-tight">
                  <span className="block truncate font-medium">{node.name}</span>
                  <span className="block truncate text-xs text-muted-foreground">{node.className}</span>
                </span>
              </Link>
            </li>
          ))}
        </ul>
      </div>
    </div>
  )
}
