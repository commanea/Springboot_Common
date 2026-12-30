/** 속성의 자료형. */
export type DataType =
  | 'TEXT'
  | 'LONG_TEXT'
  | 'RICH_TEXT'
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
  mustSetUpTwoFactor: boolean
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
  /** 따로 권한을 받은 역할만 보고 고친다. */
  restricted: boolean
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
  /** 조회할 때마다 감사 기록을 남긴다. */
  readAudited: boolean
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

/** 접속 중인 로그인 세션. */
export interface LoginSession {
  id: string
  userId: string
  userName: string
  createdAt: string
  lastUsedAt: string
  expiresAt: string
  clientIp: string | null
  userAgent: string | null
}

/** 자기 세션의 목록. */
export interface OwnSessions {
  currentId: string
  items: LoginSession[]
}

/** 계정의 상태. */
export interface AccountStatus {
  passwordIssued: boolean
  mustChangePassword: boolean
  lockedUntil: string | null
  lastLoginAt: string | null
  twoFactorEnabled: boolean
  /** 오래 로그인하지 않아 멈춘 계정. */
  dormant: boolean
}

/** 삭제한 객체. */
export interface DeletedObject {
  id: string
  classCode: string
  name: string
  deletedAt: string
  deletedByName: string | null
}

/** 본인의 2단계 인증 상태. */
export interface TwoFactorStatus {
  /** 서버에서 쓸 수 있는지 여부. */
  available: boolean
  enabled: boolean
  required: boolean
  recoveryCodesLeft: number
}

/** 감사 기록에 남는 사건. */
export type AuditEvent =
  | 'LOGIN'
  | 'LOGOUT'
  | 'TOKEN_REUSE'
  | 'PASSWORD_CHANGE'
  | 'PASSWORD_RESET'
  | 'ACCESS_DENIED'
  | 'GRANT_CHANGE'
  | 'SESSION_REVOKE'
  | 'ACCOUNT_UNLOCK'
  | 'CREATE'
  | 'UPDATE'
  | 'DELETE'
  | 'INSTALL'
  | 'EXPORT'
  | 'IMPORT'
  | 'TWO_FACTOR_ENABLE'
  | 'TWO_FACTOR_DISABLE'
  | 'VIEW'
  | 'DOWNLOAD'
  | 'RESTORE'

/** 감사 기록 한 건. */
export interface AuditEntry {
  id: string
  occurredAt: string
  eventType: AuditEvent
  success: boolean
  actorId: string | null
  actorName: string | null
  clientIp: string | null
  targetType: string | null
  targetId: string | null
  targetName: string | null
  detail: string | null
}

/** 게시판과 요청한 사용자가 할 수 있는 일. */
export interface Board {
  id: string
  name: string
  description: string | null
  enabled: boolean
  writable: boolean
  commentable: boolean
  attachable: boolean
  moderator: boolean
}

/** 목록에 보이는 글. */
export interface PostSummary {
  id: string
  title: string
  notice: boolean
  authorName: string | null
  createdAt: string
  views: number
  comments: number
  files: number
}

/** 글. */
export interface Post {
  id: string
  board: Board
  title: string
  content: string
  notice: boolean
  files: FileRef[]
  authorName: string | null
  createdAt: string
  updatedAt: string
  version: number
  views: number
  editable: boolean
  deletable: boolean
}

/** 댓글. */
export interface Comment {
  id: string
  content: string
  authorName: string | null
  createdAt: string
  version: number
  editable: boolean
  deletable: boolean
}

/** 한 번에 설치하는 기본 구성. */
export interface Pack {
  code: string
  name: string
  description: string
  icon: string
  /** 만드는 클래스의 이름. */
  classes: string[]
  installed: boolean
}

/** 관계도의 객체. */
export interface GraphNode {
  id: string
  name: string
  classCode: string
  className: string
  icon: string | null
  /** 가운데 객체에서 떨어진 단계. */
  depth: number
}

/** 관계도의 연결. `from`이 `to`를 가리킨다. */
export interface GraphEdge {
  from: string
  to: string
  fieldName: string
}

/** 객체의 관계도. 첫 번째 객체가 가운데이다. */
export interface Graph {
  nodes: GraphNode[]
  edges: GraphEdge[]
  truncated: boolean
}

/** 위젯의 모양. */
export type WidgetViewType = 'NUMBER' | 'BAR' | 'RECENT' | 'DUE' | 'SHORTAGE'

/** 막대 하나. 값이 없는 객체와 나머지는 `label`과 `key`가 없다. */
export interface WidgetBar {
  label: string | null
  key: string | null
  rest: boolean
  value: number
}

/** 날짜나 기준값을 살핀 결과. */
export interface WidgetWatch {
  field: string
  fieldName: string
  limitName: string | null
  /** 살핀 기간. 목록의 조건에 그대로 쓴다. 기준값을 살폈으면 `null`이다. */
  from: string | null
  until: string | null
  items: { id: string; classCode: string; name: string; value: string; limit: string | null }[]
}

/** 계산한 위젯. */
export interface Widget {
  id: string
  name: string
  view: WidgetViewType
  classCode: string
  className: string
  /** 나눈 항목의 코드. 하위 클래스별이면 `null`이다. */
  groupField: string | null
  /** 합계를 낸 항목의 이름. 객체를 세었으면 `null`이다. */
  sumName: string | null
  total: number
  bars: WidgetBar[]
  recent: { id: string; classCode: string; name: string; updatedAt: string; updatedByName: string | null }[]
  /** 살핀 결과. 알림이 아니면 `null`이다. */
  watch: WidgetWatch | null
}

/** 엑셀을 가져온 결과. */
export interface ImportResult {
  saved: boolean
  created: number
  updated: number
  unchanged: number
  errors: { row: number; column: string | null; message: string }[]
}
