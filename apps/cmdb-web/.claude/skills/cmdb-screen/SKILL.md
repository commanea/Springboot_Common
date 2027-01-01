---
name: cmdb-screen
description: Use when adding or changing any screen, component, or API call in cmdb-web - rules for data fetching, permissions, forms, shadcn components and the end-to-end check.
---

# CMDB 화면 만들기

1. `cmdb-server`의 `docs/specs`에서 기능의 규칙과 API를 확인한다. 응답 형식은 `src/lib/types.ts`에 먼저 적는다.
2. 새 화면이 정말 필요한지 확인한다. 개체유형과 객체로 되는 일은 `features/objects`의 공통 화면이 이미 한다. 개체유형마다 다른 기능은 상세 화면의 탭으로 더한다.
3. 화면을 `src/features/<기능>`에 만들고 `src/app.tsx`에 경로를 더한다.
4. `e2e`에 실제 서버로 확인하는 테스트를 더하고 `npm run check`와 `npm run e2e`를 통과시킨다.

## 규칙

- 서버 호출은 `lib/api.ts`의 `api`만 쓴다. 토큰 갱신과 오류 형식을 여기서 처리한다.
- 서버 데이터는 TanStack Query로 다룬다. 저장한 뒤에는 관련된 조회를 `invalidateQueries`로 새로 받는다.
- 액세스 토큰을 `localStorage`나 `sessionStorage`에 넣지 않는다.
- 권한이 없는 버튼은 `usePermissions`로 숨긴다. 실제 검사는 서버가 한다.
- 서버의 항목별 오류(`ApiError.fieldErrors`)는 그 입력란 아래에 보여 준다.
- 목록의 검색어, 조건, 정렬, 페이지는 주소에 둔다. 새로 고침과 뒤로 가기가 동작해야 한다.
- 서버가 준 글을 HTML로 넣지 않는다(`dangerouslySetInnerHTML` 금지). 서식 있는 글은 `components/rich-text`로 보여 준다.
- 색은 `index.css`의 변수만 쓴다. 밝은 화면과 어두운 화면에서 모두 확인한다.
- 불러오는 중, 비어 있음, 오류의 세 상태를 모두 만든다.
- 기본 부품은 `components/ui`에 있는 shadcn/ui를 쓰고, 없으면 `npx shadcn@latest add <이름>`으로 더한다.
