#!/usr/bin/env bash
# 서버와 화면을 빌드한다. Codespace를 만들 때 한 번 실행된다.
set -euo pipefail
cd "$(dirname "$0")/../../apps"

(cd cmdb-server && bash ./mvnw -q -DskipTests package)
(cd cmdb-web && npm ci --no-audit --no-fund && npm run build)
