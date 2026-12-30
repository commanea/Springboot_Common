import { ListFilter, X } from 'lucide-react'
import { type FormEvent, useState } from 'react'
import { Button } from '@/components/ui/button'
import { Popover, PopoverContent, PopoverTrigger } from '@/components/ui/popover'
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select'
import { useCodes, useObject } from '@/lib/queries'
import type { ClassField, DataType, FieldValue, Reference } from '@/lib/types'
import { toRequestValues } from '@/lib/values'
import { FieldInput } from './field-input'

const OPERATORS: Partial<Record<DataType, { value: string; label: string }[]>> = {
  TEXT: [
    { value: 'contains', label: '포함' },
    { value: 'eq', label: '같음' },
  ],
  LONG_TEXT: [{ value: 'contains', label: '포함' }],
  NUMBER: [
    { value: 'gte', label: '이상' },
    { value: 'lte', label: '이하' },
    { value: 'eq', label: '같음' },
  ],
  DATE: [
    { value: 'gte', label: '이후' },
    { value: 'lte', label: '이전' },
    { value: 'eq', label: '같음' },
  ],
  DATETIME: [
    { value: 'gte', label: '이후' },
    { value: 'lte', label: '이전' },
  ],
  BOOLEAN: [{ value: 'eq', label: '같음' }],
  CODE: [{ value: 'eq', label: '같음' }],
  CLASS: [{ value: 'eq', label: '같음' }],
}

interface FilterBarProps {
  fields: ClassField[]
  /** `항목:연산:값` 형식의 조건. */
  filters: string[]
  onChange: (filters: string[]) => void
}

/** 항목별 검색 조건을 더하고 빼는 줄. */
export function FilterBar({ fields, filters, onChange }: FilterBarProps) {
  const [open, setOpen] = useState(false)
  return (
    <>
      <Popover open={open} onOpenChange={setOpen}>
        <PopoverTrigger asChild>
          <Button variant="outline">
            <ListFilter />
            조건
          </Button>
        </PopoverTrigger>
        <PopoverContent>
          <FilterForm
            fields={fields.filter((field) => OPERATORS[field.dataType])}
            onAdd={(filter) => {
              onChange([...filters.filter((other) => other !== filter), filter])
              setOpen(false)
            }}
          />
        </PopoverContent>
      </Popover>
      {filters.map((filter) => (
        <FilterChip key={filter} filter={filter} fields={fields} onRemove={() => onChange(filters.filter((other) => other !== filter))} />
      ))}
    </>
  )
}

function FilterForm({ fields, onAdd }: { fields: ClassField[]; onAdd: (filter: string) => void }) {
  const [code, setCode] = useState(fields[0].code)
  const field = fields.find((item) => item.code === code)!
  const operators = OPERATORS[field.dataType]!
  const [operator, setOperator] = useState(operators[0].value)
  const [value, setValue] = useState<FieldValue>()
  const single = { ...field, multiple: false, required: false }

  const submit = (event: FormEvent) => {
    event.preventDefault()
    // 이 창은 React 트리에서 다른 양식 안에 있을 수 있다.
    event.stopPropagation()
    const converted = toRequestValues([single], { [code]: value })[code]
    if (converted !== null) onAdd(`${code}:${operator}:${converted}`)
  }
  return (
    <form onSubmit={submit} className="space-y-3">
      <Select
        value={code}
        onValueChange={(next) => {
          setCode(next)
          setOperator(OPERATORS[fields.find((item) => item.code === next)!.dataType]![0].value)
          setValue(undefined)
        }}
      >
        <SelectTrigger aria-label="조건 항목">
          <SelectValue />
        </SelectTrigger>
        <SelectContent>
          {fields.map((item) => (
            <SelectItem key={item.id} value={item.code}>
              {item.name}
            </SelectItem>
          ))}
        </SelectContent>
      </Select>
      {operators.length > 1 && (
        <Select value={operator} onValueChange={setOperator}>
          <SelectTrigger aria-label="비교 방법">
            <SelectValue />
          </SelectTrigger>
          <SelectContent>
            {operators.map((item) => (
              <SelectItem key={item.value} value={item.value}>
                {item.label}
              </SelectItem>
            ))}
          </SelectContent>
        </Select>
      )}
      {field.dataType === 'LONG_TEXT' ? (
        <FieldInput id="filter-value" field={{ ...single, dataType: 'TEXT', maxLength: 200 }} value={value} onChange={setValue} />
      ) : (
        <FieldInput id="filter-value" field={single} value={value} onChange={setValue} />
      )}
      <Button type="submit" size="sm" className="w-full">
        조건 더하기
      </Button>
    </form>
  )
}

function FilterChip({ filter, fields, onRemove }: { filter: string; fields: ClassField[]; onRemove: () => void }) {
  const [code, operator, ...rest] = filter.split(':')
  const field = fields.find((item) => item.code === code)
  const value = rest.join(':')
  const label = OPERATORS[field?.dataType ?? 'TEXT']?.find((item) => item.value === operator)?.label ?? operator
  return (
    <span className="flex h-9 items-center gap-1 rounded-md bg-accent pr-1 pl-2.5 text-accent-foreground">
      <span className="max-w-60 truncate">
        {field?.name ?? code} {label === '같음' ? '=' : label} {field ? <FilterValue field={field} value={value} /> : value}
      </span>
      <Button variant="ghost" size="icon-sm" aria-label={`${field?.name ?? code} 조건 빼기`} onClick={onRemove}>
        <X />
      </Button>
    </span>
  )
}

/** 주소에는 ID만 있으므로 이름을 찾아 보여 준다. */
function FilterValue({ field, value }: { field: ClassField; value: string }) {
  const codes = useCodes(field.dataType === 'CODE' ? field.codeGroup : null)
  const object = useObject(field.dataType === 'CLASS' ? value : undefined)
  if (field.dataType === 'BOOLEAN') return value === 'true' ? '예' : '아니오'
  if (field.dataType === 'DATETIME') return new Date(value).toLocaleString('ko-KR')
  const found: Reference | undefined = codes.data?.find((item) => item.id === value) ?? object.data
  return found?.name ?? (field.dataType === 'CODE' || field.dataType === 'CLASS' ? '…' : value)
}
