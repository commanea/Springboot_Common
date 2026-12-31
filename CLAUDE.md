# Springboot_Common

공통 모듈과 여러 스프링부트 프로젝트를 한 저장소에서 관리한다. 사용자와의 대화, 주석, 문서는 한국어로 쓴다.

## 기술 기준

- 자바 17, 스프링부트 4.2를 사용한다. 버전은 각 프로젝트의 `pom.xml`에서 바꾼다.
- 빌드 도구는 Maven이다. Gradle을 쓰지 않는다.
- 코드 주석은 JavaDoc 기준으로 작성한다. JavaDoc 문법이 틀리면 컴파일이 실패한다.
- 스프링부트가 관리하는 라이브러리는 `pom.xml`에 버전을 적지 않는다.

## 구조

- `common`: 여러 프로젝트에서 재사용할 코드의 원본. 의존성으로 연결하지 않고 필요한 프로젝트에 복사해 쓴다.
- `apps/<이름>`: 독립된 스프링부트 프로젝트. 폴더만 내려받아도 빌드와 실행, Claude Code 설정이 모두 동작해야 하므로 폴더 밖을 참조하지 않는다.
- `apps/cmdb-web`: `cmdb-server`의 화면. Maven이 아닌 npm으로 빌드하므로 `apps/pom.xml`에 등록하지 않는다.
- `tools`: `new-app`이 쓰는 도구와 새 프로젝트 템플릿.
- `.devcontainer`: GitHub Codespaces에서 CMDB 솔루션을 써 보는 설정. 스크립트는 `cmdb-demo`에 있다.

기본 패키지는 `io.github.commanea`이다.

프로젝트마다 `CLAUDE.md`, `.claude`, `.mcp.json`, `mvnw`를 따로 가진다. 최상위의 같은 파일은 새 프로젝트에 복사할 원본이며, 고쳐도 이미 만든 프로젝트에는 반영되지 않는다. 한 프로젝트를 작업할 때는 그 폴더의 설정을 따른다.

## 명령

저장소의 최상위 폴더에서 실행한다. Windows 명령 프롬프트에서는 `./`를 뺀다.

```bash
./new-app my-shop 8081    # 새 프로젝트 추가
./mvnw verify             # 전체 빌드와 테스트
```

- 새 프로젝트는 직접 만들지 말고 `new-app`으로 만든다. `apps/pom.xml` 등록까지 처리한다.
- 프로젝트 하나를 빌드하거나 실행할 때는 `apps/<이름>` 폴더에서 그 폴더의 `mvnw`를 쓴다.

## 주의

- 저장소가 공개 상태이다. 비밀번호, 키, 실제 접속 주소, 업무 전문 규격을 커밋하지 않는다. 개인 설정은 `.gitignore`에 있는 `application-local.yml`에 둔다.
- `main`에 직접 푸시하지 않고 브랜치와 PR로 작업한다.
- 프로젝트별 설명은 해당 폴더의 `README.md`에 있다. 예: `apps/giro-relay-agent/README.md`
