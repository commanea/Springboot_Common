import { useQueryClient } from '@tanstack/react-query'
import { type FormEvent, useState } from 'react'
import { toast } from 'sonner'
import { ConfirmDialog, ErrorState, FieldMessage, Loading } from '@/components/feedback'
import { Button } from '@/components/ui/button'
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select'
import { ApiError, api } from '@/lib/api'
import { usePermissions } from '@/lib/permissions'
import { keys, useClasses, useObject } from '@/lib/queries'
import type { CiObject, ClassField } from '@/lib/types'
import { WIDGET_CLASS } from './widget-class'

const VIEWS = { NUMBER: '숫자', BAR: '막대', RECENT: '최근에 바뀐 목록' }
/** 고르지 않음을 나타내는 값. 선택 상자는 빈 값을 쓸 수 없다. */
const NONE = '-'

/** 위젯을 더하거나 고치는 창. */
export function WidgetDialog({ id, onClose }: { id?: string; onClose: () => void }) {
  const widget = useObject(id)
  return (
    <Dialog open onOpenChange={(open) => !open && onClose()}>
      <DialogContent>
        <DialogHeader>
          <DialogTitle>{id ? '위젯 수정' : '위젯 추가'}</DialogTitle>
          <DialogDescription>첫 화면에 보입니다. 클래스를 볼 수 없는 사람에게는 보이지 않습니다.</DialogDescription>
        </DialogHeader>
        {id && widget.isPending ? (
          <Loading rows={3} />
        ) : widget.isError ? (
          <ErrorState error={widget.error} onRetry={widget.refetch} />
        ) : (
          <WidgetForm key={widget.data?.version} widget={widget.data} onClose={onClose} />
        )}
      </DialogContent>
    </Dialog>
  )
}

function WidgetForm({ widget, onClose }: { widget?: CiObject; onClose: () => void }) {
  const queryClient = useQueryClient()
  const { canClass } = usePermissions()
  const classes = (useClasses().data ?? []).filter(({ definition }) => canClass(definition, 'READ'))
  const text = (code: string, fallback = '') => String(widget?.values[code] ?? fallback)
  const [form, setForm] = useState({
    name: text('name'),
    target: text('target'),
    view: text('view', 'NUMBER'),
    groupField: text('groupField', NONE),
    sumField: text('sumField', NONE),
    sortOrder: text('sortOrder', '100'),
  })
  const [errors, setErrors] = useState<Record<string, string>>({})
  const [pending, setPending] = useState(false)
  const set = (changes: Partial<typeof form>) => setForm((current) => ({ ...current, ...changes }))
  const fields = classes.find(({ definition }) => definition.code === form.target)?.fields.filter((field) => !field.multiple) ?? []

  const finish = async (message: string) => {
    toast.success(message)
    await Promise.all([keys.dashboard, keys.objects, ['object']].map((queryKey) => queryClient.invalidateQueries({ queryKey })))
    onClose()
  }
  const submit = async (event: FormEvent) => {
    event.preventDefault()
    setPending(true)
    const optional = (value: string, used: boolean) => (used && value !== NONE ? value : null)
    const values = {
      ...form,
      groupField: optional(form.groupField, form.view === 'BAR'),
      sumField: optional(form.sumField, form.view !== 'RECENT'),
      sortOrder: form.sortOrder || null,
      ...(!widget && { enabled: true }),
    }
    try {
      await (widget
        ? api.put(`/objects/${widget.id}`, { values, version: widget.version })
        : api.post(`/classes/${WIDGET_CLASS.code}/objects`, { values }))
      await finish('위젯을 저장했습니다.')
    } catch (e) {
      setErrors(e instanceof ApiError ? e.fieldErrors : {})
      toast.error((e as Error).message)
      setPending(false)
    }
  }
  const select = (name: 'target' | 'view' | 'groupField' | 'sumField', label: string, options: [string, string][], change = (value: string) => set({ [name]: value })) => (
    <div className="space-y-1.5">
      <Label htmlFor={`widget-${name}`}>{label}</Label>
      <Select value={form[name]} onValueChange={change}>
        <SelectTrigger id={`widget-${name}`} aria-invalid={!!errors[name]}>
          <SelectValue placeholder="고르기" />
        </SelectTrigger>
        <SelectContent>
          {options.map(([value, optionLabel]) => (
            <SelectItem key={value} value={value}>
              {optionLabel}
            </SelectItem>
          ))}
        </SelectContent>
      </Select>
      <FieldMessage>{errors[name]}</FieldMessage>
    </div>
  )
  const options = (types: ClassField['dataType'][]) =>
    fields.filter((field) => types.includes(field.dataType)).map((field): [string, string] => [field.code, field.name])

  return (
    <form onSubmit={submit} className="space-y-4">
      <div className="space-y-1.5">
        <Label htmlFor="widget-name">이름</Label>
        <Input id="widget-name" value={form.name} aria-invalid={!!errors.name} onChange={(e) => set({ name: e.target.value })} />
        <FieldMessage>{errors.name}</FieldMessage>
      </div>
      {select(
        'target',
        '대상 클래스',
        classes.map(({ definition }) => [definition.code, definition.name]),
        (target) => set({ target, groupField: NONE, sumField: NONE }),
      )}
      {select('view', '모양', Object.entries(VIEWS))}
      {form.view === 'BAR' && select('groupField', '나눌 항목', [[NONE, '하위 클래스'], ...options(['TEXT', 'BOOLEAN', 'CODE', 'CLASS'])])}
      {form.view !== 'RECENT' && select('sumField', '계산할 값', [[NONE, '객체의 수'], ...options(['NUMBER']).map(([code, name]): [string, string] => [code, `${name} 합계`])])}
      <div className="space-y-1.5">
        <Label htmlFor="widget-sortOrder">순서 (작을수록 앞)</Label>
        <Input id="widget-sortOrder" type="number" value={form.sortOrder} aria-invalid={!!errors.sortOrder} onChange={(e) => set({ sortOrder: e.target.value })} />
        <FieldMessage>{errors.sortOrder}</FieldMessage>
      </div>
      <DialogFooter>
        {widget && canClass(WIDGET_CLASS, 'DELETE') && (
          <ConfirmDialog
            trigger={
              <Button variant="outline" className="mr-auto text-destructive">
                삭제
              </Button>
            }
            title={`${widget.name} 위젯을 삭제할까요?`}
            description="첫 화면에서 모든 사람에게 보이지 않게 됩니다. 데이터는 지워지지 않습니다."
            actionLabel="삭제"
            destructive
            onConfirm={async () => {
              await api.delete(`/objects/${widget.id}?version=${widget.version}`)
              await finish('위젯을 삭제했습니다.')
            }}
          />
        )}
        <Button variant="outline" onClick={onClose}>
          닫기
        </Button>
        <Button type="submit" disabled={pending}>
          저장
        </Button>
      </DialogFooter>
    </form>
  )
}
