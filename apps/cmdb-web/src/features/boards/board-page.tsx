import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { MessageSquare, Paperclip, Pencil, Settings } from 'lucide-react'
import { Link, Navigate, useParams, useSearchParams } from 'react-router'
import { EmptyState, ErrorState, Loading, PageHeader } from '@/components/feedback'
import { Pagination } from '@/components/pagination'
import { SearchInput } from '@/components/search-input'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from '@/components/ui/table'
import { api } from '@/lib/api'
import { formatDateTime, formatNumber } from '@/lib/labels'
import { usePermissions } from '@/lib/permissions'
import { keys } from '@/lib/queries'
import type { Board, Page, PostSummary } from '@/lib/types'
import { changeParam, cn } from '@/lib/utils'
import { useBoards } from './board-queries'

/** 게시판을 고르지 않으면 첫 게시판을 연다. */
export function BoardIndex() {
  const boards = useBoards()
  if (boards.isPending) return <Loading />
  if (boards.isError) return <ErrorState error={boards.error} onRetry={boards.refetch} />
  if (boards.data.length === 0) return <EmptyState title="볼 수 있는 게시판이 없습니다" />
  return <Navigate to={`/boards/${boards.data[0].id}`} replace />
}

/** 게시판의 글 목록. */
export function BoardPage() {
  const { boardId } = useParams()
  const boards = useBoards()
  if (boards.isPending) return <Loading />
  if (boards.isError) return <ErrorState error={boards.error} onRetry={boards.refetch} />
  const board = boards.data.find((item) => item.id === boardId)
  if (!board) return <EmptyState title="없는 게시판입니다">지워졌거나 볼 권한이 없습니다.</EmptyState>
  return (
    <>
      <BoardHeader board={board} />
      <nav aria-label="게시판" className="mb-4 flex gap-1 overflow-x-auto border-b">
        {boards.data.map((item) => (
          <Link
            key={item.id}
            to={`/boards/${item.id}`}
            aria-current={item.id === board.id ? 'page' : undefined}
            className={cn(
              '-mb-px border-b-2 border-transparent px-3 py-2 whitespace-nowrap text-muted-foreground hover:text-foreground',
              item.id === board.id && 'border-primary font-medium text-foreground',
            )}
          >
            {item.name}
          </Link>
        ))}
      </nav>
      <PostList key={board.id} board={board} />
    </>
  )
}

function BoardHeader({ board }: { board: Board }) {
  const { can } = usePermissions()
  return (
    <PageHeader
      title={
        <>
          {board.name}
          {!board.enabled && (
            <Badge variant="warning" className="ml-2 align-middle">
              사용 안 함
            </Badge>
          )}
        </>
      }
      description={board.description}
    >
      {can('board', 'UPDATE') && (
        <Button asChild variant="outline">
          <Link to={`/objects/Board/${board.id}/edit`} state={{ returnTo: `/boards/${board.id}` }}>
            <Settings />
            게시판 설정
          </Link>
        </Button>
      )}
      {board.writable && (
        <Button asChild>
          <Link to={`/boards/${board.id}/new`}>
            <Pencil />
            글쓰기
          </Link>
        </Button>
      )}
    </PageHeader>
  )
}

function PostList({ board }: { board: Board }) {
  const [params, setParams] = useSearchParams()
  const keyword = params.get('keyword') ?? ''
  const query = new URLSearchParams({ page: params.get('page') ?? '0', ...(keyword && { keyword }) }).toString()
  const notices = useQuery({
    queryKey: [...keys.posts, board.id, 'notices'],
    queryFn: () => api.get<PostSummary[]>(`/boards/${board.id}/notices`),
  })
  const posts = useQuery({
    queryKey: [...keys.posts, board.id, query],
    queryFn: ({ signal }) => api.get<Page<PostSummary>>(`/boards/${board.id}/posts?${query}`, signal),
    placeholderData: keepPreviousData,
  })
  const change = (name: string, value: string) => setParams(changeParam(params, name, value), { replace: name === 'keyword' })
  // 찾는 중에는 결과만 보여 준다.
  const pinned = keyword ? [] : (notices.data ?? [])
  return (
    <>
      <div className="mb-3">
        <SearchInput value={keyword} onChange={(value) => change('keyword', value)} placeholder="제목과 본문" />
      </div>
      {posts.isPending ? (
        <Loading />
      ) : posts.isError ? (
        <ErrorState error={posts.error} onRetry={posts.refetch} />
      ) : posts.data.total === 0 ? (
        <EmptyState title={keyword ? '조건에 맞는 글이 없습니다' : '아직 글이 없습니다'}>
          {keyword ? '검색어를 바꿔 보세요.' : board.writable && '글쓰기 버튼으로 첫 글을 남겨 보세요.'}
        </EmptyState>
      ) : (
        <>
          <Table>
            <TableHeader>
              <TableRow>
                <TableHead>제목</TableHead>
                <TableHead className="hidden sm:table-cell">작성자</TableHead>
                <TableHead className="hidden sm:table-cell">작성한 때</TableHead>
                <TableHead className="hidden text-right sm:table-cell">조회</TableHead>
              </TableRow>
            </TableHeader>
            <TableBody>
              {pinned.map((post) => (
                <PostRow key={`notice-${post.id}`} post={post} pinned />
              ))}
              {posts.data.items.map((post) => (
                <PostRow key={post.id} post={post} />
              ))}
            </TableBody>
          </Table>
          <Pagination page={posts.data} onChange={(page) => change('page', String(page))} />
        </>
      )}
    </>
  )
}

function PostRow({ post, pinned }: { post: PostSummary; pinned?: boolean }) {
  const author = post.authorName ?? '알 수 없음'
  return (
    <TableRow className={cn(pinned && 'bg-muted')}>
      <TableCell>
        <div className="flex flex-wrap items-center gap-x-2 gap-y-1">
          {post.notice && <Badge variant="secondary">공지</Badge>}
          <Link to={`/posts/${post.id}`} className="font-medium hover:underline">
            {post.title}
          </Link>
          {post.files > 0 && <Paperclip className="size-3.5 text-muted-foreground" role="img" aria-label={`첨부 ${post.files}개`} />}
          {post.comments > 0 && (
            <span className="inline-flex items-center gap-1 text-xs text-muted-foreground tabular-nums">
              <MessageSquare className="size-3.5" role="img" aria-label="댓글" />
              {post.comments}
            </span>
          )}
        </div>
        <p className="mt-1 text-xs text-muted-foreground sm:hidden">
          {author} · {formatDateTime(post.createdAt)} · 조회 {formatNumber(post.views)}
        </p>
      </TableCell>
      <TableCell className="hidden whitespace-nowrap sm:table-cell">{author}</TableCell>
      <TableCell className="hidden whitespace-nowrap tabular-nums sm:table-cell">{formatDateTime(post.createdAt)}</TableCell>
      <TableCell className="hidden text-right tabular-nums sm:table-cell">{formatNumber(post.views)}</TableCell>
    </TableRow>
  )
}
