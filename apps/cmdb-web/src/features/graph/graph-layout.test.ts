import { describe, expect, it } from 'vitest'
import type { GraphNode } from '@/lib/types'
import { NODE, layoutGraph } from './graph-layout'

const node = (id: string, depth: number): GraphNode => ({ id, name: id, classCode: 'A', className: 'A', icon: null, depth })

describe('layoutGraph', () => {
  const graph = {
    nodes: [node('root', 0), node('out', 1), node('in', 1), node('far', 2)],
    edges: [
      { from: 'root', to: 'out', fieldName: '위치' },
      { from: 'root', to: 'out', fieldName: '창고' },
      { from: 'in', to: 'root', fieldName: '자산' },
      { from: 'far', to: 'out', fieldName: '위치' },
    ],
    truncated: false,
  }

  it('가리키는 쪽은 오른쪽, 가리켜지는 쪽은 왼쪽에 두고 먼 객체는 같은 쪽에 잇는다', () => {
    const x = Object.fromEntries(layoutGraph(graph).nodes.map((item) => [item.id, item.x]))
    expect(x.in).toBeLessThan(x.root)
    expect(x.root).toBeLessThan(x.out)
    expect(x.out).toBeLessThan(x.far)
  })

  it('같은 두 객체를 잇는 항목은 한 줄로 합친다', () => {
    const { edges } = layoutGraph(graph)
    expect(edges).toHaveLength(3)
    expect(edges[0].label).toBe('위치, 창고')
  })

  it('객체 하나만 있어도 크기를 구하고, 상자가 겹치지 않는다', () => {
    expect(layoutGraph({ nodes: [node('root', 0)], edges: [], truncated: false })).toMatchObject({ width: NODE.width, height: NODE.height })
    const many = { ...graph, nodes: [node('root', 0), ...['a', 'b', 'c'].map((id) => node(id, 1))], edges: ['a', 'b', 'c'].map((to) => ({ from: 'root', to, fieldName: 'f' })) }
    const ys = layoutGraph(many).nodes.slice(1).map((item) => item.y).sort((a, b) => a - b)
    expect(ys[1] - ys[0]).toBeGreaterThan(NODE.height)
    expect(ys[2] - ys[1]).toBeGreaterThan(NODE.height)
  })
})
