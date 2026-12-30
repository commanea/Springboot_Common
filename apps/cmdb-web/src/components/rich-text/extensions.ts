import StarterKit from '@tiptap/starter-kit'

/** 서버가 허용하는 태그만 만드는 편집기 구성. 바꿀 때는 서버의 `RichTextValueType`과 맞춘다. */
export const extensions = [
  StarterKit.configure({
    heading: { levels: [1, 2, 3] },
    link: {
      openOnClick: false,
      protocols: ['http', 'https', 'mailto'],
      defaultProtocol: 'https',
      HTMLAttributes: { target: '_blank', rel: 'noopener noreferrer nofollow' },
    },
  }),
]
