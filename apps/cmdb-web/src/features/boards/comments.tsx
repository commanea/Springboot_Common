import { keepPreviousData, useQuery, useQueryClient } from '@tanstack/react-query'
import { type FormEvent, useState } from 'react'
import { useSearchParams } from 'react-router'
import { toast } from 'sonner'
import { ConfirmDialog, ErrorState, Loading } from '@/components/feedback'
import { Pagination } from '@/components/pagination'
import { Button } from '@/components/ui/button'
import { Textarea } from '@/components/ui/input'
import { api } from '@/lib/api'
import { formatDateTime, formatNumber } from '@/lib/labels'
import { keys } from '@/lib/queries'
import type { Comment, Page, Post } from '@/lib/types'
import { changeParam } from '@/lib/utils'

const SIZE = 50

/** 글의 댓글. 오래된 것부터 보여 준다. */
export function Comments({ post }: { post: Post }) {
  const queryClient = useQueryClient()
  const [params, setParams] = useSearchParams()
  const page = params.get('page') ?? '0'
  const comments = useQuery({
    queryKey: [...keys.comments, post.id, page],
    queryFn: () => api.get<Page<Comment>>(`/posts/${post.id}/comments?size=${SIZE}&page=${page}`),
    placeholderData: keepPreviousData,
  })
  const goTo = (next: number) => setParams(changeParam(params, 'page', next ? String(next) : ''), { replace: true })
  const refresh = () =>
    Promise.all([keys.comments, keys.posts].map((queryKey) => queryClient.invalidateQueries({ queryKey })))
  const create = async (content: string) => {
    await api.post(`/posts/${post.id}/comments`, { content })
    // 새 댓글은 마지막 페이지에 있다.
    goTo(Math.floor((comments.data?.total ?? 0) / SIZE))
    await refresh()
  }
  if (comments.isPending) return <Loading rows={2} />
  if (comments.isError) return <ErrorState error={comments.error} onRetry={comments.refetch} />
  const { items, total } = comments.data
  if (total === 0 && !post.board.commentable) return null
  return (
    <section aria-labelledby="comments-title" className="mt-6">
      <h2 id="comments-title" className="mb-3 text-base font-semibold">
        댓글 <span className="text-muted-foreground tabular-nums">{formatNumber(total)}</span>
      </h2>
      {items.length > 0 && (
        <ul className="divide-y rounded-lg border bg-surface">
          {items.map((comment) => (
            <CommentItem key={comment.id} comment={comment} onChanged={refresh} />
          ))}
        </ul>
      )}
      {total > SIZE && <Pagination page={comments.data} onChange={goTo} />}
      {post.board.commentable && (
        <div className="mt-4">
          <CommentForm label="댓글 쓰기" action="등록" onSubmit={create} />
        </div>
      )}
    </section>
  )
}

function CommentItem({ comment, onChanged }: { comment: Comment; onChanged: () => Promise<unknown> }) {
  const [editing, setEditing] = useState(false)
  const update = async (content: string) => {
    await api.put(`/comments/${comment.id}`, { content, version: comment.version })
    await onChanged()
    setEditing(false)
  }
  const remove = async () => {
    await api.delete(`/comments/${comment.id}?version=${comment.version}`)
    await onChanged()
  }
  return (
    <li className="px-4 py-3">
      <div className="mb-1 flex flex-wrap items-center gap-x-3">
        <span className="font-medium">{comment.authorName ?? '알 수 없음'}</span>
        <span className="text-xs text-muted-foreground tabular-nums">
          {formatDateTime(comment.createdAt)}
          {comment.version > 0 && ' (수정됨)'}
        </span>
        {!editing && (
          <span className="ml-auto flex">
            {comment.editable && (
              <Button variant="ghost" size="sm" onClick={() => setEditing(true)}>
                수정
              </Button>
            )}
            {comment.deletable && (
              <ConfirmDialog
                trigger={
                  <Button variant="ghost" size="sm">
                    삭제
                  </Button>
                }
                title="댓글을 삭제할까요?"
                description="되돌릴 수 없습니다."
                actionLabel="삭제"
                destructive
                onConfirm={remove}
              />
            )}
          </span>
        )}
      </div>
      {editing ? (
        <CommentForm label="댓글 수정" action="저장" initial={comment.content} onSubmit={update} onCancel={() => setEditing(false)} />
      ) : (
        <p className="whitespace-pre-wrap">{comment.content}</p>
      )}
    </li>
  )
}

interface CommentFormProps {
  label: string
  action: string
  initial?: string
  onSubmit: (content: string) => Promise<unknown>
  onCancel?: () => void
}

/** 댓글을 쓰고 고치는 입력란. 실패하면 쓴 내용을 남긴다. */
function CommentForm({ label, action, initial = '', onSubmit, onCancel }: CommentFormProps) {
  const [content, setContent] = useState(initial)
  const [pending, setPending] = useState(false)
  const submit = async (event: FormEvent) => {
    event.preventDefault()
    setPending(true)
    try {
      await onSubmit(content)
      setContent('')
    } catch (error) {
      toast.error((error as Error).message)
    } finally {
      setPending(false)
    }
  }
  return (
    <form onSubmit={submit} className="space-y-2">
      <Textarea aria-label={label} placeholder={onCancel ? undefined : '댓글을 남겨 주세요'} className="min-h-20" maxLength={1000} value={content} onChange={(event) => setContent(event.target.value)} />
      <div className="flex justify-end gap-2">
        {onCancel && (
          <Button variant="outline" onClick={onCancel}>
            취소
          </Button>
        )}
        <Button type="submit" disabled={pending || !content.trim()}>
          {action}
        </Button>
      </div>
    </form>
  )
}
