// Đối chiếu luật đơn của trang quản trị web với kết quả do app (Kotlin) xuất ra. Cách tạo dữ liệu: xem WebParityExport.kt
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import test from 'node:test'
import * as F from '../../web-shared/flow.ts'
import * as Shop from '../../web-shared/shop.ts'
import * as P from '../../web-shared/products.ts'
import { draftOf, MADE_HERE } from '../src/lib/shop-photos.ts'

const g: any = JSON.parse(readFileSync(new URL('../../app/build/web-parity.json', import.meta.url), 'utf8'))
const orders = g.orders.map((o: any) => F.toOrder(o.id, o.data)), contacts = g.contacts.map((c: any) => F.toContact(c.id, c.data))
const pick = (o: any, keys: string[]) => Object.fromEntries(keys.map(k => [k, o[k]]))

test(`thao tác của tiệm: ${g.cases.length} tình huống`, () => {
  let done = 0
  for (const [i, c] of g.cases.entries()) {
    const at = `tình huống ${i}, ${c.action.do}, đơn ${c.id} ${c.before.status}`, before = F.toOrder(c.id, c.before)
    let error = null, changed = null
    try { changed = F.changedFields(before, F.apply(before, c.action, c.by, c.now)); done++ } catch (e) { if (!(e instanceof F.Refuse)) throw e; error = e.message }
    assert.equal(error, c.error, at)
    assert.deepEqual(changed, c.changed ?? null, at)
  }
  assert.ok(done > 1000, `chỉ có ${done} thao tác thành công, chưa đủ để tin`)
  const seen = new Set(g.cases.filter((c: any) => !c.error).map((c: any) => c.action.do))
  for (const k of ['Confirm', 'SendQuote', 'WithdrawChange', 'RecordMoney', 'TransferNotFound', 'FixMoney', 'Refund', 'Advance', 'DeliveryFailed', 'ShopCancel', 'ResolveIssue', 'Message', 'NoteTalk'])
    assert.ok(seen.has(k), 'chưa có tình huống thành công nào cho ' + k)
})
test('đang chờ ai, nhóm việc, nút bấm, câu soạn sẵn', () => {
  for (const [i, c] of g.cases.entries()) {
    const o = F.toOrder(c.id, c.before), t = F.turn(o, c.now)
    const mine = { side: t.side, text: t.text, filters: (Object.keys(F.FILTER) as (keyof typeof F.FILTER)[]).filter(f => F.match(f, o, c.now)), main: F.mainStep(o, true), mainStaff: F.mainStep(o, false), others: F.otherSteps(o), summary: F.summary(o), draft: F.draftQuestion(o) }
    assert.deepEqual(mine, pick(c.view, Object.keys(mine)), `tình huống ${i}, đơn ${c.id} ${c.before.status}`)
  }
})
test('hộp chờ, sổ thu chi và báo cáo', () => {
  assert.deepEqual(F.inbox(contacts, orders).map(w => [w.key, w.name, w.text, w.since]), g.inbox)
  const rows = F.ledger(orders)
  assert.deepEqual(rows.map(r => [r.at, r.order.id, r.type, r.amount, r.method, r.ref, r.by, r.note]), g.ledger)
  assert.deepEqual([0, 1, 2, 3].map(i => F.report(rows, F.period(i, g.now))).map(r => [r.rows.length, r.net, r.cash, r.transfer, r.other, r.moneyIn, r.refunds]), g.reports)
})
test(`sửa món: ${g.products.length} tình huống`, () => {
  for (const [i, c] of g.products.entries()) {
    const after = P.toProduct(c.id, c.after), e = { ...c, before: c.before && P.toProduct(c.id, c.before), after }
    assert.deepEqual(P.productDoc(after), c.after, `món ${i}`)
    assert.deepEqual({ b: P.blockers(after), m: P.margin(after.price, c.costAfter), p: P.percent(after.price, c.pct), h: P.changes(e, 'Chủ tiệm', 1, 'vì sao') }, { b: c.blockers, m: c.margin, p: c.percent, h: c.changes }, `món ${i}`)
  }
  assert.deepEqual(P.sold(orders, 30, g.now), g.sold)
})
test('bánh tiệm đã làm: web và app cùng tên, mô tả, ảnh; bày được ngay với giá liên hệ', () => {
  const demo = JSON.parse(readFileSync(new URL('../src/assets/demo.json', import.meta.url), 'utf8')), app = demo.products.filter((p: any) => p.id.startsWith('tiem-'))
  const drafts = MADE_HERE.map(c => draftOf(c, 'kem', 1)), key = (p: any) => [p.id, p.name, p.description, p.imageKey]
  assert.deepEqual(drafts.map(key), app.map((p: any) => key({ id: p.id, ...p.data })))
  for (const d of drafts) { assert.deepEqual(P.blockers(d), [], d.name); assert.ok(d.name.length <= 40 && d.description.length <= 300, d.name) }
})
test('đơn lập từ cuộc nhắn giống app', () => {
  const c = g.fromContact
  assert.deepEqual(F.orderFromContact('DHx', F.toContact(c.contact.id, c.contact.data), P.toProduct(c.cake.id, c.cake.data), 'SHIP', c.by, c.now), F.toOrder('DHx', c.order))
  assert.throws(() => F.orderFromContact('DHx', contacts[0], undefined, 'PICKUP', c.by, c.now), F.Refuse)
})
test('cài đặt mặc định và báo cáo giống app', () => {
  assert.deepEqual(Shop.DEFAULTS, g.defaults)
  assert.deepEqual([0, 1, 2, 3].map(i => Shop.sales(orders, F.period(i, g.now))).map(r => [r.done.length, r.doneValue, r.placed.length, r.cancelled.length, r.top.map(t => [t.name, t.quantity, t.value]), r.byDay.map(d => d.net)]), g.sales)
  const menu = g.insight.products.map((p: any) => P.toProduct(p.id, p.data)), costs = Object.fromEntries(g.insight.products.map((p: any) => [p.id, P.toPrivate({ cost: p.cost })])), s = Shop.insight(orders, menu, costs, g.now)
  assert.deepEqual([s.quotesSent, s.quotesWon, s.replyTime, s.lost.map(l => [l.by, l.reason, l.count, l.value]), s.thin.map(t => [t.p.id, t.margin]), s.noCost, s.vouchers.map(v => [v.title, v.orders, v.value]), s.profit.map(p => [p.p.id, p.quantity, p.sales, p.profit]), s.unsold.map(p => p.id)], g.insight.out)
})
test('voucher, danh mục, cài đặt: chặn đúng chỗ sai', () => {
  const c = { code: 'tet2027', title: ' Tết ', kind: 'PERCENT' as const, value: 10, maxOff: 30000, minOrder: 200000, days: 7 }
  assert.equal(Shop.campaignProblem(c, []), ''); assert.ok(Shop.campaignProblem(c, ['TET2027'])); assert.ok(Shop.campaignProblem({ ...c, value: 51 }, [])); assert.ok(Shop.campaignProblem({ ...c, kind: 'AMOUNT', value: 200000 }, [])); assert.ok(Shop.campaignProblem({ ...c, code: 'TẾT' }, []))
  assert.deepEqual(Shop.makeCampaign(c, 0), { code: 'TET2027', title: 'Tết', kind: 'PERCENT', value: 10, maxOff: 30000, minOrder: 200000, active: true, expiresAt: 7 * 86_400_000, detail: 'Giảm 10%, tối đa 30.000đ · đơn từ 200.000đ' })
  const all = ['a', 'b', 'c'].map((id, i) => P.toCategory(id, { label: 'Bánh ' + id, order: i }))
  assert.deepEqual(Shop.moveCategory(all, 2, 0).map(x => [x.id, x.order]), [['c', 1], ['a', 2], ['b', 3]]); assert.equal(Shop.moveCategory(all, 0, -1), all)
  assert.ok(Shop.categoryProblem('BÁNH A', '', all)); assert.equal(Shop.categoryProblem('Bánh A', 'a', all), '')
  assert.ok(Shop.settingsProblem({ ...Shop.DEFAULTS, phone: '12' })); assert.equal(Shop.settingsProblem(Shop.DEFAULTS), '')
})
