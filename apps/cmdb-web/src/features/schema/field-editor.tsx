import { ArrowDown, ArrowUp, Plus, X } from 'lucide-react'
import { AsyncPicker } from '@/components/async-picker'
import { FieldMessage } from '@/components/feedback'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Checkbox } from '@/components/ui/checkbox'
import { Input } from '@/components/ui/input'
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from '@/components/ui/table'
import { DATA_TYPE_LABELS } from '@/lib/labels'
import { keys } from '@/lib/queries'
import type { Attribute, ClassField } from '@/lib/types'
import { FIELD_FLAGS, type FieldDraft, canEnable, emptyField, setAttribute, setFlag } from './field-draft'

interface FieldEditorProps {
  inherited: ClassField[]
  fields: FieldDraft[]
  /** `fields[0]`이나 `fields[0].code` 형식의 오류. */
  errors: Record<string, string>
  editable: boolean
  onChange: (fields: FieldDraft[]) => void
}

/** 클래스의 항목을 더하고 고치고 순서를 바꾸는 표. */
export function FieldEditor({ inherited, fields, errors, editable, onChange }: FieldEditorProps) {
  const replace = (index: number, field: FieldDraft) => onChange(fields.map((item, i) => (i === index ? field : item)))
  const move = (index: number, step: number) => {
    const next = [...fields]
    const [field] = next.splice(index, 1)
    next.splice(index + step, 0, field)
    onChange(next)
  }
  return (
    <>
      <Table className="min-w-[60rem]">
        <TableHeader>
          <TableRow>
            <TableHead className="w-44">이름</TableHead>
            <TableHead className="w-40">코드</TableHead>
            <TableHead className="w-52">속성</TableHead>
            {FIELD_FLAGS.map((flag) => (
              <TableHead key={flag.name} className="px-1 text-center">
                {flag.label}
              </TableHead>
            ))}
            <TableHead className="w-28">
              <span className="sr-only">순서와 삭제</span>
            </TableHead>
          </TableRow>
        </TableHeader>
        <TableBody>
          {inherited.map((field) => (
            <TableRow key={field.id} className="bg-muted/40 text-muted-foreground">
              <TableCell>{field.name}</TableCell>
              <TableCell className="font-mono text-xs">{field.code}</TableCell>
              <TableCell>{field.attributeName}</TableCell>
              {FIELD_FLAGS.map(({ name }) => (
                <TableCell key={name} className="px-1 text-center">
                  <Checkbox disabled checked={field[name]} aria-label={`${field.name} ${name}`} />
                </TableCell>
              ))}
              <TableCell>
                <Badge variant="outline">{field.classCode}</Badge>
              </TableCell>
            </TableRow>
          ))}
          {fields.map((field, index) => {
            const path = `fields[${index}]`
            const message = Object.entries(errors).find(([key]) => key === path || key.startsWith(`${path}.`))?.[1]
            const label = field.name || `${index + 1}번째 항목`
            return (
              <TableRow key={field.key} className="align-top [&>td]:align-top">
                <TableCell>
                  <Input required aria-label="항목 이름" maxLength={100} value={field.name} onChange={(e) => replace(index, { ...field, name: e.target.value })} />
                  <FieldMessage>{message}</FieldMessage>
                </TableCell>
                <TableCell>
                  <Input
                    required
                    aria-label="항목 코드"
                    className="font-mono"
                    disabled={!!field.id}
                    value={field.code}
                    onChange={(e) => replace(index, { ...field, code: e.target.value })}
                  />
                </TableCell>
                <TableCell>
                  <AsyncPicker<Attribute>
                    path="/attributes"
                    queryKey={keys.attributes}
                    label={field.attribute?.name}
                    placeholder="속성 고르기"
                    ariaLabel={`${label} 속성`}
                    disabled={!!field.id || !editable}
                    onSelect={(attribute) => replace(index, setAttribute(field, attribute))}
                    renderDetail={(attribute) => <Badge variant="secondary">{DATA_TYPE_LABELS[attribute.dataType]}</Badge>}
                  />
                </TableCell>
                {FIELD_FLAGS.map(({ name, label: flagLabel }) => {
                  const fixed = field.system && !['searchable', 'listed', 'restricted'].includes(name)
                  return (
                    <TableCell key={name} className="px-1 pt-4.5 text-center">
                      <Checkbox
                        aria-label={`${label} ${flagLabel}`}
                        checked={field[name]}
                        disabled={fixed || (!field[name] && !canEnable(field, name)) || (name === 'required' && field.title)}
                        onCheckedChange={(checked) => replace(index, setFlag(field, name, checked === true))}
                      />
                    </TableCell>
                  )
                })}
                <TableCell>
                  <div className="flex pt-1">
                    <Button variant="ghost" size="icon-sm" aria-label={`${label} 위로`} disabled={index === 0} onClick={() => move(index, -1)}>
                      <ArrowUp />
                    </Button>
                    <Button variant="ghost" size="icon-sm" aria-label={`${label} 아래로`} disabled={index === fields.length - 1} onClick={() => move(index, 1)}>
                      <ArrowDown />
                    </Button>
                    <Button variant="ghost" size="icon-sm" aria-label={`${label} 빼기`} disabled={field.system} onClick={() => onChange(fields.filter((_, i) => i !== index))}>
                      <X />
                    </Button>
                  </div>
                </TableCell>
              </TableRow>
            )
          })}
        </TableBody>
      </Table>
      {editable && (
        <Button variant="outline" className="mt-3" onClick={() => onChange([...fields, emptyField({ listed: true })])}>
          <Plus />
          항목 더하기
        </Button>
      )}
    </>
  )
}
