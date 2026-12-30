import { useQuery } from '@tanstack/react-query'
import { ChevronDownIcon } from 'lucide-react'
import { type ReactNode, useDeferredValue, useState } from 'react'
import { Input } from '@/components/ui/input'
import { Popover, PopoverContent, PopoverTrigger } from '@/components/ui/popover'
import { api } from '@/lib/api'
import type { Page } from '@/lib/types'
import { cn } from '@/lib/utils'

interface Item {
  id: string
  name: string
}

interface AsyncPickerProps<T extends Item> {
  /** 검색어와 개수를 붙여 부를 목록 주소. */
  path: string
  queryKey: readonly unknown[]
  /** 고른 것의 이름. */
  label?: string
  placeholder: string
  onSelect: (item: T) => void
  /** 목록에서 이름 옆에 보일 내용. */
  renderDetail?: (item: T) => ReactNode
  disabled?: boolean
  id?: string
  ariaLabel?: string
  invalid?: boolean
}

/** 서버에서 찾아 하나를 고르는 입력란. 목록이 많아도 앞의 20개만 받는다. */
export function AsyncPicker<T extends Item>(props: AsyncPickerProps<T>) {
  const [open, setOpen] = useState(false)
  return (
    <Popover open={open} onOpenChange={setOpen}>
      <PopoverTrigger
        id={props.id}
        aria-label={props.ariaLabel}
        aria-invalid={props.invalid}
        disabled={props.disabled}
        className={cn(
          'flex h-9 w-full items-center justify-between gap-2 rounded-md border border-input bg-surface px-3 text-left text-sm outline-none focus-visible:border-ring focus-visible:ring-2 focus-visible:ring-ring/40 disabled:bg-muted disabled:text-muted-foreground aria-invalid:border-destructive',
          !props.label && 'text-muted-foreground',
        )}
      >
        <span className="truncate">{props.label ?? props.placeholder}</span>
        <ChevronDownIcon className="size-4 shrink-0 opacity-60" />
      </PopoverTrigger>
      <PopoverContent className="w-80 p-2">
        <PickerList
          {...props}
          onSelect={(item: T) => {
            props.onSelect(item)
            setOpen(false)
          }}
        />
      </PopoverContent>
    </Popover>
  )
}

function PickerList<T extends Item>({ path, queryKey, onSelect, renderDetail }: AsyncPickerProps<T>) {
  const [keyword, setKeyword] = useState('')
  const deferred = useDeferredValue(keyword.trim())
  const separator = path.includes('?') ? '&' : '?'
  const { data, error, isPending } = useQuery({
    queryKey: [...queryKey, 'picker', path, deferred],
    queryFn: ({ signal }) =>
      api.get<Page<T>>(`${path}${separator}size=20&keyword=${encodeURIComponent(deferred)}`, signal),
  })
  const message = error?.message ?? (isPending ? '불러오는 중' : data?.items.length === 0 ? '찾은 결과가 없습니다.' : null)
  return (
    <>
      <Input autoFocus placeholder="검색" aria-label="검색" value={keyword} onChange={(event) => setKeyword(event.target.value)} />
      <ul className="mt-2 max-h-64 overflow-y-auto">
        {message && <li className="px-2 py-3 text-muted-foreground">{message}</li>}
        {data?.items.map((item) => (
          <li key={item.id}>
            <button
              type="button"
              className="flex w-full items-center justify-between gap-2 rounded-sm px-2 py-1.5 text-left outline-none hover:bg-accent focus-visible:bg-accent"
              onClick={() => onSelect(item)}
            >
              <span className="truncate">{item.name}</span>
              {renderDetail?.(item)}
            </button>
          </li>
        ))}
      </ul>
      {data && data.total > data.items.length && (
        <p className="px-2 pt-2 text-xs text-muted-foreground">검색어를 입력하면 나머지 {data.total - data.items.length}건에서도 찾습니다.</p>
      )}
    </>
  )
}
