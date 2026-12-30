import { Box } from 'lucide-react'
import { ICONS } from '@/lib/icons'

/** 이름으로 아이콘을 그린다. 모르는 이름이면 상자를 그린다. */
export function Icon({ name, className }: { name: string | null; className?: string }) {
  const Component = ICONS[name ?? ''] ?? Box
  return <Component className={className} aria-hidden />
}
