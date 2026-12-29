# 가져온 플러그인

이 저장소에서만 쓰도록 플러그인 파일을 저장소에 직접 넣었습니다. 원본 파일은 수정하지 않았습니다.

| 플러그인 | 원본 | 기준 커밋 | 라이선스 | 위치 |
| --- | --- | --- | --- | --- |
| Superpowers 7.0.2 | [obra/superpowers](https://github.com/obra/superpowers) `skills/` | `22f0b463e7a5e579904dd6211a520321035526f7` | MIT | `.claude/skills/` (아래 두 개를 뺀 나머지) |
| Code Simplifier 1.0.0 | [claude-plugins-official](https://github.com/anthropics/claude-plugins-official) `plugins/code-simplifier` | `c9308d8f85c0dd11919e9c9620743e5246980241` | Apache-2.0 | `.claude/agents/code-simplifier.md` |
| CLAUDE.md Management 1.0.0 | 위와 같음, `plugins/claude-md-management` | 위와 같음 | Apache-2.0 | `.claude/skills/claude-md-improver`, `.claude/commands/revise-claude-md.md` |
| Context7 | 위와 같음, `external_plugins/context7` | 위와 같음 | 접속 주소만 사용 | `.mcp.json` |

`.claude/skills/context7-docs`와 `.claude/rules/plugins.md`는 이 저장소에서 직접 작성했습니다.

- Superpowers의 세션 시작 훅은 가져오지 않았습니다. 같은 역할을 `.claude/rules/plugins.md`가 합니다.
- 자동으로 업데이트되지 않습니다. 업데이트하려면 원본의 새 파일로 바꾸고 이 표의 커밋을 고칩니다.
