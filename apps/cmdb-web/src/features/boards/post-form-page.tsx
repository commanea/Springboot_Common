import { useQueryClient } from '@tanstack/react-query'
import { type FormEvent, useState } from 'react'
import { useNavigate, useParams } from 'react-router'
import { toast } from 'sonner'
import { EmptyState, ErrorState, FieldMessage, Loading, PageHeader } from '@/components/feedback'
import { RichTextEditor } from '@/components/rich-text'
import { Button } from '@/components/ui/button'
import { Checkbox } from '@/components/ui/checkbox'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { FileInput } from '@/features/objects/field-input'
import { ApiError, api } from '@/lib/api'
import { keys } from '@/lib/queries'
import type { Board, FileRef, Post } from '@/lib/types'
import { toList } from '@/lib/values'
import { useBoards, usePost } from './board-queries'

/** 글을 쓰고 고치는 화면. */
export function PostFormPage() {
  const { boardId, id } = useParams()
  const boards = useBoards()
  const post = usePost(id)
  if (boards.isError) return <ErrorState error={boards.error} onRetry={boards.refetch} />
  if (post.isError) return <ErrorState error={post.error} onRetry={post.refetch} />
  if (boards.isPending || (id && post.isPending)) return <Loading />
  const board = post.data?.board ?? boards.data.find((item) => item.id === boardId)
  if (!board || !(post.data ? post.data.editable : board.writable)) {
    return <EmptyState title="권한이 없습니다">이 게시판에 글을 쓰거나 이 글을 고칠 수 없습니다.</EmptyState>
  }
  return <PostForm key={post.data?.id ?? 'new'} board={board} post={post.data} />
}

function PostForm({ board, post }: { board: Board; post?: Post }) {
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  // 쓰는 동안 서버의 글을 다시 받아도, 처음 받은 글을 기준으로 다른 사람의 수정을 찾아낸다.
  const [version] = useState(post?.version ?? 0)
  const [title, setTitle] = useState(post?.title ?? '')
  const [content, setContent] = useState(post?.content ?? '')
  const [notice, setNotice] = useState(post?.notice ?? false)
  const [files, setFiles] = useState<FileRef[]>(post?.files ?? [])
  const [errors, setErrors] = useState<Record<string, string>>({})
  const [pending, setPending] = useState(false)

  const submit = async (event: FormEvent) => {
    event.preventDefault()
    setPending(true)
    const body = { title, content, notice, files: files.map((file) => file.id), version }
    try {
      const saved = await (post ? api.put<Post>(`/posts/${post.id}`, body) : api.post<Post>(`/boards/${board.id}/posts`, body))
      queryClient.setQueryData(keys.post(saved.id), saved)
      await queryClient.invalidateQueries({ queryKey: keys.posts })
      toast.success('저장했습니다.')
      navigate(`/posts/${saved.id}`, { replace: true })
    } catch (e) {
      const fieldErrors = e instanceof ApiError ? e.fieldErrors : {}
      setErrors(fieldErrors)
      toast.error((e as Error).message)
      setPending(false)
      const first = ['title', 'content'].find((name) => fieldErrors[name])
      if (first) document.getElementById(`post-${first}`)?.focus()
    }
  }

  return (
    <form onSubmit={submit} className="max-w-4xl" noValidate>
      <PageHeader title={post ? '글 수정' : '글쓰기'} description={board.name} />
      <div className="space-y-5 rounded-lg border bg-surface p-5">
        <div className="space-y-1.5">
          <Label htmlFor="post-title">제목</Label>
          <Input id="post-title" maxLength={200} aria-required aria-invalid={!!errors.title} aria-describedby="post-title-message" value={title} onChange={(e) => setTitle(e.target.value)} />
          <FieldMessage id="post-title-message">{errors.title}</FieldMessage>
        </div>
        <div className="space-y-1.5">
          <Label htmlFor="post-content">본문</Label>
          <RichTextEditor id="post-content" label="본문" value={content} onChange={setContent} invalid={!!errors.content} required describedBy="post-content-message" />
          <FieldMessage id="post-content-message">{errors.content}</FieldMessage>
        </div>
        {(board.attachable || files.length > 0) && (
          <div className="space-y-1.5">
            <Label htmlFor="post-files">첨부</Label>
            <FileInput id="post-files" field={{ multiple: true }} value={files} onChange={(value) => setFiles(toList(value) as FileRef[])} />
            <FieldMessage>{errors.files}</FieldMessage>
          </div>
        )}
        {board.moderator && (
          <div className="flex items-center gap-2">
            <Checkbox id="post-notice" checked={notice} onCheckedChange={(checked) => setNotice(checked === true)} />
            <Label htmlFor="post-notice">공지로 목록 위에 보여 주기</Label>
          </div>
        )}
      </div>
      <div className="mt-4 flex justify-end gap-2">
        <Button variant="outline" onClick={() => navigate(-1)}>
          취소
        </Button>
        <Button type="submit" disabled={pending}>
          저장
        </Button>
      </div>
    </form>
  )
}
