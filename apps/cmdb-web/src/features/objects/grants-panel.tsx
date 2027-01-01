import { useQuery, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { toast } from 'sonner'
import { ErrorState, Loading } from '@/components/feedback'
import { Button } from '@/components/ui/button'
import { Checkbox } from '@/components/ui/checkbox'
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from '@/components/ui/table'
import { api } from '@/lib/api'
import { ACTION_LABELS } from '@/lib/labels'
import { DEDICATED_RESOURCES, usePermissions } from '@/lib/permissions'
import { useClasses } from '@/lib/queries'
import type { Action, Grant } from '@/lib/types'

const ACTIONS = Object.keys(ACTION_LABELS) as Action[]
const toKey = (grant: Grant) => `${grant.resource} ${grant.action}`
const toGrant = (key: string): Grant => {
  const [resource, action] = key.split(' ')
  return { resource, action: action as Action }
}

interface Row {
  resource: string
  name: string
  description?: string
  /** 줄 수 있는 동작. 없으면 모두 줄 수 있다. */
  actions?: Action[]
}

/** 역할에 자원별 권한을 주는 표. */
export function GrantsPanel({ roleId }: { roleId: string }) {
  const grants = useQuery({
    queryKey: ['grants', roleId],
    queryFn: () => api.get<{ grants: Grant[] }>(`/roles/${roleId}/grants`),
  })
  if (grants.isPending) return <Loading />
  if (grants.isError) return <ErrorState error={grants.error} onRetry={grants.refetch} />
  if (grants.data.grants.some((grant) => grant.resource === '*')) {
    return <p className="rounded-lg border bg-surface p-5">관리자 역할은 모든 권한을 가지며 바꿀 수 없습니다.</p>
  }
  return <GrantsTable key={grants.dataUpdatedAt} roleId={roleId} saved={grants.data.grants} />
}

function GrantsTable({ roleId, saved }: { roleId: string; saved: Grant[] }) {
  const queryClient = useQueryClient()
  const { can } = usePermissions()
  const classes = useClasses().data ?? []
  const [selected, setSelected] = useState(() => new Set(saved.map(toKey)))
  const [pending, setPending] = useState(false)
  const editable = can('security', 'UPDATE')
  const rows: Row[] = [
    { resource: 'class:*', name: '모든 업무 개체유형', description: '시스템 개체유형은 조회만, 사용자, 역할, 게시판은 제외' },
    { resource: 'schema', name: '데이터 모델', description: '속성과 개체유형' },
    { resource: 'security', name: '보안', description: '사용자, 역할, 권한, 비밀번호 발급' },
    { resource: 'board', name: '게시판 관리', description: '게시판, 남의 글과 댓글, 공지' },
    { resource: 'audit', name: '감사 기록', description: '조회만', actions: ['READ'] },
    ...classes.flatMap(({ definition, fields }): Row[] => [
      {
        resource: `class:${definition.code}`,
        name: definition.name,
        actions: definition.code in DEDICATED_RESOURCES ? ['READ'] : undefined,
      },
      ...fields
        .filter((field) => field.restricted && field.classCode === definition.code)
        .map((field): Row => ({
          resource: `field:${field.id}`,
          name: `${definition.name}의 ${field.name}`,
          description: '제한한 항목',
          actions: ['READ', 'UPDATE'],
        })),
    ]),
  ]
  const toggle = (key: string, checked: boolean) => {
    const next = new Set(selected)
    if (checked) next.add(key)
    else next.delete(key)
    setSelected(next)
  }
  const save = async () => {
    setPending(true)
    try {
      await api.put(`/roles/${roleId}/grants`, { grants: [...selected].map(toGrant) })
      await queryClient.invalidateQueries()
      toast.success('권한을 저장했습니다.')
    } catch (error) {
      toast.error((error as Error).message)
    } finally {
      setPending(false)
    }
  }
  return (
    <>
      <Table className="min-w-[36rem]">
        <TableHeader>
          <TableRow>
            <TableHead>대상</TableHead>
            {ACTIONS.map((action) => (
              <TableHead key={action} className="w-20 text-center">
                {ACTION_LABELS[action]}
              </TableHead>
            ))}
          </TableRow>
        </TableHeader>
        <TableBody>
          {rows.map((row) => (
            <TableRow key={row.resource}>
              <TableCell>
                {row.name}
                {row.description && <span className="ml-2 text-xs text-muted-foreground">{row.description}</span>}
              </TableCell>
              {ACTIONS.map((action) => {
                const key = toKey({ resource: row.resource, action })
                return (
                  <TableCell key={action} className="text-center">
                    {(!row.actions || row.actions.includes(action)) && (
                      <Checkbox
                        aria-label={`${row.name} ${ACTION_LABELS[action]}`}
                        disabled={!editable}
                        checked={selected.has(key)}
                        onCheckedChange={(checked) => toggle(key, checked === true)}
                      />
                    )}
                  </TableCell>
                )
              })}
            </TableRow>
          ))}
        </TableBody>
      </Table>
      {editable && (
        <div className="mt-4 flex justify-end">
          <Button disabled={pending} onClick={save}>
            권한 저장
          </Button>
        </div>
      )}
    </>
  )
}
