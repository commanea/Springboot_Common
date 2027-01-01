import { useQuery, useQueryClient } from '@tanstack/react-query'
import { Check } from 'lucide-react'
import { toast } from 'sonner'
import { ConfirmDialog, EmptyState, ErrorState, Loading, PageHeader } from '@/components/feedback'
import { Icon } from '@/components/icon'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { api } from '@/lib/api'
import { usePermissions } from '@/lib/permissions'
import { keys } from '@/lib/queries'
import type { Pack } from '@/lib/types'

/** 자산관리와 아이템관리처럼 미리 만들어 둔 구성을 설치하는 화면. */
export function PacksPage() {
  const { can } = usePermissions()
  const queryClient = useQueryClient()
  const packs = useQuery({ queryKey: keys.packs, queryFn: () => api.get<Pack[]>('/packs') })
  if (packs.isPending) return <Loading rows={2} />
  if (packs.isError) return <ErrorState error={packs.error} onRetry={packs.refetch} />
  return (
    <>
      <PageHeader title="기본 구성" description="업무에 필요한 개체유형, 공통 코드, 위젯을 한 번에 만듭니다. 설치한 뒤에는 자유롭게 고칠 수 있습니다." />
      {packs.data.length === 0 && <EmptyState title="설치할 수 있는 구성이 없습니다" />}
      <ul className="grid gap-4 lg:grid-cols-2">
        {packs.data.map((pack) => (
          <li key={pack.code} className="flex flex-col rounded-lg border bg-surface p-5">
            <h2 className="flex items-center gap-2 text-base font-semibold">
              <Icon name={pack.icon} className="size-5 shrink-0 text-primary" />
              {pack.name}
            </h2>
            <p className="mt-1.5 text-muted-foreground">{pack.description}</p>
            <ul aria-label="만드는 개체유형" className="mt-3 mb-4 flex flex-wrap gap-1.5">
              {pack.classes.map((name) => (
                <li key={name}>
                  <Badge variant="secondary">{name}</Badge>
                </li>
              ))}
            </ul>
            <div className="mt-auto flex h-9 items-center">
              {pack.installed ? (
                <span className="flex items-center gap-1.5 text-muted-foreground">
                  <Check className="size-4" aria-hidden />
                  설치됨
                </span>
              ) : (
                can('schema', 'CREATE') && (
                  <ConfirmDialog
                    trigger={<Button>설치</Button>}
                    title={`${pack.name} 구성을 설치할까요?`}
                    description="개체유형과 메뉴, 첫 화면의 위젯이 추가됩니다. 저장한 데이터는 바뀌지 않습니다."
                    actionLabel="설치"
                    onConfirm={async () => {
                      await api.post(`/packs/${pack.code}/install`)
                      toast.success(`${pack.name} 구성을 설치했습니다.`)
                      await queryClient.invalidateQueries()
                    }}
                  />
                )
              )}
            </div>
          </li>
        ))}
      </ul>
    </>
  )
}
