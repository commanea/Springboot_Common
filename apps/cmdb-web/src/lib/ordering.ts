import type { CiObject } from './types'

const STEP = 10

/** 계층의 한 마디. */
export interface TreeNode {
  object: CiObject
  children: TreeNode[]
}

/** 상위 객체의 ID. 없으면 `null`. */
export function parentIdOf(object: CiObject): string | null {
  const parent = object.values.parent
  return typeof parent === 'object' && !Array.isArray(parent) ? parent.id : null
}

/** 순서대로 받은 객체를 계층으로 만든다. 상위를 찾을 수 없는 객체는 맨 위에 둔다. */
export function toTree(objects: CiObject[]): TreeNode[] {
  const nodes = new Map(objects.map((object) => [object.id, { object, children: [] as TreeNode[] }]))
  const roots: TreeNode[] = []
  for (const node of nodes.values()) {
    const parent = nodes.get(parentIdOf(node.object) ?? '')
    ;(parent ? parent.children : roots).push(node)
  }
  return roots
}

/** 형제 중 하나를 옮기고 순서를 다시 매겨, 바뀐 객체만 수정 요청의 형식으로 돌려준다. */
export function moveSibling(siblings: CiObject[], index: number, step: number) {
  const next = [...siblings]
  const [moved] = next.splice(index, 1)
  next.splice(index + step, 0, moved)
  return next
    .map((object, position) => ({ object, sortOrder: (position + 1) * STEP }))
    .filter(({ object, sortOrder }) => object.values.sortOrder !== sortOrder)
    .map(({ object, sortOrder }) => ({ id: object.id, version: object.version, values: { sortOrder } }))
}

/** 형제의 맨 뒤에 놓을 순서. */
export function nextOrder(siblings: CiObject[]) {
  return Math.max(0, ...siblings.map((object) => Number(object.values.sortOrder ?? 0))) + STEP
}
