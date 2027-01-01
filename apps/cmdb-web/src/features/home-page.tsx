import { Plus } from 'lucide-react'
import { useState } from 'react'
import { Link } from 'react-router'
import { EmptyState, ErrorState, Loading, PageHeader } from '@/components/feedback'
import { Icon } from '@/components/icon'
import { Button } from '@/components/ui/button'
import { Dashboard } from '@/features/dashboard/dashboard'
import { WIDGET_CLASS } from '@/features/dashboard/widget-class'
import { WidgetDialog } from '@/features/dashboard/widget-dialog'
import { usePermissions } from '@/lib/permissions'
import { useClasses, useMe } from '@/lib/queries'

/** 첫 화면. 위젯과 볼 수 있는 업무 클래스를 보여 주고, 없으면 만드는 방법을 안내한다. */
export function HomePage() {
  const me = useMe()
  const classes = useClasses()
  const { can, canClass } = usePermissions()
  const [adding, setAdding] = useState(false)
  if (classes.isPending) return <Loading />
  if (classes.isError) return <ErrorState error={classes.error} onRetry={classes.refetch} />
  const business = classes.data.filter(({ definition }) => !definition.system && canClass(definition, 'READ'))
  return (
    <>
      <PageHeader title={`${me.name}님, 안녕하세요`}>
        {canClass(WIDGET_CLASS, 'CREATE') && (
          <Button variant="outline" onClick={() => setAdding(true)}>
            <Plus />
            위젯 추가
          </Button>
        )}
      </PageHeader>
      <Dashboard />
      {adding && <WidgetDialog onClose={() => setAdding(false)} />}
      {business.length === 0 ? (
        <EmptyState title="아직 업무 데이터가 없습니다">
          {can('schema', 'CREATE') ? (
            <>
              <p>자산관리나 아이템관리 구성을 설치하거나, 관리할 대상을 개체유형으로 직접 만드세요.</p>
              <div className="mt-4 flex flex-wrap justify-center gap-2">
                <Button asChild>
                  <Link to="/packs">기본 구성 설치</Link>
                </Button>
                <Button asChild variant="outline">
                  <Link to="/classes/new">개체유형 만들기</Link>
                </Button>
              </div>
            </>
          ) : (
            '관리자에게 개체유형 조회 권한을 요청하세요.'
          )}
        </EmptyState>
      ) : (
        <section aria-labelledby="business-classes" className="mt-8 first:mt-0">
          <h2 id="business-classes" className="mb-3 text-base font-semibold">
            업무 데이터
          </h2>
          <ul className="grid gap-3 sm:grid-cols-2 xl:grid-cols-4">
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
        </section>
      )}
    </>
  )
}
