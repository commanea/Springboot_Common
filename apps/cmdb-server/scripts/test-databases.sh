#!/bin/sh
# MariaDB, Oracle, PostgreSQL을 Docker로 띄우고 같은 테스트를 각각 실행한다.
# 사용법: scripts/test-databases.sh [mariadb|oracle|postgresql ...]
cd "$(dirname "$0")/.." || exit 1
[ $# -eq 0 ] && set -- mariadb oracle postgresql
prefix=cmdb-test-$$
work=$(mktemp -d)
trap 'for d in mariadb oracle postgresql; do docker rm -fv "$prefix-$d" >/dev/null 2>&1; done; rm -rf "$work"' EXIT
trap 'exit 130' INT TERM

start() {
    case $1 in
        mariadb) docker run -d --name "$prefix-$1" -p 127.0.0.1::3306 -e MARIADB_RANDOM_ROOT_PASSWORD=1 \
            -e MARIADB_DATABASE=cmdb -e MARIADB_USER=cmdb -e MARIADB_PASSWORD=cmdb mariadb:11.8 ;;
        oracle) docker run -d --name "$prefix-$1" -p 127.0.0.1::1521 -e ORACLE_RANDOM_PASSWORD=yes \
            -e APP_USER=cmdb -e APP_USER_PASSWORD=cmdb gvenzl/oracle-free:slim-faststart ;;
        postgresql) docker run -d --name "$prefix-$1" -p 127.0.0.1::5432 -e POSTGRES_DB=cmdb \
            -e POSTGRES_USER=cmdb -e POSTGRES_PASSWORD=cmdb postgres:18 ;;
        *) echo "지원하지 않는 DB: $1" >&2; return 1 ;;
    esac
}

ready() {
    case $1 in
        mariadb) docker exec "$prefix-$1" mariadb -h127.0.0.1 -ucmdb -pcmdb cmdb -e 'SELECT 1' ;;
        oracle) docker logs "$prefix-$1" 2>&1 | grep -q 'DATABASE IS READY TO USE' ;;
        postgresql) docker exec "$prefix-$1" psql -h127.0.0.1 -Ucmdb -c 'SELECT 1' cmdb ;;
    esac >/dev/null 2>&1
}

run_tests() {
    n=0
    until ready "$1"; do
        n=$((n + 1)); [ $n -gt 90 ] && { echo "$1이 시작되지 않았습니다."; return 1; }
        sleep 2
    done
    address=$(docker port "$prefix-$1" | head -1 | sed 's/.*-> //')
    case $1 in
        mariadb) url="jdbc:mariadb://$address/cmdb" ;;
        oracle) url="jdbc:oracle:thin:@//$address/FREEPDB1" ;;
        postgresql) url="jdbc:postgresql://$address/cmdb" ;;
    esac
    # 동시에 실행하므로 결과 폴더를 나눈다. 클래스는 미리 컴파일해 둔 것을 쓴다.
    CMDB_TEST_DB=$1 CMDB_DB_URL=$url CMDB_DB_USERNAME=cmdb CMDB_DB_PASSWORD=cmdb \
        ./mvnw -q surefire:test -Dsurefire.reportNameSuffix="$1" \
        -Dsurefire.tempDir="surefire-$1"
}

for db in "$@"; do start "$db" >/dev/null || exit 1; done
./mvnw -q test-compile || exit 1
for db in "$@"; do
    ( run_tests "$db" >"$work/$db.log" 2>&1; echo $? >"$work/$db.exit" ) &
done
wait

status=0
for db in "$@"; do
    if [ "$(cat "$work/$db.exit")" = 0 ]; then
        echo "$db: 통과"
    else
        echo "$db: 실패"; tail -60 "$work/$db.log"; status=1
    fi
done
exit $status
