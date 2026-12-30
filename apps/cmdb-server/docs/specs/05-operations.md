# 5단계 명세: 로그인 강화와 운영

## 1. 2단계 인증

- 인증 앱(TOTP, RFC 6238: SHA-1, 6자리, 30초)을 쓴다. 서버와 앱의 시계 차이는 앞뒤 30초까지 받아들이고, 한 번 쓴 코드는 다시 받지 않는다.
- 사용자가 계정 메뉴에서 켜고 끈다. 켤 때는 비밀번호와 코드를, 끌 때는 비밀번호와 코드(또는 복구 코드)를 확인한다.
- 켜면 복구 코드 10개를 한 번만 보여 준다. 코드마다 한 번 쓸 수 있고 해시만 저장한다.
- 비밀키는 `CMDB_ENCRYPTION_KEY`로 암호화(AES-256-GCM)해 저장한다. 이 값이 없으면 기능을 켤 수 없다. 값을 바꾸면 인증 앱의 코드를 확인하지 못하므로 복구 코드로 로그인하거나 관리자가 풀어야 한다.
- `CMDB_TWO_FACTOR_REQUIRED=true`이면 켜지 않은 사용자는 설정을 마칠 때까지 다른 기능을 쓸 수 없다.
- 로그인: 비밀번호가 맞으면 세션 대신 5분 동안 쓸 수 있는 확인용 토큰을 준다. 코드를 틀리면 비밀번호를 틀린 것과 같이 세어 계정을 잠근다.
- 휴대전화를 잃어버린 사용자는 `security` 수정 권한이 있는 관리자가 풀어 준다. 자기보다 권한이 많은 사용자는 풀지 못한다.

## 2. 메일로 비밀번호 재설정

- `CMDB_MAIL_HOST`와 `CMDB_MAIL_FROM`, `CMDB_PUBLIC_URL`을 지정했을 때만 로그인 화면에 나온다.
- 로그인 ID를 넣으면 사용자의 이메일로 링크를 보낸다. 계정이나 이메일이 없어도 같은 답을 같은 속도로 준다.
- 링크는 30분 동안 한 번만 쓸 수 있고, 새로 요청하거나 비밀번호가 바뀌면 앞의 링크는 못 쓴다. 같은 사용자에게는 1분에 한 번만 보낸다.
- 링크의 주소는 요청한 주소가 아니라 `CMDB_PUBLIC_URL`로 만든다. 토큰은 서버 로그에 남지 않도록 `#` 뒤에 둔다.
- 비밀번호 규칙을 똑같이 적용하고, 바꾸면 모든 세션을 끊는다. 2단계 인증은 풀리지 않는다.

## 3. 사용자에게 보내는 알림

메일이 설정되어 있으면 비밀번호가 바뀌었을 때, 계정이 잠겼을 때, 2단계 인증이 꺼졌을 때, 복구 코드를 썼을 때 본인에게 알린다. 메일을 보내지 못해도 하던 일은 되돌리지 않는다.

## 4. API 문서

`CMDB_API_DOCS=true`이면 `/swagger-ui.html`에서 API를 보고 시험할 수 있다. 설명은 컨트롤러의 JavaDoc에서 만든다. 운영에서는 끈다.

## 5. 지표

- `/actuator/prometheus`에서 Prometheus 형식의 지표를 준다. `CMDB_METRICS_TOKEN`을 `Authorization: Bearer`로 보내야 하고, 값을 지정하지 않으면 아무도 볼 수 없다.
- 기본 지표 외에 `cmdb_audit_events_total{event, success}`와 `cmdb_mail_total{result}`가 있다.
- 알림 규칙의 예시는 `docs/monitoring`에 있다.

## 6. 백업과 부하 시험

- 백업과 복원: [backup.md](../backup.md)
- 부하 시험: `scripts/LoadTest.java`, 결과는 [load-test.md](../load-test.md)

## 7. API

| 메서드 | 경로 | 권한 |
| --- | --- | --- |
| GET | `/auth/options` | 누구나. 비밀번호 재설정을 쓸 수 있는지 |
| POST | `/auth/login` | 누구나. 2단계 인증을 켠 사용자에게는 `challenge`를 준다 |
| POST | `/auth/two-factor` | 누구나. `challenge`와 코드로 로그인을 마친다 |
| POST | `/auth/password-reset` | 누구나. 메일 요청 |
| POST | `/auth/password-reset/confirm` | 누구나. 링크의 토큰으로 변경 |
| GET | `/me/two-factor` | 로그인 |
| POST | `/me/two-factor` | 로그인. 비밀키 받기 |
| POST | `/me/two-factor/confirm` | 로그인. 켜기 |
| POST | `/me/two-factor/disable` | 로그인. 끄기 |
| DELETE | `/users/{id}/two-factor` | `security` 수정 |

## 8. 완료 조건

- 테스트가 H2, MariaDB, Oracle, PostgreSQL에서 모두 통과한다.
- 화면에서 2단계 인증 켜기, 로그인, 끄기와 비밀번호 재설정이 실제 서버와 동작한다.
- 백업한 DB를 새 DB에 복원해 로그인할 수 있다.
