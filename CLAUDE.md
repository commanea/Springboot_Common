# Springboot_Common

공통 모듈과 여러 스프링부트 프로젝트를 한 저장소에서 관리한다. 사용자와의 대화, 주석, 문서는 한국어로 쓴다.

## 기술 기준

- 자바 17, 스프링부트 4.2를 사용한다. 버전은 최상위 `pom.xml`에서만 바꾼다.
- 빌드 도구는 Maven이다. Gradle을 쓰지 않는다.
- 코드 주석은 JavaDoc 기준으로 작성한다. JavaDoc 문법이 틀리면 컴파일이 실패한다.
- 스프링부트가 관리하는 라이브러리는 `pom.xml`에 버전을 적지 않는다.

## 구조

- `common`: 여러 프로젝트가 함께 쓰는 코드. 한 프로젝트만 쓰는 코드는 그 프로젝트에 둔다.
- `apps/<이름>`: 실행 가능한 스프링부트 프로젝트. `common`은 `apps/pom.xml`을 통해 자동으로 연결된다.
- `tools`: `new-app`이 쓰는 도구와 새 프로젝트 템플릿.

기본 패키지는 `io.github.commanea`이다. 앱의 컴포넌트 스캔 범위는 자기 패키지뿐이므로, `common`에 만든 스프링 빈은 자동으로 등록되지 않는다.

## 명령

저장소의 최상위 폴더에서 실행한다. Windows 명령 프롬프트에서는 `./`를 뺀다.

```bash
./new-app my-shop 8081                                    # 새 프로젝트 추가
./mvnw verify                                             # 전체 빌드와 테스트
./mvnw -pl apps/giro-relay-agent -am verify               # 프로젝트 하나만 빌드
./mvnw -pl apps/giro-relay-agent -am spring-boot:run      # 프로젝트 실행
./mvnw -pl apps/giro-relay-agent -am test -Dtest=RelayApiTests -Dsurefire.failIfNoSpecifiedTests=false   # 테스트 하나만 실행
```

- 새 프로젝트는 직접 만들지 말고 `new-app`으로 만든다. `apps/pom.xml` 등록까지 처리한다.
- `-pl`에는 `-am`을 함께 쓴다. 빼면 `common`을 찾지 못해 실패한다.

## 주의

- 저장소가 공개 상태이다. 비밀번호, 키, 실제 접속 주소, 업무 전문 규격을 커밋하지 않는다. 개인 설정은 `.gitignore`에 있는 `application-local.yml`에 둔다.
- `main`에 직접 푸시하지 않고 브랜치와 PR로 작업한다.
- 프로젝트별 설명은 해당 폴더의 `README.md`에 있다. 예: `apps/giro-relay-agent/README.md`
