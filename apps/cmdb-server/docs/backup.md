# 백업과 복원

DB와 `CMDB_FILE_DIR`(올린 파일)을 같은 날짜로 함께 보관합니다. DB만 복원하면 첨부 파일을 열 수 없습니다.

`CMDB_ENCRYPTION_KEY`와 `CMDB_JWT_SECRET`은 백업에 들어 있지 않습니다. 비밀번호 관리 도구처럼 백업과 다른 곳에 보관하세요.
암호화 키를 잃으면 2단계 인증을 켠 사용자는 복구 코드로만 로그인할 수 있습니다.

## 순서

1. DB를 먼저, 파일 폴더를 나중에 백업합니다. 이 순서면 DB에 있는 파일이 폴더에 빠지지 않습니다.
2. 하루에 한 번 이상 받고, 서버와 다른 장비로 옮깁니다. 백업에는 개인정보가 있으므로 암호화해 둡니다.
3. 석 달에 한 번은 새 DB에 복원해 로그인하고 첨부 파일을 열어 봅니다.

아래 명령의 `cmdb`는 DB 이름과 계정입니다. 비밀번호는 명령에 적지 않고 물을 때 입력하거나 DB가 제공하는 비밀번호 파일을 씁니다.

## MariaDB

```bash
mariadb-dump -u cmdb -p --single-transaction --no-tablespaces cmdb > cmdb.sql

# 비어 있는 DB cmdb_restore를 만든 뒤
mariadb -u cmdb -p cmdb_restore < cmdb.sql
```

## PostgreSQL

```bash
pg_dump -U cmdb -Fc -f cmdb.dump cmdb

createdb -U cmdb cmdb_restore
pg_restore -U cmdb --no-owner --exit-on-error -d cmdb_restore cmdb.dump
```

## Oracle

`cmdb_backup`은 서버의 백업 폴더를 가리키는 디렉터리 객체입니다. 처음 한 번 `CREATE DIRECTORY cmdb_backup AS '/백업/폴더'`로 만듭니다.

```bash
expdp system@서비스 schemas=cmdb directory=cmdb_backup dumpfile=cmdb.dmp

# 권한을 준 계정 cmdb_restore를 만든 뒤
impdp system@서비스 schemas=cmdb remap_schema=cmdb:cmdb_restore exclude=user directory=cmdb_backup dumpfile=cmdb.dmp
```

## H2

서버를 끄고 `data` 폴더를 복사합니다. 켜져 있는 동안 복사한 파일은 깨질 수 있습니다. 운영에는 다른 DB를 권합니다.

## 복원한 뒤

1. `CMDB_DB_URL`을 복원한 DB로, `CMDB_FILE_DIR`을 복원한 폴더로 바꾸고 백업할 때와 같은 키로 서버를 켭니다. 테이블이 옛 버전이면 켤 때 자동으로 맞춥니다.
2. 관리자로 로그인해 객체 수와 첨부 파일을 확인합니다.
3. 유출 때문에 복원했다면 `CMDB_JWT_SECRET`을 바꿉니다. 발급된 액세스 토큰이 모두 무효가 됩니다. 로그인 세션은 사용자별로 끊습니다.

## 확인한 것

2026-12-30에 MariaDB 11.8, PostgreSQL 18, Oracle Free, H2에서 위 방법으로 백업해 새 DB에 복원하고, 관리자 로그인과 객체 수가 같은지 확인했습니다.
PostgreSQL은 객체 10만 건의 백업이 15MB였고 백업에 2초, 복원에 4초 걸렸습니다.
같은 날 PostgreSQL에서 첨부가 있는 객체 5개를 파일 폴더와 함께 새 위치로 복원하고, 내려받은 파일이 원본과 같은지 확인했습니다.
