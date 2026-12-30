import type { ReactNode } from 'react'

/** 로그인과 비밀번호 변경처럼 메뉴가 없는 화면의 틀. */
export function AuthLayout({ title, description, children }: { title: string; description: string; children: ReactNode }) {
  return (
    <main className="grid min-h-dvh place-items-center p-6">
      <div className="w-full max-w-sm">
        <img src="/favicon.svg" alt="" className="size-10" />
        <h1 className="mt-5 text-2xl font-semibold">{title}</h1>
        <p className="mt-1.5 text-muted-foreground">{description}</p>
        <div className="mt-7">{children}</div>
      </div>
    </main>
  )
}
