---
name: cmdb-feature-cycle
description: Use when developing or changing any CMDB feature in cmdb-server or cmdb-web, before writing code - defines the order of spec, backend, quality check, per-database tests, frontend and integration check.
---

# CMDB 기능 개발 순서

사용자가 정한 순서이다. 앞 단계를 통과하기 전에는 다음으로 넘어가지 않는다.

1. **명세:** `docs/plan.md`에서 단계를 확인하고 `docs/specs/<번호>-<이름>.md`를 쓴다. 규칙, API, 권한, 완료 조건을 적는다.
2. **백엔드 구현:** 명세의 규칙마다 테스트를 쓰고 구현한다. SQL은 `cmdb-database` 스킬을 따른다.
3. **품질 검사:** `code-simplifier`로 바뀐 코드를 정리하고 보안 규칙(아래)을 확인한다.
4. **테스트:** `./mvnw verify`를 통과한 뒤 `scripts/test-databases.sh`로 세 DB에서도 통과시킨다.
5. **프론트엔드 구현:** `cmdb-web`에서 `cmdb-screen` 스킬을 따라 화면을 만든다.
6. **연동 확인:** 서버를 띄우고 `cmdb-web`의 `npm run e2e`를 통과시킨다.
7. **마무리:** `docs/plan.md`의 상태를 고치고 PR을 연다.

## 보안 규칙

- 서비스의 공개 메서드는 `AccessGuard`로 권한을 확인한다. 컨트롤러나 화면의 검사로 대신하지 않는다.
- 업무 데이터는 새 테이블보다 시스템 개체유형으로 먼저 검토한다. 비밀 정보는 전용 테이블에 둔다.
- `ObjectStore`는 권한을 확인하지 않는다. 개체유형 권한으로 충분하면 `ObjectService`를 쓰고, 직접 쓸 때는 `board`처럼 먼저 권한을 확인하고 테스트한다.
- 개체유형마다 다른 규칙은 `ObjectPolicy` 구현을 추가한다. `ObjectService`에 개체유형 코드로 분기하지 않는다.
- 새 자료형은 `ValueType` 구현을 추가한다.
- 비밀번호, 토큰, 객체의 값을 로그와 감사 기록에 남기지 않는다.
