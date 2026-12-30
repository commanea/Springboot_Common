import { keepPreviousData, useQuery, useQueryClient } from '@tanstack/react-query'
import { api } from '@/lib/api'
import { usePermissions } from '@/lib/permissions'
import { keys } from '@/lib/queries'
import type { LoginSession, OwnSessions, Page } from '@/lib/types'

/** 조건에 맞는 모든 사용자의 세션. */
export function useSessions(query: string) {
  return useQuery({
    queryKey: [...keys.sessions, query],
    queryFn: ({ signal }) => api.get<Page<LoginSession>>(`/sessions?${query}`, signal),
    placeholderData: keepPreviousData,
  })
}

/** 자기 세션과 지금 쓰는 세션의 ID. */
export function useOwnSessions() {
  return useQuery({ queryKey: [...keys.sessions, 'own'], queryFn: () => api.get<OwnSessions>('/me/sessions') })
}

/** 권한이 있으면 다른 사용자의 세션을 끊는 함수를, 없으면 `undefined`를 돌려준다. */
export function useRevokeSession() {
  const { can } = usePermissions()
  const queryClient = useQueryClient()
  if (!can('security', 'UPDATE')) return undefined
  return async (session: LoginSession) => {
    await api.delete(`/sessions/${session.id}`)
    await queryClient.invalidateQueries({ queryKey: keys.sessions })
  }
}
