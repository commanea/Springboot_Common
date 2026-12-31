# Springboot_Common

공통 모듈과 여러 스프링부트 프로젝트를 함께 관리하는 저장소입니다.

- 자바 17 (JDK 17 이상을 설치하고 `JAVA_HOME`을 그 위치로 지정합니다)
- 스프링부트 4.2
- Maven (함께 들어 있는 `mvnw`를 쓰므로 따로 설치하지 않아도 됩니다)

## 구조

```
common      여러 프로젝트에 복사해 쓰는 공통 코드
apps        독립된 스프링부트 프로젝트를 하나씩 두는 폴더
tools       새 프로젝트를 만드는 도구와 템플릿
pom.xml     모든 프로젝트를 한꺼번에 빌드하는 설정
```

## 새 프로젝트 추가

```bash
./new-app my-shop 8081
```

마지막 숫자는 서버 포트이고, 빼면 8080을 씁니다.

`apps/my-shop`이 만들어지고 전체 빌드에 자동으로 등록됩니다. Maven Wrapper와 Claude Code 설정도 함께 들어갑니다.
이름에는 영문 소문자, 숫자, 하이픈만 쓸 수 있습니다.

프로젝트를 빼려면 `apps` 아래의 해당 폴더와 `apps/pom.xml`의 `<module>` 줄을 함께 지웁니다.

## 프로젝트

| 이름 | 내용 | 실행 |
| --- | --- | --- |
| [giro-relay-agent](apps/giro-relay-agent/README.md) | 데이터와 파일을 외부 시스템으로 보내는 에이전트 | `./mvnw spring-boot:run` |
| [cmdb-server](apps/cmdb-server/README.md) | CMDB 솔루션의 서버 (포트 8090) | `./mvnw spring-boot:run` |
| [cmdb-web](apps/cmdb-web/README.md) | CMDB 솔루션의 화면 (포트 5173, npm으로 빌드) | `npm install && npm run dev` |

CMDB 솔루션은 설치하지 않고 [브라우저에서 써 볼 수 있습니다](.devcontainer/cmdb-demo/README.md).

## 프로젝트 하나만 내려받기

`apps` 아래의 폴더는 각각 독립되어 있어 하나만 받아도 빌드, 실행, Claude Code 설정이 모두 동작합니다.

```bash
git clone --filter=blob:none --sparse https://github.com/commanea/Springboot_Common.git
cd Springboot_Common
git sparse-checkout set apps/giro-relay-agent
cd apps/giro-relay-agent
```

## 자주 쓰는 명령

| 할 일 | 명령 |
| --- | --- |
| 전체 빌드와 테스트 | `./mvnw verify` |
| 프로젝트 하나 실행 | `apps/my-shop` 폴더에서 `./mvnw spring-boot:run` |
| 프로젝트 하나만 빌드 | `apps/my-shop` 폴더에서 `./mvnw verify` |

Windows 명령 프롬프트에서는 `./`를 빼고 `mvnw`, `new-app`처럼 씁니다.

실행 파일은 `apps/my-shop/target`에 만들어집니다.

## Claude Code 플러그인

Context7, Superpowers, Code Simplifier, CLAUDE.md Management가 저장소에 들어 있습니다.
이 저장소에서만 적용되며 따로 설치하지 않아도 됩니다. 출처와 버전은 `.claude/third-party/README.md`에 있습니다.

- PC에서는 저장소 폴더에서 Claude Code를 처음 열 때 폴더 신뢰와 `context7` 서버 사용을 한 번씩 승인합니다.
- 같은 플러그인을 계정이나 PC에 따로 설치하면 기능이 중복되므로 설치하지 않습니다.

## 규칙

- 프로젝트는 폴더 밖의 파일이나 모듈을 참조하지 않습니다. `common`의 코드는 필요한 프로젝트에 복사해 씁니다.
- 코드 주석은 JavaDoc 기준으로 작성합니다. JavaDoc 문법이 틀리면 컴파일이 실패합니다.
- 스프링부트와 자바 버전은 각 프로젝트의 `pom.xml`에서 바꿉니다.
- Claude Code 설정도 프로젝트마다 따로 관리합니다. 최상위 설정을 고쳐도 이미 만든 프로젝트에는 반영되지 않습니다.
- 저장소가 공개 상태인 동안에는 비밀번호나 키를 커밋하지 않습니다.
