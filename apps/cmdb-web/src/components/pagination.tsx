import { ChevronLeft, ChevronRight } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { formatNumber } from '@/lib/labels'
import type { Page } from '@/lib/types'

/** 목록 아래의 전체 개수와 페이지 이동. */
export function Pagination({ page, onChange }: { page: Page<unknown>; onChange: (page: number) => void }) {
  const last = Math.max(0, Math.ceil(page.total / page.size) - 1)
  return (
    <nav aria-label="페이지" className="mt-3 flex items-center justify-between text-muted-foreground">
      <span className="tabular-nums">전체 {formatNumber(page.total)}건</span>
      {last > 0 && (
        <div className="flex items-center gap-1">
          <Button variant="ghost" size="icon-sm" aria-label="이전 페이지" disabled={page.page === 0} onClick={() => onChange(page.page - 1)}>
            <ChevronLeft />
          </Button>
          <span className="px-1 tabular-nums">
            {page.page + 1} / {last + 1}
          </span>
          <Button variant="ghost" size="icon-sm" aria-label="다음 페이지" disabled={page.page >= last} onClick={() => onChange(page.page + 1)}>
            <ChevronRight />
          </Button>
        </div>
      )}
    </nav>
  )
}
