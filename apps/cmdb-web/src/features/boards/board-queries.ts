import { useQuery } from '@tanstack/react-query'
import { api } from '@/lib/api'
import { keys } from '@/lib/queries'
import type { Board, Post } from '@/lib/types'

/** 읽을 수 있는 게시판. */
export function useBoards() {
  return useQuery({ queryKey: keys.boards, queryFn: () => api.get<Board[]>('/boards') })
}

/** 글 하나. 부르면 서버가 읽은 사람으로 센다. */
export function usePost(id: string | undefined) {
  return useQuery({
    queryKey: keys.post(id ?? ''),
    queryFn: () => api.get<Post>(`/posts/${id}`),
    enabled: id !== undefined,
  })
}
