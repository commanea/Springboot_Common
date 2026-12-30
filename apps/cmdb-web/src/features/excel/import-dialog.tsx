import { useMutation, useQueryClient } from '@tanstack/react-query'
import { toast } from 'sonner'
import { Button } from '@/components/ui/button'
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from '@/components/ui/table'
import { api } from '@/lib/api'
import { formatNumber } from '@/lib/labels'
import type { ImportResult } from '@/lib/types'

interface ImportDialogProps {
  name: string
  /** 가져오기 API의 주소. 시간대가 들어 있다. */
  path: string
  onTemplate: () => void
  onClose: () => void
}

/** 엑셀 파일을 고르면 먼저 검사하고, 틀린 곳이 없을 때만 저장하게 한다. */
export function ImportDialog({ name, path, onTemplate, onClose }: ImportDialogProps) {
  const queryClient = useQueryClient()
  const check = useMutation({ mutationFn: (file: File) => api.upload<ImportResult>(file, `${path}&dryRun=true`) })
  const load = useMutation({
    mutationFn: (file: File) => api.upload<ImportResult>(file, path),
    onSuccess: async (result) => {
      if (!result.saved) return
      toast.success(`${formatNumber(result.created + result.updated)}건을 가져왔습니다.`)
      await queryClient.invalidateQueries()
      onClose()
    },
  })
  const result = load.data ?? check.data
  const error = load.error ?? check.error
  const pending = check.isPending || load.isPending
  const ready = !pending && !error && result?.errors.length === 0 && result.created + result.updated > 0

  return (
    <Dialog open onOpenChange={(open) => !open && !load.isPending && onClose()}>
      <DialogContent>
        <DialogHeader>
          <DialogTitle>{name} 가져오기</DialogTitle>
          <DialogDescription>
            내보낸 파일을 고쳐 올리면 바뀐 행만 수정하고, ID가 빈 행은 새로 등록합니다. 빈 칸은 값을 지웁니다.
          </DialogDescription>
        </DialogHeader>
        <div className="space-y-2">
          <Label htmlFor="import-file">엑셀 파일 (xlsx, 2,000행까지)</Label>
          <Input
            id="import-file"
            type="file"
            accept=".xlsx"
            disabled={pending}
            onChange={(event) => {
              const file = event.target.files?.[0]
              check.reset()
              load.reset()
              if (file) check.mutate(file)
            }}
          />
          <Button variant="link" onClick={onTemplate}>
            빈 양식 받기
          </Button>
        </div>
        <div aria-live="polite" className="empty:hidden">
          {pending && <p>{check.isPending ? '파일을 검사하고 있습니다.' : '저장하고 있습니다.'}</p>}
          {!pending && error && <p className="text-destructive">{error.message}</p>}
          {!pending && !error && result && <Summary result={result} />}
        </div>
        <DialogFooter>
          <Button variant="outline" onClick={onClose} disabled={load.isPending}>
            닫기
          </Button>
          <Button disabled={!ready} onClick={() => check.variables && load.mutate(check.variables)}>
            가져오기
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  )
}

function Summary({ result }: { result: ImportResult }) {
  if (result.errors.length > 0) {
    return (
      <div className="space-y-2">
        <p className="font-medium text-destructive">
          틀린 곳이 {result.errors.length}개{result.errors.length === 100 && ' 이상'} 있어 저장할 수 없습니다. 고친 뒤 다시 올려 주세요.
        </p>
        <div className="max-h-64 overflow-y-auto">
          <Table>
            <TableHeader>
              <TableRow>
                <TableHead>행</TableHead>
                <TableHead>열</TableHead>
                <TableHead>이유</TableHead>
              </TableRow>
            </TableHeader>
            <TableBody>
              {result.errors.map((item, index) => (
                <TableRow key={index}>
                  <TableCell>{item.row}</TableCell>
                  <TableCell>{item.column}</TableCell>
                  <TableCell>{item.message}</TableCell>
                </TableRow>
              ))}
            </TableBody>
          </Table>
        </div>
      </div>
    )
  }
  return (
    <p>
      등록 {formatNumber(result.created)}건, 수정 {formatNumber(result.updated)}건, 그대로 {formatNumber(result.unchanged)}건입니다.
      {result.created + result.updated === 0 && ' 바뀐 내용이 없습니다.'}
    </p>
  )
}
