import { Link } from 'react-router'
import { EmptyState, ErrorState, Loading, PageHeader } from '@/components/feedback'
import { Icon } from '@/components/icon'
import { Button } from '@/components/ui/button'
import { usePermissions } from '@/lib/permissions'
import { useClasses, useMe } from '@/lib/queries'

/** 첫 화면. 볼 수 있는 업무 클래스로 바로 가거나, 없으면 만드는 방법을 안내한다. */
export function HomePage() {
  const me = useMe()
  const classes = useClasses()
  const { can, canClass } = usePermissions()
  if (classes.isPending) return <Loading />
  if (classes.isError) return <ErrorState error={classes.error} onRetry={classes.refetch} />
  const business = classes.data.filter(({ definition }) => !definition.system && canClass(definition, 'READ'))
  return (
    <>
      <PageHeader title={`${me.name}님, 안녕하세요`} description="관리할 데이터를 고르세요." />
      {business.length === 0 ? (
        <EmptyState title="아직 업무 데이터가 없습니다">
          {can('schema', 'CREATE') ? (
            <>
              <p>자산이나 아이템처럼 관리할 대상을 클래스로 만들면 메뉴에 나타납니다.</p>
              <Button asChild className="mt-4">
                <Link to="/classes/new">클래스 만들기</Link>
              </Button>
            </>
          ) : (
            '관리자에게 클래스 조회 권한을 요청하세요.'
          )}
        </EmptyState>
      ) : (
        <ul className="grid gap-3 sm:grid-cols-2 xl:grid-cols-3">
          {business.map(({ definition }) => (
            <li key={definition.id}>
              <Link
                to={`/objects/${definition.code}`}
                className="flex h-full items-start gap-3 rounded-lg border bg-surface p-4 outline-none hover:border-ring focus-visible:ring-2 focus-visible:ring-ring"
              >
                <Icon name={definition.icon} className="mt-0.5 size-5 shrink-0 text-primary" />
                <span className="min-w-0">
                  <span className="block font-medium">{definition.name}</span>
                  {definition.description && <span className="mt-0.5 block text-muted-foreground">{definition.description}</span>}
                </span>
              </Link>
            </li>
          ))}
        </ul>
      )}
    </>
  )
}
