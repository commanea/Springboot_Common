# giro-relay-agent

윈도우 앱에서 데이터와 파일을 받아 외부 시스템으로 보내는 에이전트입니다.
외부 시스템의 응답을 받은 뒤에 클라이언트에 결과를 돌려줍니다.

## 실행

이 폴더만 내려받아도 실행할 수 있습니다. JDK 17 이상을 설치하고 `JAVA_HOME`을 그 위치로 지정한 뒤, 이 폴더에서 실행합니다.

```bash
./mvnw spring-boot:run
```

Windows 명령 프롬프트에서는 `./`를 뺍니다. Claude Code도 이 폴더에서 열면 됩니다.

처음에는 외부로 보내지 않는 모의 송신으로 동작합니다. 실제로 보내려면 환경 변수를 줍니다.

| 환경 변수 | 뜻 | 기본값 |
| --- | --- | --- |
| `RELAY_SENDER` | `stub`은 모의 송신, `http`는 실제 전송 | `stub` |
| `RELAY_HTTP_URL` | 외부 시스템의 주소. `http`일 때 필수 | 없음 |
| `RELAY_HTTP_RESPONSECHARSET` | 외부 시스템이 응답의 문자 집합을 알려 주지 않을 때 쓸 값 | `UTF-8` |
| `SERVER_ADDRESS` | 요청을 받을 주소 | `127.0.0.1` (같은 PC만) |
| `RELAY_ALLOWEDHOSTS` | 클라이언트가 접속할 때 쓰는 호스트 이름. 쉼표로 구분 | `127.0.0.1, localhost` |

아직 클라이언트 인증이 없습니다. 인증을 붙이기 전에는 `SERVER_ADDRESS`를 바꿔 다른 PC에 열지 마세요.

## 로그

화면과 `logs/giro-relay-agent.log`에 함께 남습니다. 날짜가 바뀌거나 10MB를 넘으면 나누고, 30일(전체 1GB)까지 보관합니다.
위치를 바꾸려면 환경 변수 `LOGGING_FILE_NAME`에 파일 경로를 줍니다.

| 로그 | 뜻 |
| --- | --- |
| `중계 시작`, `중계 완료`, `중계 실패` | `requestId`별 처리 결과와 걸린 시간 |
| `외부 시스템 응답` | 외부 시스템이 정상으로 응답한 HTTP 상태 |
| `요청 거부` | 잘못된 요청을 거부한 이유 |
| `요청 처리` | 모든 요청의 HTTP 상태, 크기, 걸린 시간 |

한 요청의 로그에는 대괄호 안에 같은 추적 번호가 붙습니다.
받은 데이터의 값, 파일 이름, 외부 시스템의 응답 본문은 로그에 남기지 않습니다. 로그를 추가할 때도 지켜 주세요.

## API

`POST /api/v1/relays` (`multipart/form-data`)

| 파트 | 형식 | 내용 |
| --- | --- | --- |
| `data` | `application/json` | `requestId`(영문, 숫자, `-`, `_`로 64자까지)와 `payload`(자유 형식의 JSON 객체) |
| `files` | 파일 | 없어도 되고, 같은 이름으로 여러 개를 보내도 됩니다. 한 개에 20MB, 요청 전체로 50MB까지 |

다른 이름의 파트나 이름 없는 파일이 있으면 파일이 빠진 채로 전송되지 않도록 400으로 거부합니다.

```bash
curl http://127.0.0.1:8080/api/v1/relays \
  -F 'data={"requestId":"R-1","payload":{"amount":1000}};type=application/json' \
  -F 'files=@sample.pdf;type=application/pdf'
```

C#에서는 `data` 파트의 형식을 꼭 `application/json`으로 지정하고, 파일에는 이름을 넣습니다.
외부 시스템의 응답을 최대 3분 기다리므로 `HttpClient.Timeout`(기본 100초)은 3분보다 길게 잡습니다.

```csharp
using var form = new MultipartFormDataContent();
form.Add(new StringContent(json, Encoding.UTF8, "application/json"), "data");
form.Add(new StreamContent(File.OpenRead(path)), "files", Path.GetFileName(path));
var response = await httpClient.PostAsync("http://127.0.0.1:8080/api/v1/relays", form);
```

성공하면 `status`가 `DELIVERED`(전송 완료) 또는 `SIMULATED`(모의 송신)입니다.

```json
{"requestId":"R-1","status":"DELIVERED","externalResponse":"외부 시스템의 응답 본문"}
```

전송에 실패하면 `reason`으로 다시 보내도 되는지 판단합니다. 에이전트가 자동으로 다시 보내지는 않습니다.

| HTTP | `reason` | 뜻 |
| --- | --- | --- |
| 502 | `NOT_CONNECTED` | 연결하지 못함. 다시 보내도 됩니다 |
| 502 | `REJECTED` | 외부 시스템이 요청을 거절함(3xx, 4xx). 내용을 고쳐서 보냅니다 |
| 504 | `RESULT_UNKNOWN` | 응답이 없거나 5xx, 408로 응답함. 이미 처리되었을 수 있으니 확인한 뒤에 다시 보냅니다 |

## 송신 방식 바꾸기

HTTP가 아닌 방식(TCP 전문, SFTP 등)이 필요하면 `RelaySender`를 구현하고,
`sender` 패키지의 다른 구현처럼 `relay.sender` 값을 정합니다. 수신 API는 바꾸지 않아도 됩니다.
