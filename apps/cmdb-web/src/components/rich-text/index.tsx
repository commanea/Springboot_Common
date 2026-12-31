import { Suspense, lazy } from 'react'
import { Skeleton } from '@/components/ui/skeleton'
import type { RichTextEditorProps } from './rich-text-editor'

/** 편집기는 크기가 커서 글을 읽거나 쓸 때만 받는다. */
const LazyEditor = lazy(() => import('./rich-text-editor'))
const LazyView = lazy(() => import('./rich-text-view'))

/** 서식 있는 텍스트의 입력란. */
export function RichTextEditor(props: RichTextEditorProps) {
  return (
    <Suspense fallback={<Skeleton className="h-60 w-full" />}>
      <LazyEditor {...props} />
    </Suspense>
  )
}

/** 서식 있는 텍스트. */
export function RichText({ html }: { html: string }) {
  return (
    <Suspense fallback={<Skeleton className="h-24 w-full" />}>
      <LazyView html={html} />
    </Suspense>
  )
}
