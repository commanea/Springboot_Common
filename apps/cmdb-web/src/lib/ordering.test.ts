import { expect, test } from 'vitest'
import { moveSibling, nextOrder, toTree } from './ordering'
import type { CiObject } from './types'

const object = (id: string, sortOrder?: number, parent?: string) =>
  ({ id, version: 1, values: { sortOrder, parent: parent && { id: parent, name: parent } } }) as unknown as CiObject

test('상위를 따라 계층을 만들고 상위가 없으면 맨 위에 둔다', () => {
  const tree = toTree([object('b', 1, 'a'), object('a', 2), object('c', 3, 'none')])
  expect(tree.map((node) => node.object.id)).toEqual(['a', 'c'])
  expect(tree[0].children.map((node) => node.object.id)).toEqual(['b'])
})

test('옮긴 뒤 순서가 달라진 객체만 보낸다', () => {
  const siblings = [object('a', 10), object('b', 20), object('c', 30)]
  expect(moveSibling(siblings, 1, -1)).toEqual([
    { id: 'b', version: 1, values: { sortOrder: 10 } },
    { id: 'a', version: 1, values: { sortOrder: 20 } },
  ])
})

test('순서가 비었거나 같아도 옮긴 대로 매긴다', () => {
  expect(moveSibling([object('a'), object('b', 5)], 0, 1).map((item) => item.id)).toEqual(['b', 'a'])
  expect(nextOrder([])).toBe(10)
  expect(nextOrder([object('a', 35), object('b')])).toBe(45)
})
