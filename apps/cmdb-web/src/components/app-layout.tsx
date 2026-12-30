import { KeyRound, LogOut, Menu as MenuIcon, Monitor, Moon, ShieldCheck, Sun, UserRound } from 'lucide-react'
import { useState } from 'react'
import { NavLink, Outlet, useNavigate } from 'react-router'
import { Icon } from '@/components/icon'
import { Button } from '@/components/ui/button'
import { Dialog, DialogContent, DialogHeader, DialogTitle } from '@/components/ui/dialog'
import { DropdownMenu, DropdownMenuContent, DropdownMenuItem, DropdownMenuTrigger } from '@/components/ui/dropdown-menu'
import { Sheet, SheetContent, SheetTitle, SheetTrigger } from '@/components/ui/sheet'
import { PasswordForm } from '@/features/auth/password-form'
import { usePermissions } from '@/lib/permissions'
import { useClasses, useMe, useMenus } from '@/lib/queries'
import type { CiClass, MenuItem } from '@/lib/types'
import { cn } from '@/lib/utils'

interface NavNode {
  id: string
  name: string
  icon: string | null
  path: string | null
  children: NavNode[]
}

function menuTree(menus: MenuItem[], parentId: string | null): NavNode[] {
  return menus
    .filter((menu) => menu.parentId === parentId)
    .map((menu) => ({ ...menu, children: menuTree(menus, menu.id) }))
}

/** 상위 클래스를 볼 수 없는 클래스는 맨 위에 놓는다. */
function classTree(classes: CiClass[], parentCode: string | null): NavNode[] {
  const isVisible = (code: string | null) => classes.some((item) => item.definition.code === code)
  return classes
    .filter((item) => (isVisible(item.parentCode) ? item.parentCode : null) === parentCode)
    .map(({ definition }) => ({
      id: definition.id,
      name: definition.name,
      icon: definition.icon,
      path: `/objects/${definition.code}`,
      children: classTree(classes, definition.code),
    }))
}

function NavList({ nodes, depth = 0 }: { nodes: NavNode[]; depth?: number }) {
  return (
    <ul className="space-y-0.5">
      {nodes.map((node) => (
        <li key={node.id}>
          {node.path ? (
            <NavLink
              to={node.path}
              style={{ paddingLeft: `${depth * 14 + 10}px` }}
              className={({ isActive }) =>
                cn(
                  'flex items-center gap-2 rounded-md py-1.5 pr-2 outline-none hover:bg-sidebar-accent/60 focus-visible:ring-2 focus-visible:ring-ring',
                  isActive && 'bg-sidebar-accent font-medium',
                )
              }
            >
              <Icon name={node.icon} className="size-4 shrink-0 opacity-75" />
              <span className="truncate">{node.name}</span>
            </NavLink>
          ) : (
            <p className="px-2.5 pt-4 pb-1 text-xs font-medium text-sidebar-muted">{node.name}</p>
          )}
          {node.children.length > 0 && <NavList nodes={node.children} depth={node.path ? depth + 1 : depth} />}
        </li>
      ))}
    </ul>
  )
}

function Navigation({ onNavigate }: { onNavigate?: () => void }) {
  const menus = useMenus().data ?? []
  const classes = useClasses().data ?? []
  const { canClass } = usePermissions()
  const menuPaths = new Set(menus.map((menu) => menu.path))
  const business = classes.filter(
    ({ definition }) =>
      !definition.system && canClass(definition, 'READ') && !menuPaths.has(`/objects/${definition.code}`),
  )
  return (
    <nav
      aria-label="메뉴"
      onClick={(event) => (event.target as Element).closest('a') && onNavigate?.()}
      className="flex h-full flex-col overflow-y-auto bg-sidebar p-3 text-sidebar-foreground">
      <NavLink to="/" className="flex items-center gap-2.5 px-2.5 py-2 text-base font-semibold outline-none focus-visible:ring-2 focus-visible:ring-ring">
        <img src="/favicon.svg" alt="" className="size-6" />
        CMDB
      </NavLink>
      {business.length > 0 && (
        <>
          <p className="px-2.5 pt-4 pb-1 text-xs font-medium text-sidebar-muted">업무 데이터</p>
          <NavList nodes={classTree(business, null)} />
        </>
      )}
      <NavList nodes={menuTree(menus, null)} />
    </nav>
  )
}

function ThemeButton() {
  const [dark, setDark] = useState(() => document.documentElement.classList.contains('dark'))
  const toggle = () => {
    document.documentElement.classList.toggle('dark', !dark)
    localStorage.setItem('theme', dark ? 'light' : 'dark')
    setDark(!dark)
  }
  return (
    <Button variant="ghost" size="icon" aria-label={dark ? '밝은 화면으로 바꾸기' : '어두운 화면으로 바꾸기'} onClick={toggle}>
      {dark ? <Sun /> : <Moon />}
    </Button>
  )
}

interface AppLayoutProps {
  onLogout: () => void
  onPasswordChanged: () => void
}

/** 로그인한 뒤의 화면 틀. 왼쪽에 메뉴, 위에 사용자 메뉴를 둔다. */
export function AppLayout({ onLogout, onPasswordChanged }: AppLayoutProps) {
  const me = useMe()
  const navigate = useNavigate()
  const [menuOpen, setMenuOpen] = useState(false)
  const [passwordOpen, setPasswordOpen] = useState(false)

  return (
    <div className="flex min-h-dvh">
      <aside className="sticky top-0 hidden h-dvh w-60 shrink-0 lg:block">
        <Navigation />
      </aside>
      <div className="flex min-w-0 flex-1 flex-col">
        <div className="flex h-14 items-center gap-1 border-b bg-surface px-4 lg:px-8">
          <Sheet open={menuOpen} onOpenChange={setMenuOpen}>
            <SheetTrigger asChild>
              <Button variant="ghost" size="icon" className="-ml-2 lg:hidden" aria-label="메뉴 열기">
                <MenuIcon />
              </Button>
            </SheetTrigger>
            <SheetContent>
              <SheetTitle className="sr-only">메뉴</SheetTitle>
              <Navigation onNavigate={() => setMenuOpen(false)} />
            </SheetContent>
          </Sheet>
          <div className="ml-auto flex items-center gap-1">
            <ThemeButton />
            <DropdownMenu>
              <DropdownMenuTrigger asChild>
                <Button variant="ghost">
                  <UserRound />
                  {me.name}
                </Button>
              </DropdownMenuTrigger>
              <DropdownMenuContent align="end">
                <DropdownMenuItem onSelect={() => navigate('/me/sessions')}>
                  <Monitor />
                  내 접속
                </DropdownMenuItem>
                <DropdownMenuItem onSelect={() => navigate('/me/two-factor')}>
                  <ShieldCheck />
                  2단계 인증
                </DropdownMenuItem>
                <DropdownMenuItem onSelect={() => setPasswordOpen(true)}>
                  <KeyRound />
                  비밀번호 바꾸기
                </DropdownMenuItem>
                <DropdownMenuItem onSelect={onLogout}>
                  <LogOut />
                  로그아웃
                </DropdownMenuItem>
              </DropdownMenuContent>
            </DropdownMenu>
          </div>
        </div>
        <main className="mx-auto w-full max-w-7xl flex-1 px-4 py-6 lg:px-8">
          <Outlet />
        </main>
      </div>
      <Dialog open={passwordOpen} onOpenChange={setPasswordOpen}>
        <DialogContent aria-describedby={undefined} className="max-w-md">
          <DialogHeader>
            <DialogTitle>비밀번호 바꾸기</DialogTitle>
          </DialogHeader>
          <PasswordForm onChanged={onPasswordChanged} />
        </DialogContent>
      </Dialog>
    </div>
  )
}
