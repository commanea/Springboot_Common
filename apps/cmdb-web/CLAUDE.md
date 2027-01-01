# cmdb-web

CMDB 솔루션의 화면이다. 서버는 `cmdb-server` 프로젝트이며, 기능의 규칙과 API는 그 프로젝트의 `docs/specs`에 있다. 사용자와의 대화, 주석, 문서는 한국어로 쓴다.

이 폴더는 독립된 프로젝트이다. 폴더만 따로 내려받아도 빌드와 실행, Claude Code 설정이 모두 동작해야 한다. 그래서 폴더 밖의 파일을 참조하지 않는다.

화면을 만들거나 고치기 전에 `cmdb-screen` 스킬을 읽는다.

## 기술 기준

- React 19, TypeScript, Vite, Tailwind CSS 4, shadcn/ui를 사용한다. 패키지 관리자는 npm이다.
- 서버 데이터는 TanStack Query, 화면 이동은 React Router를 쓴다.
- 내보내는 함수와 컴포넌트에는 JSDoc 주석을 쓴다.

## 구조

- `src/lib`: 서버 호출, 형식, 권한, 표시 형식
- `src/components/ui`: shadcn/ui 부품
- `src/components`: 여러 화면이 함께 쓰는 부품
- `src/features/auth`, `two-factor`: 로그인, 비밀번호 변경과 재설정, 2단계 인증
- `src/features/schema`: 속성과 개체유형
- `src/features/objects`: 모든 개체유형이 함께 쓰는 목록, 등록, 상세 화면. 부서와 메뉴의 계층도 여기 있다
- `src/features/boards`: 게시판, 글, 댓글
- `src/features/packs`, `graph`, `excel`, `dashboard`: 기본 구성, 관계도, 엑셀, 첫 화면의 위젯
- `src/features/codes`, `sessions`, `audit`: 공통 코드, 접속 세션, 감사 기록
- `e2e`: 실제 서버로 확인하는 테스트

## 명령

```bash
npm install        # 처음 한 번
npm run dev        # 실행 (포트 5173, /api는 localhost:8090으로 전달)
npm run check      # 형식 검사, 린트, 단위 테스트, 빌드
npm run e2e        # 화면과 서버 연동 테스트. 서버를 먼저 띄운다
```

## 주의

- 저장소가 공개 상태이다. 비밀번호, 키, 실제 접속 주소를 커밋하지 않는다. 개인 설정은 `.env.local`에 둔다.
- `main`에 직접 푸시하지 않고 브랜치와 PR로 작업한다.
