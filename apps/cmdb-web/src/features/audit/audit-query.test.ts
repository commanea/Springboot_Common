import { expect, test } from 'vitest'
import { toAuditQuery } from './audit-query'

test('종료일을 포함하도록 다음 날 0시까지로 바꾼다', () => {
  const query = new URLSearchParams(toAuditQuery(new URLSearchParams('from=2026-01-31&to=2026-01-31&event=LOGIN')))
  expect(query.get('from')).toBe(new Date(2026, 0, 31).toISOString())
  expect(query.get('to')).toBe(new Date(2026, 1, 1).toISOString())
  expect(query.get('event')).toBe('LOGIN')
})

test('비었거나 틀린 날짜는 보내지 않는다', () => {
  expect(toAuditQuery(new URLSearchParams('from=abc'))).toBe('')
})
