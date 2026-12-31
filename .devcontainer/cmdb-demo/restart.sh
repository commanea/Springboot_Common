#!/usr/bin/env bash
# 서버와 화면을 끄고 다시 띄운 뒤 접속할 주소를 보여 준다. 입력한 데이터는 그대로 남는다.
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
pkill -f 'cmdb-server-.*\.jar' || true
pkill -f 'vite preview' || true
sleep 3
bash "$here/start.sh"
bash "$here/info.sh"
