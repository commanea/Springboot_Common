import { useState } from 'react'
import { toast } from 'sonner'
import { ConfirmDialog } from '@/components/feedback'
import { Button } from '@/components/ui/button'
import { Dialog, DialogContent, DialogDescription, DialogHeader, DialogTitle } from '@/components/ui/dialog'
import { api } from '@/lib/api'

/** 임시 비밀번호를 발급해 한 번만 보여 준다. */
export function PasswordResetButton({ userId, name }: { userId: string; name: string }) {
  const [password, setPassword] = useState<string>()
  return (
    <>
      <ConfirmDialog
        trigger={<Button variant="outline">비밀번호 발급</Button>}
        title={`${name}의 임시 비밀번호를 발급할까요?`}
        description="지금 비밀번호는 쓸 수 없게 되고, 로그인한 모든 기기에서 로그아웃됩니다."
        actionLabel="발급"
        onConfirm={async () => {
          const result = await api.post<{ temporaryPassword: string }>(`/users/${userId}/password-reset`)
          setPassword(result.temporaryPassword)
        }}
      />
      <Dialog open={password !== undefined} onOpenChange={(open) => !open && setPassword(undefined)}>
        <DialogContent>
          <DialogHeader>
            <DialogTitle>임시 비밀번호</DialogTitle>
            <DialogDescription>창을 닫으면 다시 볼 수 없습니다. {name}에게 전달하면 첫 로그인 때 새 비밀번호로 바꾸게 됩니다.</DialogDescription>
          </DialogHeader>
          <div className="flex items-center gap-2">
            <output className="flex-1 rounded-md bg-muted px-3 py-2 font-mono text-base select-all">{password}</output>
            <Button
              variant="outline"
              onClick={() =>
                navigator.clipboard
                  .writeText(password ?? '')
                  .then(() => toast.success('복사했습니다.'))
                  .catch(() => toast.error('복사하지 못했습니다. 직접 선택해 복사해 주세요.'))
              }
            >
              복사
            </Button>
          </div>
        </DialogContent>
      </Dialog>
    </>
  )
}
