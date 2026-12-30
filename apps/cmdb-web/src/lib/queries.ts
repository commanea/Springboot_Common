import { useQuery, useSuspenseQuery } from '@tanstack/react-query'
import { api } from './api'
import type { CiClass, CiObject, CodeItem, Me, MenuItem } from './types'

/** 조회의 이름. 저장한 뒤 새로 받을 조회를 고를 때 쓴다. */
export const keys = {
  me: ['me'] as const,
  menus: ['menus'] as const,
  classes: ['classes'] as const,
  attributes: ['attributes'] as const,
  codes: ['codes'] as const,
  sessions: ['sessions'] as const,
  objects: ['objects'] as const,
  boards: ['boards'] as const,
  posts: ['posts'] as const,
  post: (id: string) => ['post', id] as const,
  comments: ['comments'] as const,
  dashboard: ['dashboard'] as const,
  packs: ['packs'] as const,
  twoFactor: ['two-factor'] as const,
  object: (id: string) => ['object', id] as const,
}

/** 로그인한 사용자. 로그인한 화면에서만 쓴다. */
export function useMe() {
  return useSuspenseQuery({ queryKey: keys.me, queryFn: () => api.get<Me>('/me'), staleTime: Infinity }).data
}

/** 볼 수 있는 메뉴. */
export function useMenus() {
  return useQuery({ queryKey: keys.menus, queryFn: () => api.get<MenuItem[]>('/me/menus') })
}

/** 볼 수 있는 모든 클래스. */
export function useClasses() {
  return useQuery({ queryKey: keys.classes, queryFn: () => api.get<CiClass[]>('/classes') })
}

/** 객체 하나. */
export function useObject(id: string | undefined) {
  return useQuery({
    queryKey: keys.object(id ?? ''),
    queryFn: () => api.get<CiObject>(`/objects/${id}`),
    enabled: id !== undefined,
  })
}

/** 그룹의 공통 코드. */
export function useCodes(groupCode: string | null) {
  return useQuery({
    queryKey: [...keys.codes, groupCode],
    queryFn: () => api.get<CodeItem[]>(`/codes/${groupCode}`),
    enabled: groupCode !== null,
  })
}

/** 클래스와 모든 하위 클래스를 찾는다. */
export function withDescendants(classes: CiClass[], code: string): CiClass[] {
  const self = classes.filter((item) => item.definition.code === code)
  const children = classes.filter((item) => item.parentCode === code)
  return [...self, ...children.flatMap((child) => withDescendants(classes, child.definition.code))]
}
