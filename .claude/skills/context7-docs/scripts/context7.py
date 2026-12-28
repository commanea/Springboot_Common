#!/usr/bin/env python3
"""Context7 MCP 서버를 명령줄에서 호출한다.

MCP 도구를 쓸 수 없는 세션에서 라이브러리 문서를 조회할 때 사용한다.
표준 라이브러리만 사용하며, 서버가 상태를 저장하지 않으므로 도구를 바로 호출한다.
"""

import argparse
import json
import os
import sys
import urllib.error
import urllib.request

DEFAULT_URL = "https://mcp.context7.com/mcp"
TIMEOUT_SECONDS = 60


class Context7Error(Exception):
    """Context7 호출이 실패했을 때 발생한다."""


def parse_response(body, content_type):
    """JSON 또는 SSE 응답 본문에서 JSON-RPC 응답을 꺼낸다."""
    if "text/event-stream" not in content_type:
        return json.loads(body)
    for event in body.replace("\r\n", "\n").split("\n\n"):
        data = "\n".join(
            line[5:].lstrip() for line in event.split("\n") if line.startswith("data:")
        )
        if data:
            message = json.loads(data)
            if "result" in message or "error" in message:
                return message
    raise Context7Error("응답에서 결과를 찾지 못했습니다.")


def call_tool(name, arguments, url=DEFAULT_URL, api_key=None):
    """MCP 도구를 호출하고 텍스트 결과를 돌려준다."""
    headers = {
        "Content-Type": "application/json",
        "Accept": "application/json, text/event-stream",
        "User-Agent": "context7-docs-skill",
    }
    if api_key:
        headers["Authorization"] = f"Bearer {api_key}"
    payload = {
        "jsonrpc": "2.0",
        "id": 1,
        "method": "tools/call",
        "params": {"name": name, "arguments": arguments},
    }
    request = urllib.request.Request(
        url, data=json.dumps(payload).encode("utf-8"), headers=headers, method="POST"
    )
    try:
        with urllib.request.urlopen(request, timeout=TIMEOUT_SECONDS) as response:
            body = response.read().decode("utf-8")
            message = parse_response(body, response.headers.get("Content-Type", ""))
    except urllib.error.HTTPError as error:
        detail = error.read().decode("utf-8", "replace")[:500]
        raise Context7Error(f"HTTP {error.code}: {detail}") from error
    except (OSError, ValueError) as error:
        raise Context7Error(f"{url} 호출에 실패했습니다: {error}") from error

    if "error" in message:
        raise Context7Error(message["error"].get("message", "알 수 없는 오류"))
    result = message["result"]
    text = "\n".join(
        item["text"] for item in result.get("content", []) if item.get("type") == "text"
    )
    if result.get("isError"):
        raise Context7Error(text)
    return text


def build_parser():
    """명령줄 인자 정의를 만든다."""
    parser = argparse.ArgumentParser(description="Context7 라이브러리 문서 조회")
    commands = parser.add_subparsers(dest="command", required=True)

    resolve = commands.add_parser("resolve", help="라이브러리 ID 찾기")
    resolve.add_argument("library", help="라이브러리 이름. 예: Spring Boot")
    resolve.add_argument("query", help="찾으려는 내용")

    docs = commands.add_parser("docs", help="문서 조회")
    docs.add_argument("library_id", help="라이브러리 ID. 예: /org/project")
    docs.add_argument("query", help="찾으려는 내용")
    docs.add_argument("--version", help="프로젝트가 쓰는 버전")
    docs.add_argument("--language", help="예제 코드의 언어")
    return parser


def main():
    """명령을 실행하고 종료 코드를 돌려준다."""
    args = build_parser().parse_args()
    if args.command == "resolve":
        name = "resolve-library-id"
        arguments = {"libraryName": args.library, "query": args.query}
    else:
        name = "query-docs"
        arguments = {"libraryId": args.library_id, "query": args.query}
        for key in ("version", "language"):
            if getattr(args, key):
                arguments[key] = getattr(args, key)
    try:
        print(call_tool(name, arguments, api_key=os.environ.get("CONTEXT7_API_KEY")))
    except Context7Error as error:
        print(f"오류: {error}", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
