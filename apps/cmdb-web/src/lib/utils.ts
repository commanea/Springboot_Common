import { type ClassValue, clsx } from 'clsx'
import { twMerge } from 'tailwind-merge'

/** 조건부 클래스 이름을 합치고 겹치는 Tailwind 클래스를 정리한다. */
export function cn(...inputs: ClassValue[]) {
  return twMerge(clsx(inputs))
}

/**
 * 지금 주소의 조건. 화면은 주소보다 조금 늦게 다시 그려지므로, 조건을 바꿀 때 화면이 가진 값을 쓰면 바로 앞에서 바꾼 다른 조건이
 * 사라질 수 있다.
 */
export const currentParams = () => new URLSearchParams(window.location.search)

/** 주소의 조건 하나를 바꾼다. 빈 값이면 지우고, 조건이 바뀌면 첫 페이지로 돌아간다. */
export function changeParam(name: string, value: string) {
  const next = currentParams()
  if (value) next.set(name, value)
  else next.delete(name)
  if (name !== 'page') next.delete('page')
  return next
}

/** 이 브라우저의 시간대. 서버가 파일에 시각을 적을 때 쓴다. */
export const timeZone = () => Intl.DateTimeFormat().resolvedOptions().timeZone

/** 파일 이름에 붙일 오늘 날짜. 예: 20260131 */
export function todayStamp() {
  const now = new Date()
  return [now.getFullYear(), now.getMonth() + 1, now.getDate()].map((part) => String(part).padStart(2, '0')).join('')
}
