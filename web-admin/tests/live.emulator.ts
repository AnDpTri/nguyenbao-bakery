// Chạy đúng lớp dữ liệu thật của trang web với Firestore và luật bảo vệ trên bộ giả lập:
//   npm run test:live   (cần Java 21 trở lên)
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { liveBackend } from '../src/lib/live.ts'
import * as F from '../../web-shared/flow.ts'
import * as P from '../../web-shared/products.ts'
import type { Me } from '../src/lib/store.tsx'

const PROJECT = 'demo-nguyenbao', FS = `http://127.0.0.1:8080/v1/projects/${PROJECT}/databases/(default)/documents`, AU = 'http://127.0.0.1:9099/identitytoolkit.googleapis.com/v1'
const enc = (v: any): any => v === null ? { nullValue: null } : Array.isArray(v) ? { arrayValue: { values: v.map(enc) } } : typeof v === 'object' ? { mapValue: { fields: fields(v) } }
  : typeof v === 'string' ? { stringValue: v } : typeof v === 'boolean' ? { booleanValue: v } : { integerValue: String(v) }
const fields = (o: any) => Object.fromEntries(Object.entries(o).map(([k, v]) => [k, enc(v)]))
const put = async (path: string, d: any) => { const r = await fetch(`${FS}/${path}`, { method: 'PATCH', headers: { Authorization: 'Bearer owner', 'Content-Type': 'application/json' }, body: JSON.stringify({ fields: fields(d) }) }); assert.ok(r.ok, await r.text()) }

// Tài khoản thử chỉ tồn tại trong bộ giả lập
for (const [who, role, name] of [['quantri', 'ADMIN', 'Chủ tiệm'], ['nhanvien', 'STAFF', 'Nhân viên'], ['khach', 'CUSTOMER', 'Khách']]) {
  const r = await (await fetch(`${AU}/accounts:signUp?key=demo`, { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ email: `${who}@thu.test`, password: 'thu-nghiem', returnSecureToken: true }) })).json()
  await put('users/' + r.localId, { name, role, email: `${who}@thu.test` })
}
const web = liveBackend({ projectId: PROJECT, apiKey: 'demo' }, true)
let seen: Me | null | string | undefined, wake = () => {}
// Lần báo đầu tiên là "chưa đăng nhập", bỏ qua
web.onMe(m => { seen = m; if (m) wake() })
const login = async (who: string) => { const p = new Promise<void>(r => { wake = r }); await web.signIn(who + '@thu.test', 'thu-nghiem'); await p; return seen as Me }

const g = JSON.parse(readFileSync(new URL('../../app/build/web-parity.json', import.meta.url), 'utf8')), bad: string[] = [], n: Record<string, number> = {}
const boss = await login('quantri')
await put('contacts/c-yen', g.contacts[0].data); await put('settings/shop', { shippingFee: 25000 })
const orders: Record<string, ReturnType<typeof F.toOrder>> = {}
for (const c of g.cases) {
  // Chỉ lấy thao tác thành công của quản trị, mỗi loại tối đa 12 lần, bỏ đơn có mốc giờ ở tương lai do bộ sinh tạo ra
  const k = c.action.do + (F.isAgreed(F.toOrder(c.id, c.before)) ? '*' : '')
  if (c.error || !c.by.isAdmin || (n[k] ?? 0) >= 12) continue
  n[k] = (n[k] ?? 0) + 1
  const id = 'T' + Object.keys(orders).length; await put('orders/' + id, c.before)
  const a = c.action.do === 'SendQuote' ? { ...c.action, validUntil: Date.now() + 86_400_000, receiveAt: c.action.receiveAt && Date.now() + 2 * 86_400_000 } : c.action
  try { await web.act(id, a, boss); orders[id] = F.apply(F.toOrder(id, c.before), a, boss, Date.now()) } catch (e) { bad.push(`${k} ${c.id} ${c.before.status}: ${(e as Error).message.slice(0, 140)}`) }
}
const now: any = await new Promise(r => { const got: any = {}; const stop = web.watch(boss, p => { Object.assign(got, p); if (got.orders && got.contacts && got.shop) { r(got); setTimeout(() => stop()) } }) })
assert.equal(now.shop.shippingFee, 25000)
for (const o of now.orders) { const w = orders[o.id]; if (w) assert.deepEqual({ ...o, log: o.log.length, total: o.total }, { ...w, log: w.log.length, quoteUntil: o.quoteUntil, receiveAt: o.receiveAt, completedAt: o.completedAt }, o.id) }
await web.say('c-yen', 'Tiệm làm được bánh không trứng ạ', boss); // Lập đơn từ cuộc nhắn: máy chủ nhận cả bước tạo đơn lẫn phiếu chốt
await put('counters/orders', { nextOrder: 2000 })
const talk = { ...F.toContact('c-yen', g.contacts[0].data), messages: [...F.toContact('c-yen', g.contacts[0].data).messages, { at: 1, side: 'shop' as const, uid: boss.uid, name: 'Tiệm', text: 'dạ', invite: false, product: '', order: '' }] }
assert.equal(await web.openFromContact(talk, undefined, 'PICKUP', { do: 'SendQuote', items: [{ label: 'Bánh 18cm', amount: 420000 }], shippingFee: 0, note: '', validUntil: Date.now() + 86_400_000, deal: { cake: 'Bánh kem 18cm vani', cakeText: '', avoid: '' }, receiveAt: Date.now() + 2 * 86_400_000, address: '' }, boss), 'DH2000')
await web.closeContact('c-yen')

// Món bánh: thêm nháp, mở bán, sửa giá lần hai (lịch sử chỉ thêm), xoá nháp; món đang bán thì máy chủ không cho xoá
const cake = (id: string, x: object) => P.toProduct(id, { name: 'Bánh thử', categoryId: 'kem', price: 200000, sized: true, description: 'Bánh thử dài hơn hai mươi ký tự', imageKey: 'bow', status: 'DRAFT', ...x })
const save = (before: any, after: any, cost: number, by = boss) => web.saveProducts([{ before, after, costBefore: 0, costAfter: cost, noteBefore: '', noteAfter: '' }], by, 'thử')
await save(null, cake('thu-1', {}), 90000); await save(cake('thu-1', {}), cake('thu-1', { status: 'SELLING' }), 90000); await save(cake('thu-1', { status: 'SELLING' }), cake('thu-1', { status: 'SELLING', price: 220000 }), 90000)
await save(null, cake('thu-2', {}), 0); await web.deleteDraft('thu-2')
await assert.rejects(web.deleteDraft('thu-1'), /permission|PERMISSION/i)
const menu: any = await new Promise(r => { const got: any = {}; const stop = web.watch(boss, p => { Object.assign(got, p); if (got.products && Object.keys(got.privates ?? {}).length) { r(got); setTimeout(() => stop()) } }) })
assert.deepEqual(menu.products.map((p: any) => [p.id, p.price, p.status]), [['thu-1', 220000, 'SELLING']]); assert.equal(menu.privates['thu-1'].cost, 90000); assert.equal(menu.privates['thu-1'].history.length, 5, 'thêm món, rồi trạng thái + giá vốn, rồi giá bán + giá vốn')

// Trang Cửa hàng và Khách hàng: quản trị làm được hết
const { DEFAULTS, makeCampaign } = await import('../../web-shared/shop.ts'), uid = seen as Me
await web.saveSettings({ ...DEFAULTS, phone: ' 0911222333 ', bankOwner: 'nguyen bao', shippingFee: 25000 })
await web.saveCategories([P.toCategory('kem', { label: 'Bánh kem', order: 2, imageKey: 'bow', description: 'mô tả' }), P.toCategory('trong', { label: 'Trống', order: 1 })])
await assert.rejects(web.deleteCategory('kem'), F.Refuse); await web.deleteCategory('trong')
await web.saveCampaign(makeCampaign({ code: 'thu2027', title: 'Thử', kind: 'AMOUNT', value: 20000, maxOff: 0, minOrder: 0, days: 0 }, Date.now())); await web.saveCampaign(makeCampaign({ code: 'XOADI', title: 'Xoá', kind: 'FREESHIP', value: 0, maxOff: 0, minOrder: 0, days: 1 }, Date.now())); await web.deleteCampaign('XOADI')
await put('reviews/DH1', { userId: 'x', name: 'Hà', stars: 2, comment: 'spam', productIds: ['kem'], createdAt: 1, hidden: false }); await web.hideReview('DH1', true)
await put('users/bom', { name: 'Bom', role: 'CUSTOMER' }); await web.setBlocked('bom', true); await web.setRole('bom', 'STAFF')
const set: any = await new Promise(r => { const got: any = {}; const stop = web.watch(uid, p => { Object.assign(got, p); if (got.shop?.phone === '0911222333' && got.users?.length > 3 && got.campaigns?.length && got.reviews?.length && got.categories?.length) { r(got); setTimeout(() => stop()) } }) })
assert.equal(set.shop.bankOwner, 'NGUYEN BAO'); assert.equal(set.shop.openHours, DEFAULTS.openHours); assert.deepEqual(set.categories, [P.toCategory('kem', { label: 'Bánh kem', order: 2, imageKey: 'bow', description: 'mô tả' })], 'lưu danh mục không làm mất ảnh và mô tả')
assert.deepEqual(set.campaigns.map((c: any) => [c.code, c.value, c.active]), [['THU2027', 20000, true]]); assert.equal(set.reviews[0].hidden, true)
assert.deepEqual(set.users.filter((u: any) => u.uid === 'bom').map((u: any) => [u.blocked, u.role]), [[true, 'STAFF']])

// Khách đăng ký bằng email có chữ hoa: Firebase đổi thành chữ thường, hồ sơ vẫn phải lập được như app đang làm
const reg = await (await fetch(`${AU}/accounts:signUp?key=demo`, { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ email: 'Khach.Moi@Thu.test', password: 'thu-nghiem', returnSecureToken: true }) })).json()
const profile = (email: string) => fetch(`${FS}/users/${reg.localId}`, { method: 'PATCH', headers: { Authorization: `Bearer ${reg.idToken}`, 'Content-Type': 'application/json' }, body: JSON.stringify({ fields: fields({ name: 'Mới', email, phone: '', address: '', role: 'CUSTOMER', createdAt: 1 }) }) })
assert.equal((await profile('nguoi.khac@thu.test')).status, 403); assert.equal((await profile('Khach.Moi@Thu.test')).status, 200)

// Nhân viên không được hoàn tiền, kể cả khi trang web bị sửa để tự nhận là quản trị
const staff = await login('nhanvien'), refund = g.cases.find((c: any) => !c.error && c.action.do === 'Refund')
assert.equal(staff.isAdmin, false); await put('orders/TX', refund.before)
await assert.rejects(web.act('TX', refund.action, staff), F.Refuse)
await assert.rejects(web.act('TX', refund.action, { ...staff, isAdmin: true }), /permission|PERMISSION/i)
await assert.rejects(save(cake('thu-1', {}), cake('thu-1', { price: 1000 }), 0, { ...staff, isAdmin: true }), /permission|PERMISSION/i)
for (const [what, job] of [['cài đặt', web.saveSettings(DEFAULTS)], ['danh mục', web.saveCategories([P.toCategory('x', { label: 'x' })])], ['voucher', web.deleteCampaign('THU2027')], ['đánh giá', web.hideReview('DH1', false)], ['chặn khách', web.setBlocked('bom', false)], ['tự lên quản trị', web.setRole(staff.uid, 'ADMIN')]] as const) await assert.rejects(job, /permission|PERMISSION/i, 'nhân viên không được sửa ' + what)
await login('khach'); assert.equal(typeof seen, 'string', 'tài khoản khách phải bị chặn ở cửa')

console.log('Luật máy chủ nhận:', JSON.stringify(n)); if (bad.length) console.log('BỊ TỪ CHỐI:\n' + bad.join('\n')); else console.log('Đạt cả')
process.exit(bad.length ? 1 : 0)
