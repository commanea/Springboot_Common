import type { Action, AuditEvent, ClassField, DataType } from './types'

/** 자료형의 이름. */
export const DATA_TYPE_LABELS: Record<DataType, string> = {
  TEXT: '한 줄 텍스트',
  LONG_TEXT: '여러 줄 텍스트',
  RICH_TEXT: '서식 있는 텍스트',
  NUMBER: '숫자',
  BOOLEAN: '예/아니오',
  DATE: '날짜',
  DATETIME: '일시',
  FILE: '파일',
  CODE: '공통 코드',
  CLASS: '개체유형',
}

/** 동작의 이름. */
export const ACTION_LABELS: Record<Action, string> = {
  READ: '조회',
  CREATE: '등록',
  UPDATE: '수정',
  DELETE: '삭제',
}

/** 감사 기록에 남는 사건의 이름. */
export const AUDIT_EVENT_LABELS: Record<AuditEvent, string> = {
  LOGIN: '로그인',
  LOGOUT: '로그아웃',
  TOKEN_REUSE: '토큰 재사용 감지',
  PASSWORD_CHANGE: '비밀번호 변경',
  PASSWORD_RESET: '비밀번호 발급',
  ACCESS_DENIED: '권한 거부',
  GRANT_CHANGE: '권한 변경',
  SESSION_REVOKE: '세션 끊기',
  ACCOUNT_UNLOCK: '잠금 해제',
  CREATE: '등록',
  UPDATE: '수정',
  DELETE: '삭제',
  INSTALL: '기본 구성 설치',
  EXPORT: '엑셀 내보내기',
  IMPORT: '엑셀 가져오기',
  TWO_FACTOR_ENABLE: '2단계 인증 켜기',
  TWO_FACTOR_DISABLE: '2단계 인증 끄기',
  VIEW: '조회',
  DOWNLOAD: '파일 내려받기',
  RESTORE: '되살리기',
}

const dateTimeSeconds = new Intl.DateTimeFormat('ko-KR', { dateStyle: 'medium', timeStyle: 'medium' })
const dateTime = new Intl.DateTimeFormat('ko-KR', { dateStyle: 'medium', timeStyle: 'short' })
const number = new Intl.NumberFormat('ko-KR', { maximumFractionDigits: 5 })

/** 일시를 읽기 쉽게 바꾼다. */
export const formatDateTime = (iso: string) => dateTime.format(new Date(iso))

/** 일시를 초까지 보여 준다. */
export const formatDateTimeSeconds = (iso: string) => dateTimeSeconds.format(new Date(iso))

/** 숫자에 자릿수 쉼표를 넣는다. */
export const formatNumber = (value: number) => number.format(value)

/** 파일 크기를 읽기 쉽게 바꾼다. */
export function formatSize(bytes: number) {
  if (bytes < 1024) return `${bytes}B`
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)}KB`
  return `${(bytes / 1024 / 1024).toFixed(1)}MB`
}

/** 입력할 때 알아야 할 제약을 짧은 문구로 만든다. */
export function describeConstraints(field: ClassField) {
  const parts: string[] = []
  if (field.minValue !== null) parts.push(`${formatNumber(field.minValue)} 이상`)
  if (field.maxValue !== null) parts.push(`${formatNumber(field.maxValue)} 이하`)
  if (field.maxLength !== null && field.maxLength < 100) parts.push(`${field.maxLength}자까지`)
  if (field.unique) parts.push('중복 금지')
  return parts.join(', ')
}
