# cmdb-server

속성, 클래스, 객체로 업무 데이터를 관리하는 CMDB 솔루션의 서버입니다. 화면은 `cmdb-web` 프로젝트입니다.
전체 계획은 [docs/plan.md](docs/plan.md), 규칙과 API는 [docs/specs](docs/specs)에 있습니다.

## 실행

이 폴더만 내려받아도 실행할 수 있습니다. JDK 17 이상을 설치하고 `JAVA_HOME`을 그 위치로 지정합니다.

```bash
./mvnw spring-boot:run    # 실행 (포트 8090)
./mvnw verify             # 빌드와 테스트
```

Windows 명령 프롬프트에서는 `./`를 뺍니다. Claude Code도 이 폴더에서 열면 됩니다.

아무 설정이 없으면 `data` 폴더의 H2 파일 DB를 씁니다. 첫 실행 때 관리자 `admin`을 만들고 임시 비밀번호를 로그에 한 번 출력합니다.
처음 로그인하면 새 비밀번호로 바꿔야 합니다.

## DB 고르기

YAML에 접속 주소를 적으면 종류를 알아내어 테이블을 만들고 그 DB에 맞게 실행합니다.
이 폴더에 `application-local.yml`을 만듭니다. 이 파일은 커밋되지 않습니다.

```yaml
spring:
  datasource:
    url: jdbc:postgresql://localhost:5432/cmdb
    username: cmdb
    password: 비밀번호
cmdb:
  security:
    jwt-secret: 32바이트 이상의 임의 문자열
```

```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=local
```

| DB | 주소 |
| --- | --- |
| MariaDB 10.6 이상 | `jdbc:mariadb://서버:3306/cmdb` |
| Oracle 19c 이상 | `jdbc:oracle:thin:@//서버:1521/서비스이름` |
| PostgreSQL 14 이상 | `jdbc:postgresql://서버:5432/cmdb` |

비어 있는 DB(Oracle은 스키마)와 테이블을 만들 권한이 있는 계정을 준비합니다. DB를 바꿔도 데이터는 옮겨지지 않습니다.
테스트는 MariaDB 11.8, Oracle Free, PostgreSQL 18, H2에서 합니다.

## 환경 변수

YAML 대신 환경 변수로도 지정할 수 있습니다.

| 환경 변수 | 뜻 | 기본값 |
| --- | --- | --- |
| `CMDB_DB_URL`, `CMDB_DB_USERNAME`, `CMDB_DB_PASSWORD` | DB 접속 정보 | H2 파일 DB |
| `CMDB_JWT_SECRET` | 토큰 서명 키. 32바이트 이상. H2가 아니면 필수 | 실행할 때마다 생성 |
| `CMDB_ADMIN_PASSWORD` | 첫 관리자의 비밀번호 | 임의로 만들어 로그에 출력 |
| `CMDB_FILE_DIR` | 올린 파일을 둘 폴더 | `./data/files` |
| `CMDB_COOKIE_SECURE` | 로그인 쿠키를 HTTPS에서만 보낼지 여부 | `true` |
| `CMDB_ALLOWED_ORIGINS` | 화면을 다른 주소에서 띄울 때 그 주소 | 없음 |
| `CMDB_FORWARD_HEADERS` | nginx 같은 프록시 뒤에서 실행할 때 `native` | `none` |

## 운영할 때

- HTTPS로 접속하게 합니다. 화면과 서버를 한 주소로 묶는 nginx 예시가 `cmdb-web`의 `deploy/nginx.conf`에 있습니다.
- 프록시를 쓰면 `CMDB_FORWARD_HEADERS=native`로 두고, 사용자가 8090 포트에 직접 접속하지 못하게 막습니다.
- DB와 `CMDB_FILE_DIR`을 함께 백업합니다.
- IP별 로그인 시도 제한은 서버 메모리에 둡니다. 서버를 여러 대로 늘리면 `LoginAttemptLimiter`를 공용 저장소로 구현합니다. 계정 잠금은 DB에 있어 여러 대에서도 동작합니다.
- 올린 파일의 악성 코드 검사는 하지 않습니다.
