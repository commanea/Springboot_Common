import { Loader2, Plus, Upload, X } from 'lucide-react'
import { type ReactNode, useRef, useState } from 'react'
import { toast } from 'sonner'
import { AsyncPicker } from '@/components/async-picker'
import { RichTextEditor } from '@/components/rich-text'
import { Button } from '@/components/ui/button'
import { Input, Textarea } from '@/components/ui/input'
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select'
import { api } from '@/lib/api'
import { keys, useCodes } from '@/lib/queries'
import type { CiObject, ClassField, FieldValue, FileRef, Reference, SingleValue } from '@/lib/types'
import { toList } from '@/lib/values'

interface FieldInputProps {
  id: string
  field: ClassField
  value: FieldValue | undefined
  onChange: (value: FieldValue | undefined) => void
  invalid?: boolean
}

type SingleInputProps = Omit<FieldInputProps, 'value' | 'onChange'> & {
  value: SingleValue | undefined
  onChange: (value: SingleValue | undefined) => void
}

const INPUT_TYPES = { DATE: 'date', DATETIME: 'datetime-local' } as const

/** 자료형에 맞는 입력란. 여러 값이면 목록으로 입력받는다. */
export function FieldInput(props: FieldInputProps) {
  const { field, value, onChange } = props
  if (field.dataType === 'FILE') return <FileInput {...props} />
  if (field.dataType === 'CODE' || field.dataType === 'CLASS') return <LinkInput {...props} />
  if (!field.multiple) return <SingleInput {...props} value={toList(value)[0]} onChange={onChange} />
  return <ListInput {...props} />
}

function SingleInput({ id, field, value, onChange, invalid }: SingleInputProps) {
  const common = { id, 'aria-invalid': invalid, 'aria-describedby': `${id}-message`, 'aria-required': field.required }
  const text = value === undefined ? '' : String(value)
  switch (field.dataType) {
    case 'LONG_TEXT':
      return <Textarea {...common} value={text} onChange={(e) => onChange(e.target.value)} />
    case 'RICH_TEXT':
      return <RichTextEditor id={id} label={field.name} value={text} onChange={onChange} invalid={invalid} required={field.required} describedBy={`${id}-message`} />
    case 'BOOLEAN':
      return (
        <div role="radiogroup" id={id} aria-label={field.name} aria-invalid={invalid} className="flex gap-2">
          {[true, false].map((option) => (
            <Button
              key={String(option)}
              role="radio"
              aria-checked={value === option}
              variant={value === option ? 'default' : 'outline'}
              onClick={() => onChange(value === option && !field.required ? undefined : option)}
            >
              {option ? '예' : '아니오'}
            </Button>
          ))}
        </div>
      )
    case 'NUMBER':
      return <Input {...common} inputMode="decimal" className="tabular-nums" value={text} onChange={(e) => onChange(e.target.value.replaceAll(',', ''))} />
    case 'DATE':
    case 'DATETIME':
      return <Input {...common} type={INPUT_TYPES[field.dataType]} className="w-fit" value={text} onChange={(e) => onChange(e.target.value)} />
    default:
      return <Input {...common} maxLength={field.maxLength ?? undefined} value={text} onChange={(e) => onChange(e.target.value)} />
  }
}

function ListInput({ id, field, value, onChange, invalid }: FieldInputProps) {
  const list = toList(value)
  const rows: (SingleValue | undefined)[] = list.length ? list : ['']
  const replace = (index: number, item: SingleValue | undefined) => onChange(rows.map((row, i) => (i === index ? (item ?? '') : (row ?? ''))))
  return (
    <div className="space-y-2">
      {rows.map((item, index) => (
        <div key={index} className="flex gap-2">
          <SingleInput id={index === 0 ? id : `${id}-${index}`} field={field} value={item === '' ? undefined : item} invalid={invalid} onChange={(next) => replace(index, next)} />
          <Button variant="ghost" size="icon" aria-label={`${field.name} ${index + 1}번째 값 빼기`} onClick={() => onChange(list.filter((_, i) => i !== index))}>
            <X />
          </Button>
        </div>
      ))}
      <Button variant="outline" size="sm" onClick={() => onChange([...rows.map((row) => row ?? ''), ''])}>
        <Plus />값 더하기
      </Button>
    </div>
  )
}

/** 고른 객체나 파일을 하나씩 뺄 수 있는 목록. */
function Chips<T extends Reference | FileRef>({ items, onRemove }: { items: T[]; onRemove: (item: T) => void }) {
  if (items.length === 0) return null
  return (
    <ul className="flex flex-wrap gap-1.5">
      {items.map((item) => (
        <li key={item.id} className="flex items-center gap-1 rounded-md bg-secondary py-0.5 pr-0.5 pl-2.5">
          {item.name}
          <Button variant="ghost" size="icon-sm" aria-label={`${item.name} 빼기`} onClick={() => onRemove(item)}>
            <X />
          </Button>
        </li>
      ))}
    </ul>
  )
}

function LinkInput({ id, field, value, onChange, invalid }: FieldInputProps) {
  const selected = toList(value) as Reference[]
  const add = (item: Reference) => {
    if (!field.multiple) onChange(item)
    else if (!selected.some((other) => other.id === item.id)) onChange([...selected, item])
  }
  const remove = (item: Reference) => {
    const rest = selected.filter((other) => other.id !== item.id)
    onChange(field.multiple ? rest : undefined)
  }
  let picker: ReactNode
  if (field.dataType === 'CODE') {
    picker = <CodeSelect id={id} groupCode={field.codeGroup} selected={field.multiple ? undefined : selected[0]} invalid={invalid} onSelect={add} />
  } else {
    picker = (
      <AsyncPicker<CiObject>
        id={id}
        path={`/classes/${field.refClassCode}/objects?sort=name`}
        queryKey={keys.objects}
        placeholder={field.multiple || !selected[0] ? '고르기' : '바꾸기'}
        invalid={invalid}
        onSelect={({ id: targetId, name, classCode }) => add({ id: targetId, name, classCode })}
        renderDetail={(item) => <span className="shrink-0 text-xs text-muted-foreground">{item.className}</span>}
      />
    )
  }
  return (
    <div className="space-y-2">
      <Chips items={selected} onRemove={remove} />
      {picker}
    </div>
  )
}

interface CodeSelectProps {
  id: string
  groupCode: string | null
  selected?: Reference
  invalid?: boolean
  onSelect: (item: Reference) => void
}

function CodeSelect({ id, groupCode, selected, invalid, onSelect }: CodeSelectProps) {
  const codes = useCodes(groupCode)
  const items = codes.data ?? []
  const isListed = items.some((item) => item.id === selected?.id)
  return (
    <Select value={isListed ? selected?.id : ''} onValueChange={(codeId) => onSelect(items.find((item) => item.id === codeId)!)}>
      <SelectTrigger id={id} aria-invalid={invalid}>
        <SelectValue placeholder={codes.isError ? '코드를 불러오지 못했습니다' : codes.isSuccess && items.length === 0 ? '등록된 코드가 없습니다' : '고르기'} />
      </SelectTrigger>
      <SelectContent>
        {items.map((item) => (
          <SelectItem key={item.id} value={item.id}>
            {item.name}
          </SelectItem>
        ))}
      </SelectContent>
    </Select>
  )
}

type FileInputProps = Pick<FieldInputProps, 'id' | 'value' | 'onChange'> & { field: Pick<ClassField, 'multiple'> }

/** 파일을 올리고 뺀다. */
export function FileInput({ id, field, value, onChange }: FileInputProps) {
  const input = useRef<HTMLInputElement>(null)
  const [pending, setPending] = useState(false)
  const files = toList(value) as FileRef[]
  const upload = async (selected: File[]) => {
    setPending(true)
    const uploaded: FileRef[] = []
    try {
      for (const file of selected) uploaded.push(await api.upload<FileRef>(file))
    } catch (error) {
      toast.error((error as Error).message)
    } finally {
      // 일부가 실패해도 올라간 파일은 남긴다.
      if (uploaded.length) onChange(field.multiple ? [...files, ...uploaded] : uploaded[0])
      setPending(false)
    }
  }
  return (
    <div className="space-y-2">
      <Chips items={files} onRemove={(file) => onChange(field.multiple ? files.filter((other) => other.id !== file.id) : undefined)} />
      <input
        ref={input}
        id={id}
        type="file"
        className="sr-only"
        tabIndex={-1}
        multiple={field.multiple}
        onChange={(event) => {
          void upload([...(event.target.files ?? [])])
          event.target.value = ''
        }}
      />
      <Button variant="outline" disabled={pending} onClick={() => input.current?.click()}>
        {pending ? <Loader2 className="animate-spin" /> : <Upload />}
        파일 올리기
      </Button>
    </div>
  )
}
