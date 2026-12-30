import { useMe } from './queries'
import type { Action, ClassDefinition, Me } from './types'

/** 권한에 직접 영향을 주어 보안 권한으로만 바꾸는 클래스. */
export const SENSITIVE_CLASSES = ['User', 'Role']

/** 서버와 같은 규칙으로 권한을 계산한다. 버튼을 숨기는 데만 쓰고 실제 검사는 서버가 한다. */
export function permissionsOf(me: Me) {
  const can = (resource: string, action: Action) =>
    me.administrator || me.grants.some((grant) => grant.resource === resource && grant.action === action)
  const canClass = (ciClass: Pick<ClassDefinition, 'code' | 'system'>, action: Action) => {
    const direct = can(`class:${ciClass.code}`, action)
    if (SENSITIVE_CLASSES.includes(ciClass.code)) {
      return can('security', action) || (direct && action === 'READ')
    }
    return direct || ((action === 'READ' || !ciClass.system) && can('class:*', action))
  }
  return { can, canClass }
}

/** 로그인한 사용자의 권한을 쓴다. */
export function usePermissions() {
  return permissionsOf(useMe())
}
