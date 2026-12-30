import { ChevronDown, FileSpreadsheet } from 'lucide-react'
import { useState } from 'react'
import { toast } from 'sonner'
import { Button } from '@/components/ui/button'
import { DropdownMenu, DropdownMenuContent, DropdownMenuItem, DropdownMenuTrigger } from '@/components/ui/dropdown-menu'
import { api } from '@/lib/api'
import type { ClassDefinition } from '@/lib/types'
import { ImportDialog } from './import-dialog'

const timeZone = () => Intl.DateTimeFormat().resolvedOptions().timeZone

/** 목록을 엑셀로 내보내고 가져오는 메뉴. */
export function ExcelMenu({ definition, query, canImport }: {
  definition: ClassDefinition
  /** 목록의 주소에 있는 검색어, 조건, 정렬. */
  query: URLSearchParams
  canImport: boolean
}) {
  const [importing, setImporting] = useState(false)
  const [pending, setPending] = useState(false)
  const path = `/classes/${definition.code}/excel`

  const save = async (params: URLSearchParams, name: string) => {
    setPending(true)
    try {
      await api.save(`${path}?${params}`, `${name}.xlsx`)
    } catch (error) {
      toast.error((error as Error).message)
    } finally {
      setPending(false)
    }
  }
  const exportList = () => {
    const params = new URLSearchParams(query)
    params.delete('page')
    params.delete('view')
    params.set('zone', timeZone())
    const now = new Date()
    const day = [now.getFullYear(), now.getMonth() + 1, now.getDate()].map((part) => String(part).padStart(2, '0')).join('')
    return save(params, `${definition.name}_${day}`)
  }

  return (
    <>
      <DropdownMenu>
        <DropdownMenuTrigger asChild>
          <Button variant="outline" disabled={pending}>
            <FileSpreadsheet />
            엑셀
            <ChevronDown />
          </Button>
        </DropdownMenuTrigger>
        <DropdownMenuContent align="end">
          <DropdownMenuItem onSelect={exportList}>지금 조건으로 내보내기</DropdownMenuItem>
          {canImport && <DropdownMenuItem onSelect={() => setImporting(true)}>가져오기</DropdownMenuItem>}
        </DropdownMenuContent>
      </DropdownMenu>
      {importing && (
        <ImportDialog
          name={definition.name}
          path={`${path}?${new URLSearchParams({ zone: timeZone() })}`}
          onTemplate={() => save(new URLSearchParams({ template: 'true' }), `${definition.name}_양식`)}
          onClose={() => setImporting(false)}
        />
      )}
    </>
  )
}
