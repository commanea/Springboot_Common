import { useQueryClient } from '@tanstack/react-query'
import { type FormEvent, useState } from 'react'
import { useLocation, useNavigate, useParams } from 'react-router'
import { toast } from 'sonner'
import { EmptyState, ErrorState, FieldMessage, Loading, PageHeader } from '@/components/feedback'
import { Button } from '@/components/ui/button'
import { Label } from '@/components/ui/label'
import { ApiError, api } from '@/lib/api'
import { describeConstraints } from '@/lib/labels'
import { usePermissions } from '@/lib/permissions'
import { keys, useClasses, useObject } from '@/lib/queries'
import type { CiClass, CiObject, ObjectValues } from '@/lib/types'
import { toFormValues, toRequestValues } from '@/lib/values'
import { FieldInput } from './field-input'

/** 이 화면을 여는 링크의 `state`로 넘기는 값. */
interface FormOptions {
  /** 처음에 채워 둘 값. */
  values?: ObjectValues
  /** 저장한 뒤에 돌아갈 주소. 없으면 상세 화면으로 간다. */
  returnTo?: string
}

/** 클래스의 항목대로 만들어지는 객체 등록과 수정 화면. */
export function ObjectFormPage() {
  const { classCode, id } = useParams()
  const { canClass } = usePermissions()
  const classes = useClasses()
  const object = useObject(id)
  if (classes.isError) return <ErrorState error={classes.error} onRetry={classes.refetch} />
  if (object.isError) return <ErrorState error={object.error} onRetry={object.refetch} />
  if (classes.isPending || (id && object.isPending)) return <Loading />
  const ciClass = classes.data.find((item) => item.definition.code === (object.data?.classCode ?? classCode))
  if (!ciClass || !canClass(ciClass.definition, id ? 'UPDATE' : 'CREATE')) {
    return <EmptyState title="권한이 없습니다">개체유형이 없거나 {id ? '수정' : '등록'} 권한이 없습니다.</EmptyState>
  }
  return <ObjectForm key={object.data?.version ?? 'new'} ciClass={ciClass} object={object.data} />
}

function ObjectForm({ ciClass, object }: { ciClass: CiClass; object?: CiObject }) {
  const { definition } = ciClass
  const { canField } = usePermissions()
  const fields = ciClass.fields.filter((field) => canField(field, 'UPDATE'))
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const options = (useLocation().state ?? {}) as FormOptions
  const [values, setValues] = useState<ObjectValues>(() =>
    toFormValues(fields, object?.values ?? { enabled: true, ...options.values }),
  )
  const [errors, setErrors] = useState<Record<string, string>>({})
  const [pending, setPending] = useState(false)

  const submit = async (event: FormEvent) => {
    event.preventDefault()
    setPending(true)
    const body = { values: toRequestValues(fields, values), version: object?.version ?? 0 }
    try {
      const saved = await (object
        ? api.put<CiObject>(`/objects/${object.id}`, body)
        : api.post<CiObject>(`/classes/${definition.code}/objects`, body))
      // 메뉴, 코드, 사용자도 객체이므로 화면에 쓰는 조회를 모두 새로 받는다.
      await queryClient.invalidateQueries({ refetchType: 'none' })
      await Promise.all([keys.menus, keys.me].map((queryKey) => queryClient.invalidateQueries({ queryKey })))
      queryClient.setQueryData(keys.object(saved.id), saved)
      toast.success('저장했습니다.')
      navigate(options.returnTo ?? `/objects/${saved.classCode}/${saved.id}`, { replace: true })
    } catch (e) {
      const fieldErrors = e instanceof ApiError ? e.fieldErrors : {}
      setErrors(fieldErrors)
      toast.error((e as Error).message)
      setPending(false)
      const first = fields.find((field) => fieldErrors[field.code])
      if (first) document.getElementById(`field-${first.code}`)?.focus()
    }
  }

  return (
    <form onSubmit={submit} className="max-w-3xl" noValidate>
      <PageHeader title={object ? `${object.name} 수정` : `${definition.name} 등록`} />
      <div className="space-y-5 rounded-lg border bg-surface p-5">
        {fields.map((field) => {
          const id = `field-${field.code}`
          const hint = describeConstraints(field)
          return (
            <div key={field.id} className="grid gap-1.5 sm:grid-cols-[10rem_1fr] sm:gap-4">
              <Label htmlFor={id} className="pt-2">
                {field.name}
                {field.required && (
                  <span className="ml-0.5 text-destructive" aria-hidden>
                    *
                  </span>
                )}
              </Label>
              <div className="min-w-0 space-y-1.5">
                <FieldInput
                  id={id}
                  field={field}
                  value={values[field.code]}
                  invalid={!!errors[field.code]}
                  onChange={(value) => setValues((current) => ({ ...current, [field.code]: value }))}
                />
                {hint && !errors[field.code] && <p className="text-xs text-muted-foreground">{hint}</p>}
                <FieldMessage id={`${id}-message`}>{errors[field.code]}</FieldMessage>
              </div>
            </div>
          )
        })}
      </div>
      <div className="mt-4 flex justify-end gap-2">
        <Button variant="outline" onClick={() => navigate(-1)}>
          취소
        </Button>
        <Button type="submit" disabled={pending}>
          저장
        </Button>
      </div>
    </form>
  )
}
