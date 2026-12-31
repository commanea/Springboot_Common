#!/usr/bin/env bash
# 접속할 주소와 로그인 정보를 보여 준다.
here="$(cd "$(dirname "$0")" && pwd)"
for _ in $(seq 60); do
  curl -fs -o /dev/null http://localhost:5173/ && break
  sleep 1
done
curl -fs -o /dev/null http://localhost:5173/ || { echo "화면이 켜지지 않았습니다. $here/start.sh를 실행해 주세요."; exit 1; }
. "$here/data/secrets.env"
url="http://localhost:5173"
if [ -n "${CODESPACE_NAME:-}" ]; then
  url="https://$CODESPACE_NAME-5173.${GITHUB_CODESPACES_PORT_FORWARDING_DOMAIN:-app.github.dev}"
fi
printf '\n주소     %s\nID       admin\n비밀번호 %s\n\n' "$url" "$DEMO_PASSWORD"
