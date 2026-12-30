/** 속성의 자료형. */
export type DataType =
  | 'TEXT'
  | 'LONG_TEXT'
  | 'NUMBER'
  | 'BOOLEAN'
  | 'DATE'
  | 'DATETIME'
  | 'FILE'
  | 'CODE'
  | 'CLASS'

/** 권한의 동작. */
export type Action = 'READ' | 'CREATE' | 'UPDATE' | 'DELETE'

/** 목록의 한 페이지. */
export interface Page<T> {
  items: T[]
  total: number
  page: number
  size: number
}

/** 자원 하나에 대한 동작 하나의 허용. */
export interface Grant {
  resource: string
  action: Action
}

/** 로그인한 사용자. */
export interface Me {
  id: string
  loginId: string
  name: string
  mustChangePassword: boolean
  administrator: boolean
  grants: Grant[]
}

/** 메뉴 하나. */
export interface MenuItem {
  id: string
  name: string
  path: string | null
  icon: string | null
  parentId: string | null
}

/** 고를 수 있는 공통 코드. */
export interface CodeItem {
  id: string
  name: string
  value: string
}

/** 속성의 제약. */
export interface Constraints {
  dataType: DataType
  refClassCode: string | null
  codeGroup: string | null
  maxLength: number | null
  minValue: number | null
  maxValue: number | null
  pattern: string | null
}

/** 속성. */
export interface Attribute extends Constraints {
  id: string
  code: string
  name: string
  description: string | null
  system: boolean
  version: number
}

/** 클래스의 항목. */
export interface ClassField extends Constraints {
  id: string
  classCode: string
  code: string
  name: string
  title: boolean
  required: boolean
  unique: boolean
  multiple: boolean
  searchable: boolean
  listed: boolean
  system: boolean
  attributeId: string
  attributeName: string
}

/** 클래스의 기본 정보. */
export interface ClassDefinition {
  id: string
  code: string
  name: string
  description: string | null
  icon: string | null
  abstractClass: boolean
  system: boolean
  sortOrder: number
  version: number
}

/** 클래스와 물려받은 것을 포함한 모든 항목. */
export interface CiClass {
  definition: ClassDefinition
  parentCode: string | null
  fields: ClassField[]
}

/** 다른 객체를 가리키는 값. */
export interface Reference {
  id: string
  name: string
  classCode?: string
}

/** 파일 값. */
export interface FileRef {
  id: string
  name: string
  contentType: string
  size: number
}

/** 항목 하나의 값. */
export type SingleValue = string | number | boolean | Reference | FileRef
/** 항목의 값. 여러 값이면 배열이다. */
export type FieldValue = SingleValue | SingleValue[]
/** 항목 코드별 값. */
export type ObjectValues = Record<string, FieldValue | undefined>

/** 객체. */
export interface CiObject {
  id: string
  classCode: string
  className: string
  name: string
  version: number
  createdAt: string
  createdByName: string | null
  updatedAt: string
  updatedByName: string | null
  values: ObjectValues
}

/** 변경 이력. */
export interface ObjectHistory {
  id: string
  action: 'CREATE' | 'UPDATE' | 'DELETE'
  version: number
  changedAt: string
  changedByName: string | null
  values: ObjectValues
}

/** 이 객체를 가리키는 다른 객체. */
export interface ObjectReference {
  id: string
  name: string
  classCode: string
  className: string
  fieldName: string
}
