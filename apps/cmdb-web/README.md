# cmdb-web

CMDB 솔루션의 화면입니다. React, Tailwind CSS, shadcn/ui로 만들었고 `cmdb-server`와 함께 씁니다.

## 실행

이 폴더만 내려받아도 실행할 수 있습니다. Node.js 22.12 이상이 필요합니다.

```bash
npm install
npm run dev      # http://localhost:5173
```

`/api` 요청은 `http://localhost:8090`의 서버로 전달됩니다. 다른 주소면 `.env.example`을 `.env.local`로 복사해 고칩니다.

## 확인

```bash
npm run check    # 린트, 단위 테스트, 형식 검사와 빌드
```

연동 테스트는 실제 서버로 로그인부터 권한까지 확인합니다. 데이터를 만들므로 개발용 빈 DB로 실행한 서버에만 씁니다.
서버를 실행할 때와 같은 `CMDB_ADMIN_PASSWORD`를 지정합니다. 처음 한 번은 `npx playwright install chromium`도 필요합니다.
2단계 인증 시험은 서버에 `CMDB_ENCRYPTION_KEY`가 있어야 합니다. 비밀번호 재설정 시험은 받은 메일을 파일에 적는 시험용 메일 서버가 있을 때 `CMDB_MAIL_FILE`로 그 파일을 알려 주면 실행됩니다.

```bash
CMDB_ADMIN_PASSWORD='서버와 같은 값' npm run e2e
```

## 배포

`npm run build`로 만든 `dist`를 웹 서버에 올리고 `/api`를 서버로 전달합니다. 예시는 [deploy/nginx.conf](deploy/nginx.conf)에 있습니다.

Docker를 쓰면 `cmdb-server` 폴더에서 `docker compose up -d --build`를 먼저 실행합니다. 이 폴더의 `certs`에 HTTPS 인증서를 `cmdb.crt`, `cmdb.key`로 두고 같은 명령을 실행하면 443 포트로 열립니다.

## 부품

`src/components/ui`는 shadcn/ui의 구조를 따른 부품입니다. 더 필요하면 `npx shadcn@latest add 이름`으로 추가합니다.
