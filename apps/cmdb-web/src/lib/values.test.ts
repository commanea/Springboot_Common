import { expect, test } from 'vitest'
import type { ClassField, DataType } from './types'
import { sameValue, toFormValues, toRequestValues } from './values'

const field = (code: string, dataType: DataType, multiple = false) => ({ code, dataType, multiple }) as ClassField

test('저장된 값을 고치지 않고 보내면 그대로이다', () => {
  const fields = [
    field('name', 'TEXT'),
    field('price', 'NUMBER'),
    field('used', 'BOOLEAN'),
    field('at', 'DATETIME'),
    field('owner', 'CLASS'),
    field('tags', 'TEXT', true),
    field('empty', 'DATE'),
  ]
  const saved = {
    name: 'a',
    price: 0,
    used: false,
    at: '2027-01-31T00:00:00Z',
    owner: { id: 'u1', name: '관리자' },
    tags: ['x', 'y'],
  }
  expect(toRequestValues(fields, toFormValues(fields, saved))).toEqual({
    name: 'a',
    price: '0',
    used: false,
    at: '2027-01-31T00:00:00.000Z',
    owner: 'u1',
    tags: ['x', 'y'],
    empty: null,
  })
})

test('지운 값은 null로, 여러 값의 빈칸은 빼고 보낸다', () => {
  const fields = [field('name', 'TEXT'), field('tags', 'TEXT', true)]
  expect(toRequestValues(fields, { name: '', tags: ['a', ''] })).toEqual({ name: null, tags: ['a'] })
})

test('참조는 이름이 바뀌어도 같은 값으로 본다', () => {
  expect(sameValue({ id: '1', name: '옛 이름' }, { id: '1', name: '새 이름' })).toBe(true)
  expect(sameValue(undefined, 'a')).toBe(false)
})
