# CMDB 체험

PC에 아무것도 설치하지 않고 브라우저에서 CMDB 솔루션을 써 봅니다. GitHub Codespaces가 서버와 화면을 본인 계정에서 실행합니다.

1. [Codespace 만들기](https://codespaces.new/commanea/Springboot_Common?quickstart=1)를 열고 초록색 버튼을 누릅니다.
2. 처음에는 빌드 때문에 몇 분 걸립니다. 준비가 끝나면 터미널에 주소와 비밀번호가 나옵니다.
3. 주소를 엽니다. Codespace를 만든 본인만 열 수 있습니다.

- 자산관리와 아이템관리가 예시 데이터와 함께 설치되어 있습니다.
- 비밀번호는 Codespace마다 새로 만듭니다. `bash .devcontainer/cmdb-demo/info.sh`로 다시 볼 수 있습니다.
- "서버에 연결하지 못했습니다"가 나오면 `git pull && bash .devcontainer/cmdb-demo/restart.sh`를 실행합니다.
- 처음부터 다시 하려면 서버와 화면을 끄고 `.devcontainer/cmdb-demo/data` 폴더를 지운 뒤 `start.sh`를 실행합니다.
- 다 쓰면 [Codespaces 목록](https://github.com/codespaces)에서 멈추거나 지웁니다. 켜 둔 시간만큼 무료 사용량이 줄어듭니다.

체험용입니다. 실제 업무에는 각 프로젝트의 `README.md`에 있는 배포 방법을 씁니다.
