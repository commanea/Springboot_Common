import { type Editor, EditorContent, useEditor, useEditorState } from '@tiptap/react'
import {
  Bold,
  Code,
  Heading1,
  Heading2,
  Heading3,
  Italic,
  Link2,
  List,
  ListOrdered,
  type LucideIcon,
  Minus,
  Redo2,
  Strikethrough,
  TextQuote,
  Underline,
  Undo2,
} from 'lucide-react'
import { useEffect, useRef, useState } from 'react'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Popover, PopoverContent, PopoverTrigger } from '@/components/ui/popover'
import { cn } from '@/lib/utils'
import { extensions } from './extensions'

export interface RichTextEditorProps {
  id: string
  label: string
  /** 처음 보여 줄 HTML. 밖에서 바뀌면 편집기도 따라간다. */
  value: string
  /** 비어 있으면 빈 문자열을 넘긴다. */
  onChange: (html: string) => void
  invalid?: boolean
  required?: boolean
  describedBy?: string
}

/** 서식 있는 텍스트의 입력란. */
export default function RichTextEditor({ id, label, value, onChange, invalid, required, describedBy }: RichTextEditorProps) {
  const latest = useRef(onChange)
  const shown = useRef(value)
  useEffect(() => {
    latest.current = onChange
  })
  const editor = useEditor({
    extensions,
    content: value,
    injectCSS: false,
    // 다시 그릴 때마다 useEditor가 편집기에 반영한다.
    editorProps: {
      attributes: {
        id,
        class: 'rich-text min-h-48 px-3 py-2 outline-none',
        role: 'textbox',
        'aria-multiline': 'true',
        'aria-label': label,
        'aria-invalid': String(!!invalid),
        'aria-required': String(!!required),
        ...(describedBy && { 'aria-describedby': describedBy }),
      },
    },
    onUpdate: ({ editor }) => {
      shown.current = editor.isEmpty ? '' : editor.getHTML()
      latest.current(shown.current)
    },
  })
  useEffect(() => {
    if (value === shown.current) return
    shown.current = value
    editor.commands.setContent(value, { emitUpdate: false })
  }, [editor, value])
  return (
    <div
      className={cn(
        'min-w-0 rounded-md border border-input bg-surface focus-within:border-ring focus-within:ring-2 focus-within:ring-ring/40',
        invalid && 'border-destructive ring-destructive/30',
      )}
    >
      <Toolbar editor={editor} />
      <EditorContent editor={editor} />
    </div>
  )
}

interface Tool {
  name: string
  label: string
  icon: LucideIcon
  attributes?: { level: number }
  run: (editor: Editor) => void
}

const heading = (level: 1 | 2 | 3, icon: LucideIcon): Tool => ({
  name: 'heading',
  label: `제목 ${level}`,
  icon,
  attributes: { level },
  run: (editor) => editor.chain().focus().toggleHeading({ level }).run(),
})

const TOOLS: Tool[] = [
  heading(1, Heading1),
  heading(2, Heading2),
  heading(3, Heading3),
  { name: 'bold', label: '굵게', icon: Bold, run: (editor) => editor.chain().focus().toggleBold().run() },
  { name: 'italic', label: '기울임', icon: Italic, run: (editor) => editor.chain().focus().toggleItalic().run() },
  { name: 'underline', label: '밑줄', icon: Underline, run: (editor) => editor.chain().focus().toggleUnderline().run() },
  { name: 'strike', label: '취소선', icon: Strikethrough, run: (editor) => editor.chain().focus().toggleStrike().run() },
  { name: 'bulletList', label: '글머리 목록', icon: List, run: (editor) => editor.chain().focus().toggleBulletList().run() },
  { name: 'orderedList', label: '번호 목록', icon: ListOrdered, run: (editor) => editor.chain().focus().toggleOrderedList().run() },
  { name: 'blockquote', label: '인용', icon: TextQuote, run: (editor) => editor.chain().focus().toggleBlockquote().run() },
  { name: 'codeBlock', label: '코드', icon: Code, run: (editor) => editor.chain().focus().toggleCodeBlock().run() },
]

function Toolbar({ editor }: { editor: Editor }) {
  const state = useEditorState({
    editor,
    selector: ({ editor }) => ({
      active: TOOLS.map((tool) => editor.isActive(tool.name, tool.attributes)),
      undo: editor.can().undo(),
      redo: editor.can().redo(),
    }),
  })
  return (
    <div role="toolbar" aria-label="서식" className="flex flex-wrap gap-0.5 border-b p-1">
      {TOOLS.map(({ label, icon: Icon, run }, index) => (
        <Button
          key={label}
          variant="ghost"
          size="icon-sm"
          aria-label={label}
          title={label}
          aria-pressed={state.active[index]}
          className={cn(state.active[index] && 'bg-accent text-accent-foreground')}
          onClick={() => run(editor)}
        >
          <Icon />
        </Button>
      ))}
      <LinkButton editor={editor} />
      <Button variant="ghost" size="icon-sm" aria-label="구분선" title="구분선" onClick={() => editor.chain().focus().setHorizontalRule().run()}>
        <Minus />
      </Button>
      <Button variant="ghost" size="icon-sm" aria-label="되돌리기" title="되돌리기" disabled={!state.undo} onClick={() => editor.chain().focus().undo().run()}>
        <Undo2 />
      </Button>
      <Button variant="ghost" size="icon-sm" aria-label="다시 하기" title="다시 하기" disabled={!state.redo} onClick={() => editor.chain().focus().redo().run()}>
        <Redo2 />
      </Button>
    </div>
  )
}

/** 고른 글에 링크를 건다. 고른 글이 없으면 주소를 그대로 넣는다. */
function LinkButton({ editor }: { editor: Editor }) {
  const [open, setOpen] = useState(false)
  const [address, setAddress] = useState('')
  const active = useEditorState({ editor, selector: ({ editor }) => editor.isActive('link') })
  const change = (next: boolean) => {
    if (next) setAddress(editor.getAttributes('link').href ?? '')
    setOpen(next)
  }
  const apply = () => {
    const text = address.trim()
    const chain = editor.chain().focus().extendMarkRange('link')
    if (!text) {
      chain.unsetLink().run()
    } else {
      const href = /^(https?:\/\/|mailto:)/i.test(text) ? text : `https://${text}`
      if (editor.state.selection.empty && !active) chain.insertContent({ type: 'text', text, marks: [{ type: 'link', attrs: { href } }] }).run()
      else chain.setLink({ href }).run()
    }
    setOpen(false)
  }
  return (
    <Popover open={open} onOpenChange={change}>
      <PopoverTrigger asChild>
        <Button variant="ghost" size="icon-sm" aria-label="링크" title="링크" aria-pressed={active} className={cn(active && 'bg-accent text-accent-foreground')}>
          <Link2 />
        </Button>
      </PopoverTrigger>
      <PopoverContent className="flex gap-2" onCloseAutoFocus={(event) => event.preventDefault()}>
        <Input
          aria-label="링크 주소"
          placeholder="https://"
          value={address}
          onChange={(event) => setAddress(event.target.value)}
          onKeyDown={(event) => {
            // 글을 쓰는 폼이 저장되지 않게 한다.
            if (event.key !== 'Enter' || event.nativeEvent.isComposing) return
            event.preventDefault()
            apply()
          }}
        />
        <Button onClick={apply}>적용</Button>
      </PopoverContent>
    </Popover>
  )
}
