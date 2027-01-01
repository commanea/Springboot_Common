import { useQueryClient } from '@tanstack/react-query'
import { type FormEvent, type ReactNode, useState } from 'react'
import { toast } from 'sonner'
import { AsyncPicker } from '@/components/async-picker'
import { ConfirmDialog, FieldMessage } from '@/components/feedback'
import { Button } from '@/components/ui/button'
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select'
import { ApiError, api } from '@/lib/api'
import { DATA_TYPE_LABELS } from '@/lib/labels'
import { usePermissions } from '@/lib/permissions'
import { keys, useClasses } from '@/lib/queries'
import type { Attribute, CiObject, DataType } from '@/lib/types'

/** 속성 등록과 수정 창. 자료형에 맞는 제약만 보여 준다. */
export function AttributeDialog({ attribute, onClose }: { attribute?: Attribute; onClose: () => void }) {
  const { can } = usePermissions()
  const queryClient = useQueryClient()
  const classes = useClasses().data ?? []
  const editable = can('schema', attribute ? 'UPDATE' : 'CREATE')
  const [form, setForm] = useState({
    name: attribute?.name ?? '',
    code: attribute?.code ?? '',
    description: attribute?.description ?? '',
    dataType: attribute?.dataType ?? ('TEXT' as DataType),
    refClassCode: attribute?.refClassCode ?? '',
    codeGroup: attribute?.codeGroup ?? '',
    maxLength: attribute?.maxLength?.toString() ?? '',
    minValue: attribute?.minValue?.toString() ?? '',
    maxValue: attribute?.maxValue?.toString() ?? '',
    pattern: attribute?.pattern ?? '',
  })
  const [errors, setErrors] = useState<Record<string, string>>({})
  const [pending, setPending] = useState(false)
  const set = (name: keyof typeof form) => (value: string) => setForm((current) => ({ ...current, [name]: value }))

  const finish = async (message: string) => {
    await Promise.all([
      queryClient.invalidateQueries({ queryKey: keys.attributes }),
      queryClient.invalidateQueries({ queryKey: keys.classes }),
    ])
    toast.success(message)
    onClose()
  }
  const submit = async (event: FormEvent) => {
    event.preventDefault()
    setPending(true)
    const body = {
      ...form,
      maxLength: form.maxLength || null,
      minValue: form.minValue || null,
      maxValue: form.maxValue || null,
      version: attribute?.version ?? 0,
    }
    try {
      await (attribute ? api.put(`/attributes/${attribute.id}`, body) : api.post('/attributes', body))
      await finish('속성을 저장했습니다.')
    } catch (e) {
      setErrors(e instanceof ApiError ? e.fieldErrors : {})
      toast.error((e as Error).message)
      setPending(false)
    }
  }

  const row = (name: keyof typeof form, label: string, control: ReactNode) => (
    <div className="space-y-1.5">
      <Label htmlFor={`attribute-${name}`}>{label}</Label>
      {control}
      <FieldMessage>{errors[name]}</FieldMessage>
    </div>
  )
  const text = (name: keyof typeof form, label: string, props: Partial<React.ComponentProps<typeof Input>> = {}) =>
    row(name, label, <Input id={`attribute-${name}`} aria-invalid={!!errors[name]} value={form[name]} onChange={(e) => set(name)(e.target.value)} {...props} />)

  return (
    <Dialog open onOpenChange={(open) => !open && onClose()}>
      <DialogContent>
        <form onSubmit={submit} className="space-y-4">
          <DialogHeader>
            <DialogTitle>{attribute ? '속성 수정' : '속성 만들기'}</DialogTitle>
            <DialogDescription>
              {attribute ? '제약을 바꿔도 저장된 값은 그대로이고, 다음에 저장할 때부터 적용됩니다.' : '코드와 자료형은 만든 뒤에 바꿀 수 없습니다.'}
            </DialogDescription>
          </DialogHeader>
          <fieldset disabled={!editable} className="space-y-4">
            <div className="grid gap-4 sm:grid-cols-2">
              {text('name', '이름', { required: true, maxLength: 100, autoFocus: true })}
              {text('code', '코드', { required: true, disabled: !!attribute, placeholder: '예: price', className: 'font-mono' })}
            </div>
            {row(
              'dataType',
              '자료형',
              <Select value={form.dataType} onValueChange={set('dataType')} disabled={!!attribute}>
                <SelectTrigger id="attribute-dataType">
                  <SelectValue />
                </SelectTrigger>
                <SelectContent>
                  {Object.entries(DATA_TYPE_LABELS).map(([type, label]) => (
                    <SelectItem key={type} value={type}>
                      {label}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>,
            )}
            {['TEXT', 'LONG_TEXT', 'RICH_TEXT'].includes(form.dataType) &&
              text('maxLength', '최대 글자 수', { type: 'number', min: 1, placeholder: form.dataType === 'TEXT' ? '200' : '10000' })}
            {form.dataType === 'TEXT' && text('pattern', '형식 (정규식)', { className: 'font-mono', placeholder: '예: [A-Z]{2}-[0-9]+' })}
            {form.dataType === 'NUMBER' && (
              <div className="grid gap-4 sm:grid-cols-2">
                {text('minValue', '최솟값', { type: 'number', step: 'any' })}
                {text('maxValue', '최댓값', { type: 'number', step: 'any' })}
              </div>
            )}
            {form.dataType === 'CLASS' &&
              row(
                'refClassCode',
                '대상 개체유형',
                <Select value={form.refClassCode} onValueChange={set('refClassCode')} disabled={!!attribute}>
                  <SelectTrigger id="attribute-refClassCode">
                    <SelectValue placeholder="개체유형 고르기" />
                  </SelectTrigger>
                  <SelectContent>
                    {classes.map(({ definition }) => (
                      <SelectItem key={definition.id} value={definition.code}>
                        {definition.name}
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>,
              )}
            {form.dataType === 'CODE' &&
              row(
                'codeGroup',
                '코드 그룹',
                <AsyncPicker<CiObject>
                  id="attribute-codeGroup"
                  path="/classes/CodeGroup/objects?sort=name"
                  queryKey={keys.objects}
                  label={form.codeGroup || undefined}
                  placeholder="코드 그룹 고르기"
                  disabled={!!attribute}
                  onSelect={(group) => set('codeGroup')(String(group.values.groupCode))}
                  renderDetail={(group) => <span className="font-mono text-xs text-muted-foreground">{String(group.values.groupCode)}</span>}
                />,
              )}
            {text('description', '설명', { maxLength: 500 })}
          </fieldset>
          <DialogFooter>
            {attribute && !attribute.system && can('schema', 'DELETE') && (
              <ConfirmDialog
                trigger={
                  <Button variant="outline" className="mr-auto text-destructive">
                    삭제
                  </Button>
                }
                title={`${attribute.name} 속성을 삭제할까요?`}
                description="개체유형에서 쓰는 속성은 삭제할 수 없습니다."
                actionLabel="삭제"
                destructive
                onConfirm={async () => {
                  await api.delete(`/attributes/${attribute.id}?version=${attribute.version}`)
                  await finish('속성을 삭제했습니다.')
                }}
              />
            )}
            <Button variant="outline" onClick={onClose}>
              닫기
            </Button>
            {editable && (
              <Button type="submit" disabled={pending}>
                저장
              </Button>
            )}
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  )
}
