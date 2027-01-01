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
import { FieldInput } from '@/features/objects/field-input'
import { toRequestValues } from '@/lib/values'
import { WIDGET_CLASS } from './widget-class'

const VIEWS = { NUMBER: '숫자', BAR: '막대', RECENT: '최근에 바뀐 목록', DUE: '다가오는 날짜', SHORTAGE: '기준 이하 수량' }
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
          <DialogDescription>첫 화면에 보입니다. 개체유형을 볼 수 없는 사람에게는 보이지 않습니다.</DialogDescription>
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
  const { can, canClass } = usePermissions()
  const allClasses = useClasses().data ?? []
  const classes = allClasses.filter(({ definition }) => canClass(definition, 'READ'))
  const text = (code: string, fallback = '') => String(widget?.values[code] ?? fallback)
  const [form, setForm] = useState({
    name: text('name'),
    target: text('target'),
    view: text('view', 'NUMBER'),
    groupField: text('groupField', NONE),
    sumField: text('sumField', NONE),
    watchField: text('watchField', NONE),
    limitField: text('limitField', NONE),
    days: text('days', '30'),
    sortOrder: text('sortOrder', '100'),
  })
  const [mailRoles, setMailRoles] = useState(widget?.values.mailRoles)
  const [errors, setErrors] = useState<Record<string, string>>({})
  const [pending, setPending] = useState(false)
  const set = (changes: Partial<typeof form>) => setForm((current) => ({ ...current, ...changes }))
  const fields = classes.find(({ definition }) => definition.code === form.target)?.fields.filter((field) => !field.multiple) ?? []

  const isAlert = form.view === 'DUE' || form.view === 'SHORTAGE'
  const mailField = can('security', 'READ')
    ? allClasses.find(({ definition }) => definition.code === WIDGET_CLASS.code)?.fields.find((field) => field.code === 'mailRoles')
    : undefined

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
      sumField: optional(form.sumField, form.view === 'NUMBER' || form.view === 'BAR'),
      watchField: optional(form.watchField, isAlert),
      limitField: optional(form.limitField, form.view === 'SHORTAGE'),
      days: form.view === 'DUE' ? form.days || null : null,
      ...(mailField && { mailRoles: isAlert ? toRequestValues([mailField], { mailRoles }).mailRoles : [] }),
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
  const select = (name: 'target' | 'view' | 'groupField' | 'sumField' | 'watchField' | 'limitField', label: string, options: [string, string][], change = (value: string) => set({ [name]: value })) => (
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
        '대상 개체유형',
        classes.map(({ definition }) => [definition.code, definition.name]),
        (target) => set({ target, groupField: NONE, sumField: NONE, watchField: NONE, limitField: NONE }),
      )}
      {select('view', '모양', Object.entries(VIEWS), (view) => set({ view, watchField: NONE, limitField: NONE }))}
      {form.view === 'BAR' && select('groupField', '나눌 항목', [[NONE, '하위 개체유형'], ...options(['TEXT', 'BOOLEAN', 'CODE', 'CLASS'])])}
      {isAlert && select('watchField', '살필 항목', [[NONE, '고르기'], ...options(form.view === 'DUE' ? ['DATE', 'DATETIME'] : ['NUMBER'])])}
      {form.view === 'SHORTAGE' && select('limitField', '기준 항목', [[NONE, '고르기'], ...options(['NUMBER'])])}
      {form.view === 'DUE' && (
        <div className="space-y-1.5">
          <Label htmlFor="widget-days">며칠 전부터</Label>
          <Input id="widget-days" type="number" min={0} value={form.days} aria-invalid={!!errors.days} onChange={(e) => set({ days: e.target.value })} />
          <FieldMessage>{errors.days}</FieldMessage>
        </div>
      )}
      {isAlert && mailField && (
        <div className="space-y-1.5">
          <Label htmlFor="widget-mailRoles">메일을 받을 역할</Label>
          <FieldInput id="widget-mailRoles" field={mailField} value={mailRoles} onChange={setMailRoles} />
          <p className="text-xs text-muted-foreground">하루에 한 번, 새로 해당하는 것만 보냅니다. 메일 서버를 설정해야 합니다.</p>
        </div>
      )}
      {(form.view === 'NUMBER' || form.view === 'BAR') && select('sumField', '계산할 값', [[NONE, '객체의 수'], ...options(['NUMBER']).map(([code, name]): [string, string] => [code, `${name} 합계`])])}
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
