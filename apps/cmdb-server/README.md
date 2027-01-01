# cmdb-server

속성, 개체유형, 객체로 업무 데이터를 관리하는 CMDB 솔루션의 서버입니다. 화면은 `cmdb-web` 프로젝트입니다.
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

## Docker로 실행

`.env.example`을 `.env`로 복사해 비밀번호와 키를 채우면 PostgreSQL과 함께 실행됩니다. 이어서 `cmdb-web`의 README를 따라 화면을 띄웁니다.

```bash
docker compose up -d --build
```

서버의 포트는 밖에 열리지 않습니다. 첨부와 로그는 `server-data`, DB는 `db-data` 볼륨에 남습니다. `docker compose down -v`는 볼륨까지 지우니 쓰지 않습니다.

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
| `CMDB_ENCRYPTION_KEY` | 2단계 인증의 비밀키를 암호화할 키. 32바이트 이상. 없으면 2단계 인증을 켤 수 없음 | 없음 |
| `CMDB_TWO_FACTOR_REQUIRED` | 모든 사용자에게 2단계 인증을 요구할지 여부 | `false` |
| `CMDB_PASSWORD_MAX_DAYS` | 비밀번호를 바꿔야 하는 날수. 0이면 만료하지 않음 | `0` |
| `CMDB_DORMANT_DAYS` | 로그인하지 않은 계정을 멈추는 날수. 0이면 멈추지 않음 | `0` |
| `CMDB_ADMIN_ALLOWED_IPS` | 관리자가 접속할 수 있는 주소나 대역. 쉼표로 나눔. 예: `10.0.0.0/8, 127.0.0.1` | 제한 없음 |
| `CMDB_AUDIT_RETENTION_DAYS` | 감사 기록을 보관할 날수. 365 이상. 0이면 지우지 않음 | `0` |
| `CMDB_LOG_FILE` | 로그를 남길 파일. 50MB마다 나누고 90일, 5GB까지 보관 | 화면에만 출력 |
| `CMDB_MAIL_HOST`, `CMDB_MAIL_PORT` | 메일 서버. 지정하면 비밀번호 재설정과 계정 알림 메일을 보냄 | 없음, `587` |
| `CMDB_MAIL_USERNAME`, `CMDB_MAIL_PASSWORD`, `CMDB_MAIL_FROM` | 메일 계정과 보내는 주소 | 없음 |
| `CMDB_MAIL_AUTH`, `CMDB_MAIL_TLS` | 메일 서버의 로그인과 STARTTLS 사용 여부 | `true` |
| `CMDB_ALERT_CRON`, `CMDB_TIME_ZONE` | 알림 메일을 보내는 때(초 분 시 일 월 요일)와 시간대 | `0 0 8 * * *`, `Asia/Seoul` |
| `CMDB_PUBLIC_URL` | 사용자가 접속하는 화면 주소. 메일의 링크에 씀. 예: `https://cmdb.example.com` | 없음 |
| `CMDB_API_DOCS` | API 문서를 열지 여부. `/swagger-ui/index.html` | `false` |
| `CMDB_METRICS_TOKEN` | `/actuator/prometheus`를 볼 때 보낼 토큰. 없으면 아무도 볼 수 없음 | 없음 |

## 운영할 때

- HTTPS로 접속하게 합니다. 화면과 서버를 한 주소로 묶는 nginx 예시가 `cmdb-web`의 `deploy/nginx.conf`에 있습니다.
- 프록시를 쓰면 `CMDB_FORWARD_HEADERS=native`로 두고, 사용자가 8090 포트에 직접 접속하지 못하게 막습니다.
- DB와 `CMDB_FILE_DIR`을 함께 백업합니다. DB별 명령과 복원 방법은 [docs/backup.md](docs/backup.md)에 있습니다.
- `CMDB_ENCRYPTION_KEY`는 바꾸거나 잃어버리면 안 됩니다. 2단계 인증을 켠 사용자가 복구 코드로만 로그인할 수 있으며, 복구 코드도 없으면 관리자가 계정 화면에서 풀어 줘야 합니다. 관리자가 한 명뿐이고 본인이 막혔다면 DB의 `sys_two_factor`에서 그 사용자의 행을 지웁니다.
- `CMDB_ADMIN_ALLOWED_IPS`를 잘못 적으면 관리자가 로그인하지 못합니다. 값을 고치고 서버를 다시 시작합니다. Docker Desktop처럼 접속 주소가 모두 같게 보이는 환경에서는 쓰지 않습니다.
- 사용자가 오류를 알려 오면 응답의 `X-Request-Id` 값으로 로그를 찾습니다.
- 지표는 Prometheus로 모읍니다. 설정과 알림 규칙의 예시는 [docs/monitoring](docs/monitoring)에 있습니다.
- 처리할 수 있는 양과 재는 방법은 [docs/load-test.md](docs/load-test.md)에 있습니다.
- IP별 로그인 시도 제한은 서버 메모리에 둡니다. 서버를 여러 대로 늘리면 `LoginAttemptLimiter`를 공용 저장소로 구현합니다. 계정 잠금은 DB에 있어 여러 대에서도 동작합니다.
- 올린 파일의 악성 코드 검사는 하지 않습니다.
