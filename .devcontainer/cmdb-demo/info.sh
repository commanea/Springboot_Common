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

# 휴대폰과 같은 주소로 서버까지 닿는지 확인한다. 로그인하지 않은 요청이므로 401이 정상이다.
if [ -n "${GITHUB_TOKEN:-}" ] && [ -n "${CODESPACE_NAME:-}" ]; then
  answer="$(curl -s -m 20 -w ' %{http_code}' -X POST -H "X-Github-Token: $GITHUB_TOKEN" -H "Origin: $url" \
    -H 'X-Requested-With: cmdb-demo' "$url/api/v1/auth/refresh" | tail -c 200)"
  case "$answer" in
    *UNAUTHENTICATED*) echo "연결 확인: 정상" ;;
    *)
      inside="$(curl -s -m 10 -w ' %{http_code}' http://localhost:5173/api/v1/auth/options | tail -c 200)"
      echo "연결 확인: 실패 (밖: $answer / 안: $inside)"
      ;;
  esac
fi

printf '\n주소     %s\nID       admin\n비밀번호 %s\n\n' "$url" "$DEMO_PASSWORD"
