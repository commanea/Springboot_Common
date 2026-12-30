import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { toast } from 'sonner'
import { api } from '@/lib/api'
import { moveSibling } from '@/lib/ordering'
import { keys } from '@/lib/queries'
import type { CiClass, CiObject } from '@/lib/types'

/** `parent`와 `sortOrder` 항목이 있어 계층으로 볼 수 있는 클래스인지 확인한다. */
export function isTreeClass({ definition, fields }: CiClass) {
  const parent = fields.find((field) => field.code === 'parent')
  const order = fields.find((field) => field.code === 'sortOrder')
  return parent?.refClassCode === definition.code && !parent.multiple && order?.dataType === 'NUMBER' && !order.multiple
}

interface AllObjectsOptions {
  /** `항목:연산:값` 형식의 조건. */
  filter?: string
  sort?: string
  enabled?: boolean
}

/** 클래스의 모든 객체를 순서대로 받는다. */
export function useAllObjects(classCode: string, { filter, sort = 'sortOrder', enabled = true }: AllObjectsOptions = {}) {
  const query = new URLSearchParams({ sort, ...(filter && { filter }) }).toString()
  return useQuery({
    queryKey: [...keys.objects, classCode, 'all', query],
    queryFn: ({ signal }) => api.get<CiObject[]>(`/classes/${classCode}/objects/all?${query}`, signal),
    enabled,
  })
}

/** 형제 안에서 순서를 바꾸는 기능. 저장하는 동안에는 `isPending`이 참이다. */
export function useReorder() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({ siblings, index, step }: { siblings: CiObject[]; index: number; step: number }) =>
      api.put<CiObject[]>('/objects', { items: moveSibling(siblings, index, step) }),
    onError: (error) => toast.error(error.message),
    // 실패했을 때도 다른 사람이 바꾼 순서를 새로 받는다.
    onSettled: () =>
      Promise.all(
        [keys.objects, keys.menus, keys.codes, ['object']].map((queryKey) => queryClient.invalidateQueries({ queryKey })),
      ),
  })
}
