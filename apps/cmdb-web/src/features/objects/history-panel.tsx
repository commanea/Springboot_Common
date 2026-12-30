import { useInfiniteQuery } from '@tanstack/react-query'
import { ErrorState, Loading } from '@/components/feedback'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { api } from '@/lib/api'
import { ACTION_LABELS, formatDateTime, formatNumber } from '@/lib/labels'
import { keys } from '@/lib/queries'
import type { ClassField, FieldValue, ObjectHistory, Page } from '@/lib/types'
import { isLinked, sameValue, toList } from '@/lib/values'

/** 지워진 파일이나 객체일 수 있으므로 이력의 값은 링크 없이 글로만 보여 준다. */
function plainText(field: ClassField, value: FieldValue | undefined) {
  const texts = toList(value).map((item) => {
    if (isLinked(item)) return item.name
    if (field.dataType === 'BOOLEAN') return item ? '예' : '아니오'
    if (field.dataType === 'NUMBER') return formatNumber(Number(item))
    return field.dataType === 'DATETIME' ? formatDateTime(String(item)) : String(item)
  })
  return texts.join(', ') || '없음'
}

/** 바로 전 버전과 달라진 항목만 보여 주는 변경 이력. */
export function HistoryPanel({ objectId, fields }: { objectId: string; fields: ClassField[] }) {
  const history = useInfiniteQuery({
    queryKey: [...keys.object(objectId), 'history'],
    queryFn: ({ pageParam }) => api.get<Page<ObjectHistory>>(`/objects/${objectId}/history?page=${pageParam}`),
    initialPageParam: 0,
    getNextPageParam: (last) => ((last.page + 1) * last.size < last.total ? last.page + 1 : undefined),
  })
  if (history.isPending) return <Loading rows={3} />
  if (history.isError) return <ErrorState error={history.error} onRetry={history.refetch} />
  const entries = history.data.pages.flatMap((page) => page.items)
  return (
    <>
      <ol className="space-y-3">
        {entries.map((entry, index) => {
          const previous = entries[index + 1]
          const changed = fields.filter((field) => !sameValue(entry.values[field.code], previous?.values[field.code]))
          return (
            <li key={entry.id} className="rounded-lg border bg-surface p-4">
              <p className="flex flex-wrap items-center gap-2">
                <Badge variant={entry.action === 'UPDATE' ? 'secondary' : 'default'}>{ACTION_LABELS[entry.action]}</Badge>
                <span className="font-medium">{entry.changedByName ?? '시스템'}</span>
                <time dateTime={entry.changedAt} className="text-muted-foreground">
                  {formatDateTime(entry.changedAt)}
                </time>
              </p>
              {previous && (
                <dl className="mt-3 space-y-1.5">
                  {changed.length === 0 && <p className="text-muted-foreground">바뀐 값이 없습니다.</p>}
                  {changed.map((field) => (
                    <div key={field.id} className="grid gap-1 sm:grid-cols-[10rem_1fr] sm:gap-4">
                      <dt className="text-muted-foreground">{field.name}</dt>
                      <dd className="min-w-0">
                        <del className="mr-2 text-muted-foreground">{plainText(field, previous.values[field.code])}</del>
                        <ins className="no-underline">{plainText(field, entry.values[field.code])}</ins>
                      </dd>
                    </div>
                  ))}
                </dl>
              )}
            </li>
          )
        })}
      </ol>
      {history.hasNextPage && (
        <Button variant="outline" className="mt-3" disabled={history.isFetchingNextPage} onClick={() => history.fetchNextPage()}>
          이전 이력 더 보기
        </Button>
      )}
    </>
  )
}
