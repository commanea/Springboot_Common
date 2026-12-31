import { EditorContent, useEditor } from '@tiptap/react'
import { extensions } from './extensions'

/** 서식 있는 텍스트를 보여 준다. HTML을 그대로 넣지 않고 편집기의 문서 구조로 해석해 모르는 태그를 버린다. */
export default function RichTextView({ html }: { html: string }) {
  const editor = useEditor(
    { extensions, content: html, editable: false, injectCSS: false, editorProps: { attributes: { class: 'rich-text', role: 'document' } } },
    [html],
  )
  return <EditorContent editor={editor} />
}
