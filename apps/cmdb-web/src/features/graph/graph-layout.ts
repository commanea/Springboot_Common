import type { Graph, GraphEdge, GraphNode } from '@/lib/types'

/** 객체 상자의 크기. */
export const NODE = { width: 184, height: 46 }
const GAP = { x: 120, y: 18 }

/** 자리를 정한 객체. */
export interface PlacedNode extends GraphNode {
  x: number
  y: number
}

/** 그릴 연결. 같은 두 객체를 잇는 여러 항목은 한 줄로 합친다. */
export interface PlacedEdge {
  id: string
  path: string
  label: string
  labelX: number
  labelY: number
}

/** 자리를 정한 관계도. */
export interface GraphLayout {
  width: number
  height: number
  nodes: PlacedNode[]
  edges: PlacedEdge[]
}

/**
 * 객체의 자리를 정한다. 가운데 객체가 가리키는 쪽은 오른쪽, 가운데 객체를 가리키는 쪽은 왼쪽에 단계별로 세운다.
 * 같은 데이터는 언제나 같은 모양으로 나온다.
 */
export function layoutGraph({ nodes, edges }: Graph): GraphLayout {
  const columns = assignColumns(nodes, edges)
  const groups = new Map<number, GraphNode[]>()
  nodes.forEach((node) => {
    const column = columns.get(node.id)!
    groups.set(column, [...(groups.get(column) ?? []), node])
  })
  const first = Math.min(...groups.keys())
  const last = Math.max(...groups.keys())
  const rowHeight = NODE.height + GAP.y
  const height = Math.max(...[...groups.values()].map((group) => group.length)) * rowHeight - GAP.y

  const placed = new Map<string, PlacedNode>()
  // 가운데에서 가까운 열부터 놓고, 이어진 앞 열의 높이 순서로 세워 선이 덜 엇갈리게 한다.
  const order = [...groups.keys()].sort((a, b) => Math.abs(a) - Math.abs(b))
  for (const column of order) {
    const heightOf = (node: GraphNode) => {
      const linked = edges
        .filter((edge) => edge.from === node.id || edge.to === node.id)
        .map((edge) => placed.get(edge.from === node.id ? edge.to : edge.from)?.y)
        .filter((y) => y !== undefined)
      return linked.length ? linked.reduce((sum, y) => sum + y, 0) / linked.length : 0
    }
    const group = groups
      .get(column)!
      .map((node) => ({ node, key: heightOf(node) }))
      .sort((a, b) => a.key - b.key || a.node.className.localeCompare(b.node.className, 'ko') || a.node.name.localeCompare(b.node.name, 'ko'))
    const top = (height - (group.length * rowHeight - GAP.y)) / 2
    group.forEach(({ node }, index) =>
      placed.set(node.id, { ...node, x: (column - first) * (NODE.width + GAP.x), y: top + index * rowHeight }),
    )
  }
  return {
    width: (last - first) * (NODE.width + GAP.x) + NODE.width,
    height,
    nodes: nodes.map((node) => placed.get(node.id)!),
    edges: mergeEdges(edges).map((edge) => drawEdge(edge, placed.get(edge.from)!, placed.get(edge.to)!)),
  }
}

/** 가운데는 0, 오른쪽은 양수, 왼쪽은 음수인 열을 정한다. 먼 객체는 이어진 가까운 객체와 같은 쪽에 둔다. */
function assignColumns(nodes: GraphNode[], edges: GraphEdge[]) {
  const columns = new Map([[nodes[0].id, 0]])
  for (const node of [...nodes.slice(1)].sort((a, b) => a.depth - b.depth)) {
    const outgoing = edges.find((edge) => edge.to === node.id && columns.has(edge.from) && isCloser(edge.from, node))
    const incoming = edges.find((edge) => edge.from === node.id && columns.has(edge.to) && isCloser(edge.to, node))
    const parent = columns.get((outgoing?.from ?? incoming?.to)!) ?? 0
    const side = parent === 0 ? (outgoing ? 1 : -1) : Math.sign(parent)
    columns.set(node.id, side * node.depth)
  }
  return columns

  function isCloser(id: string, node: GraphNode) {
    return Math.abs(columns.get(id)!) === node.depth - 1
  }
}

function mergeEdges(edges: GraphEdge[]) {
  const merged = new Map<string, GraphEdge>()
  edges.forEach((edge) => {
    const key = `${edge.from}>${edge.to}`
    const other = merged.get(key)
    merged.set(key, other ? { ...other, fieldName: `${other.fieldName}, ${edge.fieldName}` } : edge)
  })
  return [...merged.values()]
}

function drawEdge(edge: GraphEdge, from: PlacedNode, to: PlacedNode): PlacedEdge {
  const middle = NODE.height / 2
  const right = to.x >= from.x
  const same = to.x === from.x
  const startX = from.x + (right ? NODE.width : 0)
  const endX = to.x + (right && !same ? 0 : NODE.width)
  const startY = from.y + middle
  const endY = to.y + middle
  // 같은 열이면 오른쪽으로 돌아가는 곡선을 그린다.
  const bend = same ? 48 : ((endX - startX) / 2) * (right ? 1 : -1)
  const control1 = startX + (right ? bend : -bend)
  const control2 = same ? endX + bend : endX - (right ? bend : -bend)
  return {
    id: `${edge.from}>${edge.to}`,
    path: `M${startX},${startY} C${control1},${startY} ${control2},${endY} ${endX},${endY}`,
    label: edge.fieldName,
    labelX: (startX + 3 * control1 + 3 * control2 + endX) / 8,
    labelY: (startY + endY) / 2,
  }
}
