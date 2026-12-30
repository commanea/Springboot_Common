import { ArrowDown, ArrowUp } from 'lucide-react'
import type { ReactNode } from 'react'
import { Button } from '@/components/ui/button'
import type { CiObject } from '@/lib/types'
import type { useReorder } from './hierarchy'

interface OrderButtonsProps {
  siblings: CiObject[]
  index: number
  reorder: ReturnType<typeof useReorder>
}

/** 위로, 아래로 버튼. */
export function OrderButtons({ siblings, index, reorder }: OrderButtonsProps) {
  const { name } = siblings[index]
  // 누른 버튼이 포커스를 잃지 않도록 비활성 상태를 aria로만 알린다.
  const button = (label: string, step: number, blocked: boolean, icon: ReactNode) => (
    <Button
      variant="ghost"
      size="icon-sm"
      aria-label={`${name} ${label}`}
      aria-disabled={blocked || reorder.isPending}
      className="aria-disabled:opacity-40"
      onClick={() => !blocked && !reorder.isPending && reorder.mutate({ siblings, index, step })}
    >
      {icon}
    </Button>
  )
  return (
    <>
      {button('위로', -1, index === 0, <ArrowUp />)}
      {button('아래로', 1, index === siblings.length - 1, <ArrowDown />)}
    </>
  )
}
