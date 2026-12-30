import { useMe } from './queries'
import type { Action, ClassDefinition, ClassField, Me } from './types'

/** 클래스 권한 대신 전용 자원으로 바꾸는 클래스와 그 자원. 클래스 권한으로는 조회만 할 수 있다. */
export const DEDICATED_RESOURCES: Record<string, string | undefined> = {
  User: 'security',
  Role: 'security',
  Board: 'board',
  Post: 'board',
  Comment: 'board',
}

/** 서버와 같은 규칙으로 권한을 계산한다. 버튼을 숨기는 데만 쓰고 실제 검사는 서버가 한다. */
export function permissionsOf(me: Me) {
  const can = (resource: string, action: Action) =>
    me.administrator || me.grants.some((grant) => grant.resource === resource && grant.action === action)
  const canClass = (ciClass: Pick<ClassDefinition, 'code' | 'system'>, action: Action) => {
    const direct = can(`class:${ciClass.code}`, action)
    const dedicated = DEDICATED_RESOURCES[ciClass.code]
    if (dedicated) {
      return can(dedicated, action) || (direct && action === 'READ')
    }
    return direct || ((action === 'READ' || !ciClass.system) && can('class:*', action))
  }
  /** 제한한 항목을 고치려면 볼 수도 있어야 한다. 볼 수 없는 항목은 서버가 클래스에서 빼고 준다. */
  const canField = (field: Pick<ClassField, 'id' | 'restricted'>, action: 'READ' | 'UPDATE') =>
    !field.restricted || (can(`field:${field.id}`, 'READ') && can(`field:${field.id}`, action))
  return { can, canClass, canField }
}

/** 로그인한 사용자의 권한을 쓴다. */
export function usePermissions() {
  return permissionsOf(useMe())
}
