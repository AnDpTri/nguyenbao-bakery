/*
 * Cài đặt tiệm, voucher theo mã, danh mục, khách hàng và báo cáo cho trang quản trị web.
 * Chép đúng từ app: Shop.kt, AdminShop.kt, CategoriesScreen.kt, ShopReport.kt, SalesInsight.kt. Sửa bên app thì sửa ở đây, rồi chạy `npm test`.
 */
import * as F from './flow.ts'
import { margin, needsTalk, plain, THIN_MARGIN } from './products.ts'
import type { Campaign, Category, Customer, Doc, Order, Product, ProductPrivate, Review, ShopSettings, VoucherKind } from './types.ts'

const S = (v: unknown) => typeof v === 'string' ? v : ''
const N = (v: unknown, d = 0) => typeof v === 'number' ? Math.trunc(v) : d
/** Map.groupBy, viết tay để trình duyệt cũ vẫn chạy */
const groupBy = <T>(l: T[], key: (x: T) => string) => { const m = new Map<string, T[]>(); for (const x of l) { const k = key(x), g = m.get(k); if (g) g.push(x); else m.set(k, [x]) } return m }
const digits = (s: string) => s.replace(/\D/g, '')

// ---------------------------------------------------------------- Cài đặt tiệm
/** Khớp ShopConfig và ShopSettings trong app: tiệm chưa lưu cài đặt nào thì dùng các giá trị này */
export const DEFAULTS: ShopSettings = { phone: '0981273882', address: '136 đường Z115, phường Tân Thịnh, TP Thái Nguyên', shippingFee: 20_000, freeShipFrom: 500_000, openHours: '6:00 – 21:00', bankBin: '970436', bankName: 'Vietcombank',
  bankAccount: '', bankOwner: '', acceptingOrders: true, notice: '', legalName: '', ownerName: '', businessNo: '', foodCert: '', email: '' }
export const BANKS: [string, string][] = [['Vietcombank', '970436'], ['VietinBank', '970415'], ['BIDV', '970418'], ['Agribank', '970405'], ['Techcombank', '970407'], ['MB', '970422'], ['ACB', '970416'], ['VPBank', '970432'], ['TPBank', '970423']]
export const toSettings = (x: Doc | undefined): ShopSettings => Object.fromEntries(Object.entries(DEFAULTS).map(([k, d]) => [k, typeof x?.[k] === typeof d ? x![k] : d])) as ShopSettings
/** Vì sao chưa lưu được, rỗng là lưu được */
export function settingsProblem(s: ShopSettings) {
  if (digits(s.phone).length < 9) return 'Số điện thoại chưa đúng'
  if (!(s.shippingFee >= 0 && s.shippingFee <= 200_000) || s.freeShipFrom < 0) return 'Phí giao từ 0 đến 200.000đ'
  if (s.bankAccount.trim() && digits(s.bankBin).length !== 6) return 'Chọn ngân hàng của tài khoản nhận cọc'
  return ''
}
export const tidySettings = (s: Partial<ShopSettings>): Partial<ShopSettings> => Object.fromEntries(Object.entries(s).map(([k, v]) => [k, typeof v !== 'string' ? v : k === 'bankAccount' ? digits(v) : k === 'bankOwner' ? v.trim().toUpperCase() : v.trim()]))
export const missingLegal = (s: ShopSettings) => ([['Tên đăng ký kinh doanh', s.legalName], ['Người đại diện', s.ownerName], ['Mã số hộ kinh doanh / thuế', s.businessNo], ['Giấy an toàn thực phẩm', s.foodCert], ['Email', s.email]] as const).filter(x => !x[1].trim()).map(x => x[0])

// ---------------------------------------------------------------- Voucher theo mã
export const KIND: Record<VoucherKind, string> = { PERCENT: 'Giảm %', AMOUNT: 'Giảm tiền', FREESHIP: 'Miễn phí giao' }
export const toCampaign = (code: string, x: Doc): Campaign => ({ code, title: S(x.title), detail: S(x.detail), kind: Object.hasOwn(KIND, S(x.kind)) ? x.kind as VoucherKind : 'AMOUNT', value: N(x.value), maxOff: N(x.maxOff), minOrder: N(x.minOrder), expiresAt: N(x.expiresAt), active: x.active !== false })
export const campaignDoc = ({ code: _, ...c }: Campaign): Doc => c
export type NewCampaign = { code: string; title: string; kind: VoucherKind; value: number; maxOff: number; minOrder: number; days: number }
/** Giới hạn để tổng ưu đãi luôn nằm trong trần giảm giá của luật Firestore */
export function campaignProblem(c: NewCampaign, taken: string[]) {
  const code = c.code.trim().toUpperCase()
  if (!/^[A-Z0-9]{4,16}$/.test(code)) return 'Mã gồm 4–16 chữ cái hoặc số, không dấu'
  if (taken.includes(code)) return 'Mã này đã có'
  if (!c.title.trim()) return 'Nhập tên voucher'
  if (c.kind === 'PERCENT' && !(c.value >= 1 && c.value <= 50)) return 'Giảm theo phần trăm: 1–50%'
  if (c.kind === 'AMOUNT' && !(c.value >= 1000 && c.value <= 150_000)) return 'Giảm theo tiền: 1.000–150.000đ'
  return ''
}
export const makeCampaign = (c: NewCampaign, now: number): Campaign => ({ code: c.code.trim().toUpperCase(), title: c.title.trim(), kind: c.kind, value: c.kind === 'FREESHIP' ? 0 : c.value, maxOff: c.maxOff, minOrder: c.minOrder, active: true,
  expiresAt: c.days > 0 ? now + c.days * 86_400_000 : 0,
  detail: (c.kind === 'PERCENT' ? `Giảm ${c.value}%` + (c.maxOff > 0 ? `, tối đa ${F.vnd(c.maxOff)}` : '') : c.kind === 'AMOUNT' ? `Giảm ${F.vnd(c.value)}` : 'Miễn phí giao') + (c.minOrder > 0 ? ` · đơn từ ${F.vnd(c.minOrder)}` : '') })
export const expired = (c: Campaign, now: number) => c.expiresAt >= 1 && c.expiresAt < now

// ---------------------------------------------------------------- Danh mục
export function categoryProblem(label: string, id: string, all: Category[]) {
  if (label.trim().length < 2) return 'Nhập tên danh mục'
  return all.some(c => c.id !== id && plain(c.label.trim()) === plain(label.trim())) ? `Đã có danh mục “${label.trim()}”` : ''
}
/** Đổi chỗ rồi đánh lại số thứ tự để không trùng số */
export function moveCategory(all: Category[], from: number, to: number) {
  const l = [...all]; if (!l[from] || !l[to]) return all
  l.splice(to, 0, l.splice(from, 1)[0])
  return l.map((c, i) => ({ ...c, order: i + 1 }))
}

// ---------------------------------------------------------------- Khách và đánh giá
export const toCustomer = (uid: string, x: Doc): Customer => ({ uid, name: S(x.name), email: S(x.email), phone: S(x.phone), role: x.role === 'ADMIN' || x.role === 'STAFF' ? x.role : 'CUSTOMER', isGuest: x.isGuest === true, blocked: x.blocked === true, createdAt: N(x.createdAt), remindOk: x.remindOk === true })
export type CustomerRow = { u: Customer; orders: Order[]; spent: number; cancelled: number; last: number }
export function customerRows(users: Customer[], orders: Order[]): CustomerRow[] {
  const mine = groupBy(orders, o => o.userId)
  return users.map(u => { const l = mine.get(u.uid) ?? []; return { u, orders: l, spent: l.filter(o => o.status === 'DONE').reduce((s, o) => s + o.total, 0), cancelled: l.filter(o => o.status === 'CANCELLED').length, last: Math.max(0, ...l.map(o => o.createdAt)) } })
    .sort((a, b) => b.spent - a.spent || b.last - a.last)
}
export const toReview = (id: string, x: Doc): Review => ({ orderId: id, userId: S(x.userId), name: S(x.name), stars: Math.min(5, Math.max(1, N(x.stars))), comment: S(x.comment), productIds: Array.isArray(x.productIds) ? x.productIds.filter(p => typeof p === 'string') : [], createdAt: N(x.createdAt), hidden: x.hidden === true })

// ---------------------------------------------------------------- Báo cáo
const HOUR = 3_600_000
const inDays = (ms: number, [a, b]: [number, number]) => ms > 0 && F.dayOf(ms) >= a && F.dayOf(ms) <= b
const sum = <T>(l: T[], f: (x: T) => number) => l.reduce((s, x) => s + f(x), 0)
/** Doanh số của một dòng món theo giá thật đã chốt (Order.lineSales) */
export function lineSales(o: Order, l: Order['lines'][number]) {
  const listed = l.unitPrice * l.quantity
  if (!F.needsQuote(o) || o.subtotal === 0) return listed
  const open = sum(o.lines.filter(x => x.unitPrice === 0), x => x.quantity), total = F.linesTotal(o)
  return open === 0 ? Math.trunc(listed * o.subtotal / Math.max(1, total)) : l.unitPrice > 0 ? listed : Math.trunc(Math.max(0, o.subtotal - total) * l.quantity / open)
}
export function sales(orders: Order[], days: [number, number]) {
  const done = orders.filter(o => o.status === 'DONE' && inDays(o.completedAt, days)), placed = orders.filter(o => inDays(o.createdAt, days)), rows = F.ledger(orders).filter(r => inDays(r.at, days))
  const top = [...groupBy(done.flatMap(o => o.lines.map(l => ({ o, l }))), x => x.l.name)].map(([name, l]) => ({ name, quantity: sum(l, x => x.l.quantity), value: sum(l, x => lineSales(x.o, x.l)) })).sort((a, b) => b.quantity - a.quantity || b.value - a.value).slice(0, 5)
  const byDay = Array.from({ length: days[1] - days[0] + 1 }, (_, i) => ({ day: days[0] + i, net: sum(rows.filter(r => F.dayOf(r.at) === days[0] + i), r => r.amount) }))
  return { done, doneValue: sum(done, o => o.total), placed, cancelled: placed.filter(o => o.status === 'CANCELLED'), top, byDay }
}
/** Tính trên 30 ngày gần đây, không đủ dữ liệu thì để null chứ không đoán (SalesInsights.build) */
export function insight(orders: Order[], products: Product[], privates: Record<string, ProductPrivate>, now: number) {
  const today = F.dayOf(now), month: [number, number] = [today - 29, today], has = (o: Order, t: string) => o.log.some(e => e.type === t)
  const quoted = orders.filter(o => o.log.some(e => e.type === 'QUOTE_SENT' && inDays(e.at, month)))
  const replies = orders.filter(o => inDays(o.createdAt, month)).flatMap(o => { const e = o.log.find(e => e.by === 'shop'); return e ? [e.at - o.createdAt] : [] }).sort((a, b) => a - b)
  const lost = [...groupBy(orders.filter(o => o.status === 'CANCELLED' && inDays(o.log.findLast(e => e.type === 'CANCELLED' || e.type === 'QUOTE_DECLINED')?.at ?? o.createdAt, month)), o => (o.cancelledBy === 'shop' ? 'Tiệm' : 'Khách') + '\n' + (o.cancelReason.trim() || 'Không ghi lý do'))]
    .map(([k, l]) => ({ by: k.split('\n')[0], reason: k.split('\n').slice(1).join('\n'), count: l.length, value: sum(l, o => o.total > 0 ? o.total : F.linesTotal(o)) })).sort((a, b) => b.count - a.count || b.value - a.value)
  const selling = products.filter(p => p.status === 'SELLING'), cost = (p: Product) => privates[p.id]?.cost ?? 0
  const thin = selling.flatMap(p => { const m = margin(p.price, cost(p)); return m !== null && m < THIN_MARGIN ? [{ p, margin: m }] : [] }).sort((a, b) => a.margin - b.margin)
  const done = orders.filter(o => o.status === 'DONE' && inDays(o.completedAt, month)), lines = groupBy(done.flatMap(o => o.lines.map(l => ({ o, l }))), x => x.l.productId)
  const voucher = (o: Order) => { const i = o.note.lastIndexOf('Voucher: '); return i < 0 || !(o.discount > 0 || F.needsQuote(o)) ? '' : o.note.slice(i + 9).split(' · ')[0].trim() }
  const vouchers = [...groupBy(done.filter(voucher), voucher)].map(([title, l]) => ({ title, orders: l.length, value: sum(l, o => o.total) })).sort((a, b) => b.orders - a.orders)
  const profit = products.flatMap(p => { const ls = lines.get(p.id); if (cost(p) <= 0 || p.price <= 0 || !ls) return []; const s = sum(ls, x => lineSales(x.o, x.l)); return [{ p, quantity: sum(ls, x => x.l.quantity), sales: s, profit: s - Math.trunc(s * cost(p) / p.price) }] }).sort((a, b) => b.profit - a.profit)
  return { quotesSent: quoted.length, quotesWon: quoted.filter(o => has(o, 'QUOTE_ACCEPTED')).length, replyTime: replies.length < 5 ? null : replies[Math.floor(replies.length / 2)], lost, thin, noCost: selling.filter(p => !needsTalk(p) && cost(p) <= 0).length, vouchers, profit,
    unsold: selling.filter(p => !lines.has(p.id) && p.createdAt < now - 30 * 24 * HOUR) }
}
