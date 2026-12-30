/** 주소의 날짜를 이 브라우저 시간대의 시각으로 바꿔 서버의 조건을 만든다. 종료일은 그날을 포함한다. */
export function toAuditQuery(params: URLSearchParams) {
  const query = new URLSearchParams(params)
  const convert = (name: string, days: number) => {
    const date = new Date(`${params.get(name)}T00:00`)
    if (Number.isNaN(date.getTime())) {
      query.delete(name)
      return
    }
    date.setDate(date.getDate() + days)
    query.set(name, date.toISOString())
  }
  convert('from', 0)
  convert('to', 1)
  return query.toString()
}
