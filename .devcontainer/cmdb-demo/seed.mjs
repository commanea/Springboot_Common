/**
 * 빈 서버에 자산관리와 아이템관리를 설치하고 예시 데이터를 넣는다.
 *
 * 환경 변수: CMDB_ADMIN_PASSWORD(첫 비밀번호), DEMO_PASSWORD(바꿀 비밀번호)
 */
const API = 'http://localhost:8090/api/v1'
const { CMDB_ADMIN_PASSWORD, DEMO_PASSWORD } = process.env

let token

/** API를 호출하고 응답 본문을 돌려준다. 실패하면 멈춘다. */
async function call(method, path, body) {
  const response = await fetch(API + path, {
    method,
    headers: {
      'Content-Type': 'application/json',
      'X-Requested-With': 'cmdb-demo',
      ...(token && { Authorization: `Bearer ${token}` }),
    },
    body: body && JSON.stringify(body),
  })
  const text = await response.text()
  if (!response.ok) throw new Error(`${method} ${path} ${response.status} ${text}`)
  return text ? JSON.parse(text) : undefined
}

/** 로그인하고 토큰을 기억한다. */
async function login(password) {
  token = undefined
  token = (await call('POST', '/auth/login', { loginId: 'admin', password })).accessToken
}

/** 객체를 만들고 ID를 돌려준다. */
async function create(classCode, values) {
  return (await call('POST', `/classes/${classCode}/objects`, { values, version: 0 })).id
}

/** 오늘부터 며칠 뒤의 날짜. 지난 날은 음수로 적는다. */
function day(offset) {
  return new Date(Date.now() + offset * 86_400_000).toLocaleDateString('sv-SE', { timeZone: 'Asia/Seoul' })
}

await login(CMDB_ADMIN_PASSWORD)
await call('POST', '/me/password', { currentPassword: CMDB_ADMIN_PASSWORD, newPassword: DEMO_PASSWORD })
await login(DEMO_PASSWORD)
await call('POST', '/packs/asset/install')
await call('POST', '/packs/item/install')

const codes = await call('GET', '/classes/Code/objects/all')

/** 코드 그룹과 코드의 이름으로 코드의 ID를 찾는다. */
function code(group, name) {
  return codes.find(({ values }) => values.codeGroup.name === group && values.name === name).id
}

const development = await create('Department', { name: '개발팀', departmentCode: 'DEV' })
const support = await create('Department', { name: '경영지원팀', departmentCode: 'SUP' })
const office = await create('Location', { name: '본사 3층' })
const serverRoom = await create('Location', { name: '전산실' })
const vendor = await create('Vendor', { name: '한빛전산', manager: '담당자' })

const laptop = await create('Computer', {
  name: '개발용 노트북 1', assetNo: 'NB-001', status: code('자산 상태', '사용 중'), department: development, location: office,
  vendor, purchaseDate: day(-1080), price: 2350000, warrantyUntil: day(12), model: '16인치', memoryGb: 32,
})
await create('Computer', {
  name: '개발용 노트북 2', assetNo: 'NB-002', status: code('자산 상태', '수리 중'), department: development, location: office,
  vendor, purchaseDate: day(-400), price: 1890000, warrantyUntil: day(330), model: '14인치', memoryGb: 16,
})
await create('Computer', {
  name: '회계용 데스크톱', assetNo: 'PC-001', status: code('자산 상태', '사용 중'), department: support, location: office,
  vendor, purchaseDate: day(-700), price: 1200000, warrantyUntil: day(27), memoryGb: 16,
})
const server = await create('ServerMachine', {
  name: '업무 서버', assetNo: 'SV-001', status: code('자산 상태', '사용 중'), department: development, location: serverRoom,
  vendor, purchaseDate: day(-500), price: 8400000, warrantyUntil: day(595), hostName: 'app-01',
  ipAddress: '192.0.2.10', cpuCores: 16, memoryGb: 128,
})
await create('NetworkDevice', {
  name: '3층 스위치', assetNo: 'NW-001', status: code('자산 상태', '보관 중'), department: development, location: serverRoom,
  price: 650000, ipAddress: '192.0.2.2', portCount: 24,
})
await create('Software', {
  name: '문서 편집기', assetNo: 'SW-001', status: code('자산 상태', '사용 중'), department: support, price: 990000,
  softwareVersion: '2026', licenseCount: 30, expiresOn: day(45), installedOn: [laptop],
})
await create('Maintenance', { name: '정기 점검', asset: server, kind: code('유지보수 종류', '점검'), workedOn: day(-20), vendor, cost: 150000 })

const category = await create('ItemCategory', { name: '사무용품' })
const warehouse = await create('Warehouse', { name: '본사 창고' })
const paper = await create('Item', {
  name: 'A4 용지', itemCode: 'IT-001', category, unit: code('단위', '상자'), stock: 12, safetyStock: 10, price: 24000, warehouse,
  enabled: true,
})
await create('Item', {
  name: '토너', itemCode: 'IT-002', category, unit: code('단위', '개'), stock: 2, safetyStock: 5, price: 89000, warehouse,
  enabled: true,
})
await create('Item', {
  name: '무선 마우스', itemCode: 'IT-003', category, unit: code('단위', '개'), stock: 25, safetyStock: 10, price: 18000, warehouse,
  enabled: true,
})
await create('StockMovement', { name: '영업팀 지급', item: paper, kind: code('입출고 종류', '출고'), quantity: 4, movedOn: day(0) })

console.log('예시 데이터를 넣었습니다.')
