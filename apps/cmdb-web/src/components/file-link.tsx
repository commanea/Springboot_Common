import { Paperclip } from 'lucide-react'
import { toast } from 'sonner'
import { api } from '@/lib/api'
import { formatSize } from '@/lib/labels'
import type { FileRef } from '@/lib/types'

/** 누르면 내려받는 파일 이름. */
export function FileLink({ file }: { file: FileRef }) {
  return (
    <button
      type="button"
      className="inline-flex items-center gap-1 text-left text-primary hover:underline"
      onClick={() => api.download(file.id, file.name).catch((error: Error) => toast.error(error.message))}
    >
      <Paperclip className="size-3.5 shrink-0" aria-hidden />
      {file.name} <span className="text-muted-foreground">({formatSize(file.size)})</span>
    </button>
  )
}
