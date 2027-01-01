import { useQuery, useQueryClient } from '@tanstack/react-query'
import { type FormEvent, useState } from 'react'
import { useNavigate, useParams } from 'react-router'
import { toast } from 'sonner'
import { ConfirmDialog, ErrorState, FieldMessage, Loading, PageHeader } from '@/components/feedback'
import { Icon } from '@/components/icon'
import { Button } from '@/components/ui/button'
import { Checkbox } from '@/components/ui/checkbox'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select'
import { ApiError, api } from '@/lib/api'
import { ICON_NAMES } from '@/lib/icons'
import { usePermissions } from '@/lib/permissions'
import { keys, useClasses } from '@/lib/queries'
import type { CiClass } from '@/lib/types'
import { FieldEditor } from './field-editor'
import { type FieldDraft, emptyField, toDraft, toRequest } from './field-draft'

const NO_PARENT = '-'

/** 클래스 하나와 모든 항목. 목록과 달리 권한이 없는 제한 항목도 나온다. */
const useClass = (code: string | undefined) =>
  useQuery({ queryKey: [...keys.classes, code], queryFn: () => api.get<CiClass>(`/classes/${code}`), enabled: code !== undefined })

/** 클래스 등록과 수정 화면. */
export function ClassEditorPage() {
  const { code } = useParams()
  const classes = useClasses().data ?? []
  const current = useClass(code)
  if (code && current.isPending) return <Loading />
  if (current.isError) return <ErrorState error={current.error} onRetry={current.refetch} />
  // 저장한 뒤에는 새 버전으로 양식을 다시 만든다.
  return <ClassEditor key={`${code}-${current.data?.definition.version}`} classes={classes} current={current.data} />
}

function ClassEditor({ classes, current }: { classes: CiClass[]; current?: CiClass }) {
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const { can } = usePermissions()
  const definition = current?.definition
  const editable = can('schema', current ? 'UPDATE' : 'CREATE')
  const [form, setForm] = useState({
    name: definition?.name ?? '',
    code: definition?.code ?? '',
    description: definition?.description ?? '',
    icon: definition?.icon ?? 'box',
    sortOrder: String(definition?.sortOrder ?? 0),
    abstractClass: definition?.abstractClass ?? false,
    readAudited: definition?.readAudited ?? false,
    parentCode: current?.parentCode ?? NO_PARENT,
  })
  const [fields, setFields] = useState<FieldDraft[]>(() =>
    current
      ? current.fields.filter((field) => field.classCode === definition?.code).map(toDraft)
      : [emptyField({ title: true, required: true, searchable: true, listed: true })],
  )
  const [errors, setErrors] = useState<Record<string, string>>({})
  const [pending, setPending] = useState(false)
  const set = (name: keyof typeof form, value: string | boolean) => setForm((state) => ({ ...state, [name]: value }))

  const parent = classes.find((item) => item.definition.code === form.parentCode)
  const inherited = useClass(parent?.definition.code).data?.fields ?? []

  const submit = async (event: FormEvent) => {
    event.preventDefault()
    setPending(true)
    const body = {
      ...form,
      parentCode: parent ? form.parentCode : null,
      fields: fields.map(toRequest),
      version: definition?.version ?? 0,
    }
    try {
      const saved = await (current ? api.put<CiClass>(`/classes/${form.code}`, body) : api.post<CiClass>('/classes', body))
      await queryClient.invalidateQueries({ queryKey: keys.classes })
      toast.success('개체유형을 저장했습니다.')
      navigate(`/classes/${saved.definition.code}`, { replace: true })
    } catch (e) {
      setErrors(e instanceof ApiError ? e.fieldErrors : {})
      toast.error((e as Error).message)
    } finally {
      setPending(false)
    }
  }
  const changeParent = (value: string) => {
    set('parentCode', value)
    // 상위 클래스에 대표 항목이 있으면 처음부터 있던 빈 대표 항목은 필요 없다.
    if (value !== NO_PARENT) setFields((list) => list.filter((field) => !field.title || field.attribute))
  }

  return (
    <form onSubmit={submit}>
      <PageHeader
        title={current ? `${definition?.name} 개체유형` : '개체유형 만들기'}
        description={definition?.system ? '시스템 개체유형입니다. 시스템 항목은 이름과 순서, 검색, 목록 표시, 제한만 바꿀 수 있습니다.' : undefined}
      >
        {current && !definition?.system && can('schema', 'DELETE') && (
          <ConfirmDialog
            trigger={
              <Button variant="outline" className="text-destructive">
                삭제
              </Button>
            }
            title={`${definition?.name} 개체유형을 삭제할까요?`}
            description="객체나 하위 개체유형이 있거나 다른 속성이 참조하면 삭제할 수 없습니다."
            actionLabel="삭제"
            destructive
            onConfirm={async () => {
              await api.delete(`/classes/${form.code}?version=${definition?.version}`)
              navigate('/classes', { replace: true })
              await queryClient.invalidateQueries({ queryKey: keys.classes })
              toast.success('개체유형을 삭제했습니다.')
            }}
          />
        )}
        {editable && (
          <Button type="submit" disabled={pending}>
            저장
          </Button>
        )}
      </PageHeader>
      <fieldset disabled={!editable} className="min-w-0 space-y-6">
        <section className="grid gap-4 rounded-lg border bg-surface p-5 sm:grid-cols-2 lg:grid-cols-3">
          <div className="space-y-1.5">
            <Label htmlFor="class-name">이름</Label>
            <Input id="class-name" required maxLength={100} value={form.name} onChange={(e) => set('name', e.target.value)} />
            <FieldMessage>{errors.name}</FieldMessage>
          </div>
          <div className="space-y-1.5">
            <Label htmlFor="class-code">코드</Label>
            <Input id="class-code" required disabled={!!current} className="font-mono" placeholder="예: Laptop" value={form.code} onChange={(e) => set('code', e.target.value)} />
            <FieldMessage>{errors.code}</FieldMessage>
          </div>
          <div className="space-y-1.5">
            <Label htmlFor="class-parent">상위 개체유형</Label>
            <Select value={form.parentCode} onValueChange={changeParent} disabled={!!current}>
              <SelectTrigger id="class-parent">
                <SelectValue />
              </SelectTrigger>
              <SelectContent>
                <SelectItem value={NO_PARENT}>없음</SelectItem>
                {classes
                  .filter((item) => !item.definition.system)
                  .map((item) => (
                    <SelectItem key={item.definition.id} value={item.definition.code}>
                      {item.definition.name}
                    </SelectItem>
                  ))}
              </SelectContent>
            </Select>
            <FieldMessage>{errors.parentCode}</FieldMessage>
          </div>
          <div className="space-y-1.5 lg:col-span-2">
            <Label htmlFor="class-description">설명</Label>
            <Input id="class-description" maxLength={500} value={form.description} onChange={(e) => set('description', e.target.value)} />
          </div>
          <div className="grid grid-cols-2 gap-4">
            <div className="space-y-1.5">
              <Label htmlFor="class-icon">아이콘</Label>
              <Select value={form.icon} onValueChange={(value) => set('icon', value)}>
                <SelectTrigger id="class-icon">
                  <SelectValue />
                </SelectTrigger>
                <SelectContent>
                  {ICON_NAMES.map((name) => (
                    <SelectItem key={name} value={name}>
                      <span className="flex items-center gap-2">
                        <Icon name={name} className="size-4" />
                        {name}
                      </span>
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1.5">
              <Label htmlFor="class-order">순서</Label>
              <Input id="class-order" type="number" value={form.sortOrder} onChange={(e) => set('sortOrder', e.target.value)} />
            </div>
          </div>
          <Label className="flex items-center gap-2 font-normal sm:col-span-2 lg:col-span-3">
            <Checkbox checked={form.abstractClass} onCheckedChange={(checked) => set('abstractClass', checked === true)} />
            추상 개체유형 (객체를 직접 만들지 않고 하위 개체유형의 공통 항목만 정합니다)
          </Label>
          <FieldMessage>{errors.abstractClass}</FieldMessage>
          <Label className="mt-3 flex items-center gap-2 font-normal">
            <Checkbox checked={form.readAudited} onCheckedChange={(checked) => set('readAudited', checked === true)} />
            누가 조회했는지 감사 기록에 남깁니다. 하위 개체유형에도 적용됩니다.
          </Label>
        </section>
        <section>
          <h2 className="mb-1 text-base font-semibold">항목</h2>
          <p className="mb-3 text-muted-foreground">같은 속성에 다른 이름을 붙여 여러 번 쓸 수 있습니다. 대표 항목은 객체의 이름이 됩니다.</p>
          <FieldMessage>{errors.fields}</FieldMessage>
          <p className="mb-3 text-muted-foreground">제한한 항목은 역할의 권한에서 따로 허용한 사람만 보고 고칩니다.</p>
          <FieldEditor inherited={inherited} fields={fields} errors={errors} editable={editable} onChange={setFields} />
        </section>
      </fieldset>
    </form>
  )
}
