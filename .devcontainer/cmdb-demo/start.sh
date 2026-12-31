#!/usr/bin/env bash
# 서버를 띄우고 예시 데이터를 넣은 뒤 화면을 띄운다. Codespace를 켤 때마다 실행된다.
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
apps="$here/../../apps"
data="$here/data"
mkdir -p "$data"
cd "$data"

# 저장소가 공개되어 있으므로 비밀번호와 키는 Codespace마다 새로 만들고 커밋하지 않는다.
if [ ! -f secrets.env ]; then
  umask 077
  {
    echo "CMDB_ADMIN_PASSWORD=$(openssl rand -hex 16)-Aa1"
    echo "DEMO_PASSWORD=Cmdb-$(shuf --random-source=/dev/urandom -i 10000000-99999999 -n 1)"
    echo "CMDB_JWT_SECRET=$(openssl rand -hex 32)"
    echo "CMDB_ENCRYPTION_KEY=$(openssl rand -hex 32)"
  } > secrets.env
fi
set -a
. ./secrets.env
set +a

# Codespace가 정해 준 화면의 주소에서 온 요청만 받는다.
# Codespaces의 프록시가 Origin을 localhost로 바꾸어 전달하기도 하므로 그 주소도 허용한다.
if [ -n "${CODESPACE_NAME:-}" ]; then
  domain="${GITHUB_CODESPACES_PORT_FORWARDING_DOMAIN:-app.github.dev}"
  origins="https://$CODESPACE_NAME-5173.$domain"
  for local in localhost:5173 localhost; do
    origins="$origins,http://$local,https://$local"
  done
  export CMDB_ALLOWED_ORIGINS="$origins"
  export __VITE_ADDITIONAL_SERVER_ALLOWED_HOSTS="$CODESPACE_NAME-5173.$domain"
fi

is_up() { curl -fs -o /dev/null "$1"; }

if ! is_up http://localhost:8090/actuator/health; then
  jar="$(ls "$apps"/cmdb-server/target/cmdb-server-*.jar | head -1)"
  setsid nohup java -jar "$jar" > server.log 2>&1 < /dev/null &
  server=$!
  for _ in $(seq 120); do
    if is_up http://localhost:8090/actuator/health || ! kill -0 "$server" 2>/dev/null; then break; fi
    sleep 1
  done
fi
is_up http://localhost:8090/actuator/health || { echo "서버가 켜지지 않았습니다. $data/server.log를 확인해 주세요."; exit 1; }

if [ ! -f seeded ]; then
  node "$here/seed.mjs"
  touch seeded
fi

if ! is_up http://localhost:5173/; then
  cd "$apps/cmdb-web"
  setsid nohup npm run preview > "$data/web.log" 2>&1 < /dev/null &
fi
