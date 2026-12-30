import { Link } from 'react-router'
import { FileLink } from '@/components/file-link'
import { RichText } from '@/components/rich-text'
import { toPlainText } from '@/components/rich-text/plain-text'
import { formatDateTime, formatNumber } from '@/lib/labels'
import type { ClassField, FieldValue, FileRef, Reference, SingleValue } from '@/lib/types'
import { toList } from '@/lib/values'

function Single({ field, value, compact }: { field: ClassField; value: SingleValue; compact?: boolean }) {
  switch (field.dataType) {
    case 'NUMBER':
      return <span className="whitespace-nowrap tabular-nums">{formatNumber(Number(value))}</span>
    case 'BOOLEAN':
      return value ? '예' : '아니오'
    case 'DATETIME':
      return formatDateTime(String(value))
    case 'CODE':
      return (value as Reference).name
    case 'CLASS': {
      const reference = value as Reference
      return (
        <Link to={`/objects/${reference.classCode}/${reference.id}`} className="text-primary hover:underline">
          {reference.name}
        </Link>
      )
    }
    case 'FILE':
      return <FileLink file={value as FileRef} />
    case 'RICH_TEXT':
      return compact ? <span className="line-clamp-1">{toPlainText(String(value))}</span> : <RichText html={String(value)} />
    case 'LONG_TEXT':
      return compact ? <span className="line-clamp-1">{String(value)}</span> : <span className="whitespace-pre-wrap">{String(value)}</span>
    default:
      return String(value)
  }
}

/** 항목의 값을 자료형에 맞게 보여 준다. */
export function ValueText({ field, value, compact }: { field: ClassField; value: FieldValue | undefined; compact?: boolean }) {
  const list = toList(value)
  if (list.length === 0) return <span className="text-muted-foreground">-</span>
  return (
    <span className="inline-flex flex-wrap gap-x-3 gap-y-1">
      {list.map((item, index) => (
        <span key={index}>
          <Single field={field} value={item} compact={compact} />
        </span>
      ))}
    </span>
  )
}
