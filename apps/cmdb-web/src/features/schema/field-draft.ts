import type { ClassField, DataType } from '@/lib/types'

/** 켜고 끄는 항목의 옵션. */
export const FIELD_FLAGS = [
  { name: 'title', label: '대표' },
  { name: 'required', label: '필수' },
  { name: 'unique', label: '중복 금지' },
  { name: 'multiple', label: '여러 값' },
  { name: 'searchable', label: '검색' },
  { name: 'listed', label: '목록' },
  { name: 'restricted', label: '제한' },
] as const

/** 옵션의 이름. */
export type FieldFlag = (typeof FIELD_FLAGS)[number]['name']

/** 화면에서 고치고 있는 항목. */
export interface FieldDraft extends Record<FieldFlag, boolean> {
  /** 화면에서만 쓰는 구분 값. */
  key: string
  id: string | null
  code: string
  name: string
  system: boolean
  attribute: { id: string; name: string; dataType: DataType } | null
}

/** 새 항목을 만든다. */
export function emptyField(flags: Partial<Record<FieldFlag, boolean>> = {}): FieldDraft {
  return {
    key: crypto.getRandomValues(new Uint32Array(2)).join('-'),
    id: null,
    code: '',
    name: '',
    system: false,
    attribute: null,
    title: false,
    required: false,
    unique: false,
    multiple: false,
    searchable: false,
    listed: false,
    restricted: false,
    ...flags,
  }
}

/** 저장된 항목을 고칠 수 있는 형식으로 바꾼다. */
export function toDraft(field: ClassField): FieldDraft {
  const { id, code, name, system, title, required, unique, multiple, searchable, listed, restricted } = field
  const attribute = { id: field.attributeId, name: field.attributeName, dataType: field.dataType }
  return { key: id, id, code, name, system, title, required, unique, multiple, searchable, listed, restricted, attribute }
}

/** 서버에 보낼 형식으로 바꾼다. */
export function toRequest({ key: _key, system: _system, attribute, ...field }: FieldDraft) {
  return { ...field, attributeId: attribute?.id ?? '' }
}

/** 자료형과 다른 옵션에 따라 켤 수 있는지 확인한다. 규칙은 서버의 명세와 같다. */
export function canEnable(field: FieldDraft, flag: FieldFlag): boolean {
  const type = field.attribute?.dataType
  switch (flag) {
    case 'title':
      return type === undefined || type === 'TEXT'
    case 'searchable':
      return type === undefined || type === 'TEXT' || type === 'RICH_TEXT'
    case 'unique':
      return !field.multiple && (type === undefined || ['TEXT', 'NUMBER', 'DATE', 'DATETIME'].includes(type))
    case 'multiple':
      return !field.title && !field.unique
    case 'required':
      return !field.title && !field.restricted
    case 'restricted':
      return !field.title && !field.required
    default:
      return true
  }
}

/** 옵션을 바꾼다. 대표 항목은 필수이면서 값이 하나여야 한다. */
export function setFlag(field: FieldDraft, flag: FieldFlag, value: boolean): FieldDraft {
  const next = { ...field, [flag]: value }
  return flag === 'title' && value ? { ...next, required: true, multiple: false } : next
}

/** 속성을 바꾸고, 새 자료형에 쓸 수 없는 옵션은 끈다. */
export function setAttribute(field: FieldDraft, attribute: FieldDraft['attribute']): FieldDraft {
  const next = { ...field, attribute, name: field.name || (attribute?.name ?? '') }
  for (const { name } of FIELD_FLAGS) {
    if (name !== 'required' && next[name] && !canEnable(next, name)) next[name] = false
  }
  return next
}
