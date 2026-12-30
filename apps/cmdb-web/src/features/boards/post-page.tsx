import { useQueryClient } from '@tanstack/react-query'
import { Pencil, Trash2 } from 'lucide-react'
import { Link, useNavigate, useParams } from 'react-router'
import { ConfirmDialog, EmptyState, ErrorState, Loading, PageHeader } from '@/components/feedback'
import { FileLink } from '@/components/file-link'
import { RichText } from '@/components/rich-text'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { ApiError, api } from '@/lib/api'
import { formatDateTime, formatNumber } from '@/lib/labels'
import { keys } from '@/lib/queries'
import type { Post } from '@/lib/types'
import { usePost } from './board-queries'
import { Comments } from './comments'

/** 글 읽기. */
export function PostPage() {
  const { id } = useParams()
  const post = usePost(id)
  if (post.isPending) return <Loading />
  if (post.isError) {
    return post.error instanceof ApiError && post.error.status === 404 ? (
      <EmptyState title="없는 글입니다">지워졌거나 볼 권한이 없습니다.</EmptyState>
    ) : (
      <ErrorState error={post.error} onRetry={post.refetch} />
    )
  }
  return <PostArticle key={post.data.id} post={post.data} />
}

function PostArticle({ post }: { post: Post }) {
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const remove = async () => {
    await api.delete(`/posts/${post.id}?version=${post.version}`)
    await queryClient.invalidateQueries({ queryKey: keys.posts })
    navigate(`/boards/${post.board.id}`, { replace: true })
    queryClient.removeQueries({ queryKey: keys.post(post.id) })
  }
  return (
    <div className="max-w-4xl">
      <Link to={`/boards/${post.board.id}`} className="mb-2 inline-block text-primary hover:underline">
        {post.board.name}
      </Link>
      <article>
        <PageHeader
          title={
            <>
              {post.notice && (
                <Badge variant="secondary" className="mr-2 align-middle">
                  공지
                </Badge>
              )}
              {post.title}
            </>
          }
          description={
            <span className="flex flex-wrap gap-x-3 tabular-nums">
              <span>{post.authorName ?? '알 수 없음'}</span>
              <span>{formatDateTime(post.createdAt)}</span>
              {post.version > 0 && <span>{formatDateTime(post.updatedAt)} 수정</span>}
              <span>조회 {formatNumber(post.views)}</span>
            </span>
          }
        >
          {post.editable && (
            <Button asChild variant="outline">
              <Link to={`/posts/${post.id}/edit`}>
                <Pencil />
                수정
              </Link>
            </Button>
          )}
          {post.deletable && (
            <ConfirmDialog
              trigger={
                <Button variant="outline">
                  <Trash2 />
                  삭제
                </Button>
              }
              title="글을 삭제할까요?"
              description="댓글과 첨부도 함께 지워지며 되돌릴 수 없습니다."
              actionLabel="삭제"
              destructive
              onConfirm={remove}
            />
          )}
        </PageHeader>
        <div className="rounded-lg border bg-surface p-5">
          <RichText html={post.content} />
          {post.files.length > 0 && (
            <ul aria-label="첨부" className="mt-6 space-y-1 border-t pt-4">
              {post.files.map((file) => (
                <li key={file.id}>
                  <FileLink file={file} />
                </li>
              ))}
            </ul>
          )}
        </div>
      </article>
      <Comments post={post} />
    </div>
  )
}
