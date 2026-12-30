import { type ClassValue, clsx } from 'clsx'
import { twMerge } from 'tailwind-merge'

/** 조건부 클래스 이름을 합치고 겹치는 Tailwind 클래스를 정리한다. */
export function cn(...inputs: ClassValue[]) {
  return twMerge(clsx(inputs))
}

/** 주소의 조건 하나를 바꾼다. 빈 값이면 지우고, 조건이 바뀌면 첫 페이지로 돌아간다. */
export function changeParam(params: URLSearchParams, name: string, value: string) {
  const next = new URLSearchParams(params)
  if (value) next.set(name, value)
  else next.delete(name)
  if (name !== 'page') next.delete('page')
  return next
}
