import { useQueryClient } from '@tanstack/react-query'
import { Component, type ReactNode, Suspense, useCallback, useEffect, useState } from 'react'
import { Outlet, Route, Routes, useLocation, useNavigate } from 'react-router'
import { AppLayout } from '@/components/app-layout'
import { EmptyState, ErrorState, Loading } from '@/components/feedback'
import { AuditPage } from '@/features/audit/audit-page'
import { AuthLayout } from '@/features/auth/auth-layout'
import { LoginPage } from '@/features/auth/login-page'
import { PasswordResetPage } from '@/features/auth/password-reset-page'
import { PasswordForm } from '@/features/auth/password-form'
import { BoardIndex, BoardPage } from '@/features/boards/board-page'
import { PostFormPage } from '@/features/boards/post-form-page'
import { PostPage } from '@/features/boards/post-page'
import { CodesPage } from '@/features/codes/codes-page'
import { HomePage } from '@/features/home-page'
import { PacksPage } from '@/features/packs/packs-page'
import { DeletedPage } from '@/features/objects/deleted-page'
import { ObjectDetailPage } from '@/features/objects/object-detail-page'
import { ObjectFormPage } from '@/features/objects/object-form-page'
import { ObjectListPage } from '@/features/objects/object-list-page'
import { AttributesPage } from '@/features/schema/attributes-page'
import { ClassEditorPage } from '@/features/schema/class-editor-page'
import { ClassesPage } from '@/features/schema/classes-page'
import { MySessionsPage } from '@/features/sessions/my-sessions-page'
import { SessionsPage } from '@/features/sessions/sessions-page'
import { TwoFactorPage } from '@/features/two-factor/two-factor-page'
import { TwoFactorSetup } from '@/features/two-factor/two-factor-setup'
import { api, forgetToken, refreshSession, setSessionEndHandler } from '@/lib/api'
import { keys, useClasses, useMe } from '@/lib/queries'
import { usePermissions } from '@/lib/permissions'

type Session = { state: 'checking' | 'in' } | { state: 'out'; notice?: string } | { state: 'error'; error: Error }

/** 로그인 상태를 정하고 그에 맞는 화면을 보여 준다. */
export function App() {
  const queryClient = useQueryClient()
  const navigate = useNavigate()
  const resetting = useLocation().pathname === '/password-reset'
  const [session, setSession] = useState<Session>({ state: 'checking' })

  const end = useCallback(
    (notice?: string) => {
      forgetToken()
      setSession({ state: 'out', notice })
      // 다음 사용자가 앞 사용자의 데이터를 보지 못하게 한다.
      queryClient.clear()
    },
    [queryClient],
  )
  const check = useCallback(() => {
    refreshSession()
      .then((active) => setSession(active ? { state: 'in' } : { state: 'out' }))
      .catch((error: Error) => setSession({ state: 'error', error }))
  }, [])
  useEffect(() => {
    setSessionEndHandler(() => end('로그인이 끝났습니다. 다시 로그인해 주세요.'))
    check()
  }, [check, end])

  if (resetting) {
    return (
      <PasswordResetPage
        onChanged={() => {
          end('비밀번호를 바꿨습니다. 새 비밀번호로 로그인해 주세요.')
          navigate('/', { replace: true })
        }}
      />
    )
  }
  if (session.state === 'checking') return null
  if (session.state === 'error') {
    return (
      <div className="mx-auto max-w-md p-6 pt-24">
        <ErrorState error={session.error} onRetry={check} />
      </div>
    )
  }
  if (session.state === 'out') return <LoginPage notice={session.notice} onLogin={() => setSession({ state: 'in' })} />

  const logout = async () => {
    await api.logout()
    end()
    navigate('/')
  }
  const passwordChanged = () => end('비밀번호를 바꿨습니다. 새 비밀번호로 로그인해 주세요.')
  return (
    <ErrorBoundary>
      <Suspense fallback={null}>
        <SignedIn onLogout={logout} onPasswordChanged={passwordChanged} />
      </Suspense>
    </ErrorBoundary>
  )
}

function SignedIn({ onLogout, onPasswordChanged }: { onLogout: () => void; onPasswordChanged: () => void }) {
  const me = useMe()
  const queryClient = useQueryClient()
  if (me.mustChangePassword) {
    return (
      <AuthLayout title="비밀번호를 바꿔 주세요" description="임시 비밀번호이거나 사용 기간이 지난 비밀번호입니다. 바꾼 뒤에 다른 기능을 쓸 수 있습니다.">
        <PasswordForm onChanged={onPasswordChanged} />
      </AuthLayout>
    )
  }
  if (me.mustSetUpTwoFactor) {
    return (
      <AuthLayout title="2단계 인증을 켜 주세요" description="비밀번호와 휴대전화의 인증 앱으로 로그인합니다. 켠 뒤에 다른 기능을 쓸 수 있습니다.">
        <TwoFactorSetup onDone={() => queryClient.invalidateQueries({ queryKey: keys.me })} />
      </AuthLayout>
    )
  }
  return (
    <Routes>
      <Route element={<AppLayout onLogout={onLogout} onPasswordChanged={onPasswordChanged} />}>
        <Route index element={<HomePage />} />
        <Route element={<SchemaOnly />}>
          <Route path="packs" element={<PacksPage />} />
          <Route path="attributes" element={<AttributesPage />} />
          <Route path="classes" element={<ClassesPage />} />
          <Route path="classes/new" element={<ClassEditorPage />} />
          <Route path="classes/:code" element={<ClassEditorPage />} />
        </Route>
        <Route path="objects/:classCode" element={<ObjectListPage />} />
        <Route path="objects/:classCode/new" element={<ObjectFormPage />} />
        <Route path="objects/:classCode/deleted" element={<DeletedPage />} />
        <Route path="objects/:classCode/:id" element={<ObjectDetailPage />} />
        <Route path="objects/:classCode/:id/edit" element={<ObjectFormPage />} />
        <Route path="boards" element={<BoardIndex />} />
        <Route path="boards/:boardId" element={<BoardPage />} />
        <Route path="boards/:boardId/new" element={<PostFormPage />} />
        <Route path="posts/:id" element={<PostPage />} />
        <Route path="posts/:id/edit" element={<PostFormPage />} />
        <Route path="codes" element={<CodesPage />} />
        <Route path="sessions" element={<SessionsPage />} />
        <Route path="me/sessions" element={<MySessionsPage />} />
        <Route path="me/two-factor" element={<TwoFactorPage />} />
        <Route path="audit-logs" element={<AuditPage />} />
        <Route path="*" element={<EmptyState title="없는 화면입니다">주소를 확인해 주세요.</EmptyState>} />
      </Route>
    </Routes>
  )
}

/** 데이터 모델 화면은 클래스를 모두 받은 뒤에 연다. */
function SchemaOnly() {
  const { can } = usePermissions()
  const classes = useClasses()
  if (!can('schema', 'READ')) return <EmptyState title="권한이 없습니다">데이터 모델 조회 권한이 필요합니다.</EmptyState>
  if (classes.isPending) return <Loading />
  if (classes.isError) return <ErrorState error={classes.error} onRetry={classes.refetch} />
  return <Outlet />
}

/** 화면을 그리다 난 오류를 빈 화면 대신 안내로 바꾼다. */
class ErrorBoundary extends Component<{ children: ReactNode }, { error?: Error }> {
  state: { error?: Error } = {}

  static getDerivedStateFromError(error: Error) {
    return { error }
  }

  render() {
    if (!this.state.error) return this.props.children
    return (
      <div className="mx-auto max-w-md p-6 pt-24">
        <ErrorState error={this.state.error} onRetry={() => window.location.reload()} />
      </div>
    )
  }
}
