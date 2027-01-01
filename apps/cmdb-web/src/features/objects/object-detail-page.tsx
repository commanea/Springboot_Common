import { useQueryClient } from '@tanstack/react-query'
import { Link, useNavigate, useParams } from 'react-router'
import { toast } from 'sonner'
import { ConfirmDialog, EmptyState, ErrorState, Loading, PageHeader } from '@/components/feedback'
import { Button } from '@/components/ui/button'
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs'
import { GraphPanel } from '@/features/graph/graph-panel'
import { api } from '@/lib/api'
import { formatDateTime } from '@/lib/labels'
import { usePermissions } from '@/lib/permissions'
import { keys, useClasses, useMe, useObject } from '@/lib/queries'
import { AccountPanel } from './account-panel'
import { GrantsPanel } from './grants-panel'
import { HistoryPanel } from './history-panel'
import { PasswordResetButton } from './password-reset-button'
import { ReferencesPanel } from './references-panel'
import { ValueText } from './value-text'

/** 객체의 값, 연결, 이력을 보여 주는 상세 화면. */
export function ObjectDetailPage() {
  const { id } = useParams()
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const me = useMe()
  const { can, canClass } = usePermissions()
  const classes = useClasses()
  const object = useObject(id)
  if (classes.isError) return <ErrorState error={classes.error} onRetry={classes.refetch} />
  if (object.isError) return <ErrorState error={object.error} onRetry={object.refetch} />
  if (classes.isPending || object.isPending) return <Loading />

  const data = object.data
  const ciClass = classes.data.find((item) => item.definition.code === data.classCode)
  if (!ciClass) return <EmptyState title="볼 수 없는 개체유형입니다">조회 권한이 없습니다.</EmptyState>
  const { definition, fields } = ciClass
  const isRole = data.classCode === 'Role'
  const isUser = data.classCode === 'User'

  return (
    <>
      <PageHeader
        title={data.name}
        description={
          <>
            <Link to={`/objects/${data.classCode}`} className="hover:underline">
              {data.className}
            </Link>
            {' · '}
            {formatDateTime(data.updatedAt)}
            {data.updatedByName && ` ${data.updatedByName}`} 수정
          </>
        }
      >
        {isUser && can('security', 'UPDATE') && data.id !== me.id && <PasswordResetButton userId={data.id} name={data.name} />}
        {canClass(definition, 'DELETE') && (
          <ConfirmDialog
            trigger={
              <Button variant="outline" className="text-destructive">
                삭제
              </Button>
            }
            title={`${data.name}을(를) 삭제할까요?`}
            description="다른 객체가 참조하고 있으면 삭제할 수 없습니다. 삭제한 뒤에는 목록의 삭제한 항목에서 되살릴 수 있습니다."
            actionLabel="삭제"
            destructive
            onConfirm={async () => {
              await api.delete(`/objects/${data.id}?version=${data.version}`)
              navigate(`/objects/${data.classCode}`, { replace: true })
              queryClient.removeQueries({ queryKey: keys.object(data.id) })
              await queryClient.invalidateQueries()
              toast.success('삭제했습니다.')
            }}
          />
        )}
        {canClass(definition, 'UPDATE') && (
          <Button asChild>
            <Link to={`/objects/${data.classCode}/${data.id}/edit`}>수정</Link>
          </Button>
        )}
      </PageHeader>
      <Tabs defaultValue="values" key={data.id}>
        <TabsList>
          <TabsTrigger value="values">정보</TabsTrigger>
          {isRole && can('security', 'READ') && <TabsTrigger value="grants">권한</TabsTrigger>}
          {isUser && can('security', 'READ') && <TabsTrigger value="account">계정</TabsTrigger>}
          <TabsTrigger value="references">연결된 객체</TabsTrigger>
          <TabsTrigger value="graph">관계도</TabsTrigger>
          <TabsTrigger value="history">변경 이력</TabsTrigger>
        </TabsList>
        <TabsContent value="values">
          <dl className="divide-y rounded-lg border bg-surface">
            {fields.map((field) => (
              <div key={field.id} className="grid gap-1 px-5 py-3 sm:grid-cols-[10rem_1fr] sm:gap-4">
                <dt className="text-muted-foreground">{field.name}</dt>
                <dd className="min-w-0">
                  <ValueText field={field} value={data.values[field.code]} />
                </dd>
              </div>
            ))}
          </dl>
        </TabsContent>
        <TabsContent value="grants">
          <GrantsPanel roleId={data.id} />
        </TabsContent>
        <TabsContent value="account">
          <AccountPanel userId={data.id} name={data.name} />
        </TabsContent>
        <TabsContent value="references">
          <ReferencesPanel objectId={data.id} />
        </TabsContent>
        <TabsContent value="graph">
          <GraphPanel objectId={data.id} />
        </TabsContent>
        <TabsContent value="history">
          <HistoryPanel objectId={data.id} fields={fields} />
        </TabsContent>
      </Tabs>
    </>
  )
}
