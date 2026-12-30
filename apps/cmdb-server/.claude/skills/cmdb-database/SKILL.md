---
name: cmdb-database
description: Use when writing or changing SQL, MyBatis mapper XML, or Flyway migrations in cmdb-server - rules that keep one SQL working on MariaDB, Oracle, PostgreSQL and H2.
---

# 여러 DB에서 동작하는 SQL

SQL 하나로 H2, MariaDB, Oracle, PostgreSQL을 모두 지원한다. DB는 `spring.datasource.url`로 정해지고, 자료형의 차이는 `DatabaseType`에 모아 둔다. `databaseId`로 나누는 것은 다른 방법이 없을 때만 쓴다.

| 주제 | 규칙 |
| --- | --- |
| ID | `Ids.next()`로 만든다. 시퀀스와 자동 증가를 쓰지 않는다 |
| 참/거짓 | `CHAR(1)`의 `Y`, `N`. 열 이름은 `_yn`으로 끝내고 조회할 때 별칭을 준다 |
| 일시 | `${ts}`와 `Instant`. `UtcInstantTypeHandler`가 UTC로 저장한다. DB의 현재 시각 함수를 쓰지 않는다 |
| 문자 | `VARCHAR(1000)`까지. 더 길면 `${clob}`. CLOB은 비교, 정렬, 중복 제거에 쓰지 않는다 |
| 빈 문자열 | Oracle은 `''`를 `NULL`로 저장한다. 저장하기 전에 `null`로 바꾼다 |
| 페이지 | `OFFSET #{offset} ROWS FETCH NEXT #{size} ROWS ONLY` |
| 정렬 | `NULL`의 순서가 DB마다 다르다. `CASE WHEN 열 IS NULL THEN 1 ELSE 0 END`를 앞에 둔다. `NOT NULL` 열에는 쓰지 않는다. 색인을 쓰지 못해 느려진다 |
| 검색 | `LOWER(열) LIKE #{값} ESCAPE '!'`. `%`, `_`, `!`는 `LikePattern`으로 바꾼다 |
| 별칭 | 테이블 별칭에 `AS`를 쓰지 않는다. `resource`, `system`, `unique`처럼 예약어인 열 별칭은 큰따옴표로 감싼다 |
| 등록 | 여러 행을 한 문장으로 넣지 않는다 |
| IN | 값은 1000개까지 |
| 이름 | 30자까지. `size`, `level`, `comment`, `resource` 같은 예약어를 쓰지 않는다 |

- `${}`는 마이그레이션의 자료형에만 쓴다. 매퍼 XML에서는 `#{}`만 쓴다.
- 병합된 마이그레이션 파일은 고치지 않고 새 번호로 추가한다.
- 격리 수준은 모든 DB에서 READ COMMITTED이다. 없는 행을 습관처럼 지우고 등록하지 않는다.
- 다른 객체를 함께 고칠 때는 그 객체를 가리키는 행을 넣기 전에 먼저 고친다. 외래 키의 공유 잠금을 배타 잠금으로 올리다 교착이 생긴다.
- `WHERE`에 넣은 빈 문자열 비교는 Oracle에서 항상 거짓이다.

확인: `scripts/test-databases.sh` (Docker 필요)
