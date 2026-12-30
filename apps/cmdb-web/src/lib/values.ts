import type { ClassField, FieldValue, FileRef, ObjectValues, Reference, SingleValue } from './types'

const pad = (value: number) => String(value).padStart(2, '0')

/** ISO 일시를 `datetime-local` 입력란의 형식으로 바꾼다. 브라우저의 시간대를 쓴다. */
export function toLocalInput(iso: string) {
  const date = new Date(iso)
  const day = `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`
  return `${day}T${pad(date.getHours())}:${pad(date.getMinutes())}`
}

/** 여러 값과 단일 값을 같은 배열로 바꾼다. */
export function toList(value: FieldValue | undefined): SingleValue[] {
  if (value === undefined || value === '') return []
  return Array.isArray(value) ? value : [value]
}

/** 객체나 파일을 가리키는 값인지 확인한다. */
export function isLinked(value: SingleValue): value is Reference | FileRef {
  return typeof value === 'object'
}

/** 저장된 값을 입력란에서 쓸 형식으로 바꾼다. */
export function toFormValues(fields: ClassField[], values: ObjectValues): ObjectValues {
  return Object.fromEntries(
    fields.map((field) => {
      const convert = (value: SingleValue): SingleValue => {
        if (field.dataType === 'NUMBER') return String(value)
        if (field.dataType === 'DATETIME') return toLocalInput(String(value))
        return value
      }
      const list = toList(values[field.code]).map(convert)
      return [field.code, field.multiple ? list : list[0]]
    }),
  )
}

/** 입력란의 값을 서버에 보낼 형식으로 바꾼다. 빈 값은 `null`로 보내 지운다. */
export function toRequestValues(fields: ClassField[], values: ObjectValues): Record<string, unknown> {
  return Object.fromEntries(
    fields.map((field) => {
      const convert = (value: SingleValue): unknown => {
        if (isLinked(value)) return value.id
        if (field.dataType !== 'DATETIME') return value
        const time = new Date(String(value))
        return Number.isNaN(time.getTime()) ? value : time.toISOString()
      }
      const list = toList(values[field.code]).filter((value) => value !== '').map(convert)
      return [field.code, field.multiple ? list : (list[0] ?? null)]
    }),
  )
}

/** 두 값이 화면에서 같은지 비교한다. */
export function sameValue(a: FieldValue | undefined, b: FieldValue | undefined) {
  const key = (value: FieldValue | undefined) =>
    JSON.stringify(toList(value).map((item) => (isLinked(item) ? item.id : item)))
  return key(a) === key(b)
}
