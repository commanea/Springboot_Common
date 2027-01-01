# cmdb-server

속성, 개체유형, 객체로 업무 데이터를 관리하는 CMDB 솔루션의 백엔드이다. 개체유형은 코드와 주석에서 클래스(`CiClass`, `/classes`)라고 부르며, 화면과 오류 문구, 문서에는 개체유형이라고 쓴다. 화면은 `cmdb-web` 프로젝트이다. 사용자와의 대화, 주석, 문서는 한국어로 쓴다.

이 폴더는 독립된 프로젝트이다. 폴더만 따로 내려받아도 빌드와 실행, Claude Code 설정이 모두 동작해야 한다.
그래서 폴더 밖의 파일이나 모듈을 참조하지 않는다. 공통 코드가 필요하면 복사해 넣는다.

기능을 만들거나 고치기 전에 `cmdb-feature-cycle` 스킬을, SQL을 쓰기 전에 `cmdb-database` 스킬을 읽는다.
전체 계획은 `docs/plan.md`, 단계별 규칙은 `docs/specs`에 있다. 코드와 명세가 다르면 함께 고친다.

## 기술 기준

- 자바 17, 스프링부트 4.2, MyBatis를 사용한다. 버전은 이 폴더의 `pom.xml`에서 바꾼다.
- 빌드 도구는 Maven이다. Gradle을 쓰지 않는다.
- DB는 MariaDB, Oracle, PostgreSQL을 모두 지원한다. 개발용 기본값은 H2이다.
- 코드 주석은 JavaDoc 기준으로 작성한다. JavaDoc 문법이 틀리면 컴파일이 실패한다.
- 스프링부트가 관리하는 라이브러리는 `pom.xml`에 버전을 적지 않는다.

## 구조

기본 패키지는 `io.github.commanea.cmdbserver`이다.

- `common`: 오류, ID, 페이지, MyBatis 자료형 변환
- `schema`: 속성과 개체유형
- `object`: 객체. `ObjectService`는 개체유형 권한을 확인하고, `ObjectStore`는 확인하지 않는다. 제한한 항목의 값은 `FieldGuard`가 감춘다. `value`는 자료형별 검사와 변환, `policy`는 개체유형별 규칙
- `file`: 업로드와 저장
- `access`: 역할별 권한
- `auth`: 로그인, JWT, 세션, 비밀번호, 2단계 인증
- `audit`: 감사 기록
- `board`: 게시판, 글, 댓글. 개체유형 권한 대신 게시판의 역할과 작성자로 권한을 정한다
- `pack`: 자산관리, 아이템관리 기본 구성. 내용은 `src/main/resources/packs/*.json`이며 파일을 더하면 목록에 나온다
- `stock`: 입출고 이력으로 재고 수량을 바꾸는 규칙
- `graph`, `excel`, `dashboard`: 관계도, 엑셀 내보내기와 가져오기, 첫 화면의 위젯과 알림 메일
- `mail`, `monitoring`: 메일 보내기, 지표와 API 문서의 접근 제한, 로그의 요청 번호
- `system`: 시스템 개체유형과 첫 관리자 생성, 메뉴와 코드 조회

## 명령

이 폴더에서 실행한다. Windows 명령 프롬프트에서는 `./`를 뺀다.

```bash
./mvnw verify                          # 빌드와 테스트 (H2)
./mvnw spring-boot:run                 # 실행 (포트 8090)
./mvnw test -Dtest=ObjectApiTests      # 테스트 하나만 실행
scripts/test-databases.sh              # MariaDB, Oracle, PostgreSQL 테스트 (Docker)
```

## 주의

- 저장소가 공개 상태이다. 비밀번호, 키, 실제 접속 주소, 업무 전문 규격을 커밋하지 않는다. 개인 설정은 `.gitignore`에 있는 `application-local.yml`에 둔다.
- `main`에 직접 푸시하지 않고 브랜치와 PR로 작업한다.
