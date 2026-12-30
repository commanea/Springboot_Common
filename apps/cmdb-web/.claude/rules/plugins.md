# 저장소에 포함된 플러그인 사용 규칙

사용자의 지시와 프로젝트 규칙이 아래 플러그인의 지침보다 항상 우선한다.

## Superpowers

- 대화를 시작하면 `using-superpowers` 스킬을 먼저 읽고 따른다. 서브에이전트로 실행 중이면 건너뛴다.
- 스킬 문서의 `superpowers:<이름>`은 이 저장소의 `<이름>` 스킬을 뜻한다. 예: `superpowers:brainstorming`은 `brainstorming`.

## Code Simplifier

- `code-simplifier` 에이전트 문서의 ES 모듈, `function` 키워드, React 항목은 자바 코드에 적용하지 않는다.
- 자바 코드를 정리할 때 JavaDoc 주석은 지우지 않는다.

## Context7

- 라이브러리나 프레임워크의 사용법은 Context7에서 확인한다.
- `context7` MCP 도구가 있으면 그것을 쓰고, 없으면 `context7-docs` 스킬을 쓴다.
