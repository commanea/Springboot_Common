/** 목록처럼 좁은 곳에 보여 줄 글자만 꺼낸다. 해석만 하고 화면에 넣지 않으므로 스크립트가 실행되지 않는다. */
export function toPlainText(html: string) {
  return new DOMParser().parseFromString(html.replaceAll(/<\/(p|h[1-3]|li|pre)>/g, ' $&'), 'text/html').body.textContent.trim()
}
