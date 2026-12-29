/*
 * Luật đơn hàng cho bản web, dùng chung cho trang quản trị và web khách. Chép đúng từ app: domain/model/OrderFlow.kt, Models.kt, Contact.kt, ShopReport.kt, ProductAdmin.kt.
 * Sửa bên app thì sửa ở đây, rồi chạy `npm test` để đối chiếu với kết quả do Kotlin xuất ra.
 * Không đụng tới giao diện hay mạng. Đơn ở đây giữ đúng tên trường như trên Firestore.
 */

import type { Action, Actor, Ask, Contact, CustomerAction, Deal, Doc, Filter, Item, Line, LogType, Method,
  Order, Product, Row, Side, Status, Waiting } from './types.ts'

// ---------------------------------------------------------------- Nhãn
export const STATUS: Record<Status, string> = { WAITING: 'Chờ tiệm xác nhận', QUOTED: 'Chờ khách chốt', AWAITING_DEPOSIT: 'Chờ đặt cọc', CONFIRMED: 'Đã nhận đơn', IN_PROGRESS: 'Đang làm',
  READY: 'Đã làm xong', DELIVERING: 'Đang giao', DONE: 'Hoàn thành', CANCELLED: 'Đã hủy' }
export const LOG = { PLACED: 'Khách gửi đơn', SHOP_OPENED: 'Tiệm lập đơn từ cuộc nhắn tin', CONFIRMED: 'Tiệm nhận đơn', TALK_NOTE: 'Tiệm ghi lại cuộc trao đổi', TALK_OK: 'Khách xác nhận đúng nội dung trao đổi',
  QUOTE_SENT: 'Tiệm gửi phiếu chốt', QUOTE_ACCEPTED: 'Khách đồng ý phiếu chốt', QUOTE_CHANGE: 'Khách đề nghị sửa phiếu', QUOTE_DECLINED: 'Khách không chốt',
  CHANGE_SENT: 'Tiệm đề nghị đổi phiếu đã chốt', CHANGE_ACCEPTED: 'Khách đồng ý đổi phiếu', CHANGE_REJECTED: 'Khách giữ phiếu cũ', CHANGE_WITHDRAWN: 'Tiệm rút đề nghị đổi',
  TRANSFER_REPORTED: 'Khách báo đã chuyển khoản', TRANSFER_NOT_FOUND: 'Tiệm chưa thấy tiền về', MONEY_IN: 'Tiệm xác nhận đã nhận tiền', MONEY_FIX: 'Tiệm sửa khoản ghi nhầm',
  REFUND_OUT: 'Tiệm đã hoàn tiền', REFUND_SEEN: 'Khách xác nhận đã nhận tiền hoàn', STARTED: 'Tiệm bắt đầu làm bánh', READY: 'Bánh đã làm xong', DELIVERING: 'Bánh đang được giao',
  DELIVERY_FAILED: 'Giao chưa thành công', DONE: 'Đã bàn giao bánh', RECEIVED_OK: 'Khách xác nhận đã nhận bánh', CANCEL_REQUEST: 'Khách xin hủy đơn', CANCELLED: 'Đơn bị hủy',
  ISSUE: 'Khách báo bánh có vấn đề', ISSUE_RESOLVED: 'Tiệm trả lời khiếu nại', MESSAGE: 'Lời nhắn' }
export const METHOD: Record<string, string> = { TRANSFER: 'Chuyển khoản', CASH: 'Tiền mặt' }
export const DELIVERY = { SHIP: 'Giao tận nơi', PICKUP: 'Nhận tại tiệm' }
export const PAYMENT = { COD: 'Thanh toán khi nhận', DEPOSIT: 'Đặt cọc 30%' }
export const CONTACT = { APP: ['Nhắn trong app', 'nhắn trong đơn này'], CALL: ['Gọi điện', 'gọi điện cho khách'], ZALO: ['Zalo', 'nhắn Zalo cho khách'] }

const num = new Intl.NumberFormat('vi-VN')
export const vnd = (n: number) => num.format(n) + 'đ'

// ---------------------------------------------------------------- Giờ Việt Nam (UTC+7 quanh năm)
const DAY = 86_400_000, TZ = 7 * 3_600_000
const p2 = (n: number) => String(n).padStart(2, '0')
/** Số ngày tính từ 1970 theo giờ Việt Nam */
export const dayOf = (ms: number) => Math.floor((ms + TZ) / DAY)
export const dayStart = (d: number) => d * DAY - TZ
const parts = (ms: number) => { const t = new Date(ms + TZ); return { y: t.getUTCFullYear(), m: t.getUTCMonth() + 1, d: t.getUTCDate(), h: t.getUTCHours(), i: t.getUTCMinutes(), w: t.getUTCDay() } }
export const hm = (ms: number) => { const t = parts(ms); return p2(t.h) + ':' + p2(t.i) }
export const dm = (ms: number) => { const t = parts(ms); return p2(t.d) + '/' + p2(t.m) }
export const dmy = (ms: number) => dm(ms) + '/' + parts(ms).y
export const weekday = (ms: number) => ['Chủ Nhật', 'Thứ Hai', 'Thứ Ba', 'Thứ Tư', 'Thứ Năm', 'Thứ Sáu', 'Thứ Bảy'][parts(ms).w]
export const shortDay = (ms: number) => ['CN', 'T2', 'T3', 'T4', 'T5', 'T6', 'T7'][parts(ms).w]
export function dayLabel(ms: number, now = Date.now()) {
  const d = dayOf(ms), t = dayOf(now)
  if (d === t) return 'Hôm nay'
  if (d === t + 1) return 'Mai ' + dm(ms)
  return parts(ms).y !== parts(now).y && Math.abs(d - t) > 60 ? dmy(ms) : dm(ms)
}
export const when = (ms: number, now?: number) => dayLabel(ms, now) + ' · ' + hm(ms)
export const span = (ms: number) => { const m = Math.max(0, Math.floor(ms / 60_000)); return m < 60 ? `${m} phút` : m < 2880 ? `${Math.floor(m / 60)} giờ` : `${Math.floor(m / 1440)} ngày` }

// ---------------------------------------------------------------- Đọc đơn từ Firestore (FirestoreMapping.toOrder)
const S = (v: unknown) => typeof v === 'string' ? v : ''
const N = (v: unknown) => typeof v === 'number' ? Math.trunc(v) : 0
const L = (v: unknown): any[] => Array.isArray(v) ? v : []
const M = (v: unknown) => v && typeof v === 'object' && !Array.isArray(v) ? v as Doc : null
const oneOf = <K extends string>(v: unknown, set: Partial<Record<K, unknown>>, d: K): K => typeof v === 'string' && Object.hasOwn(set, v) ? v as K : d
export const depositOf = (total: number) => Math.round(total * 0.3 / 1000) * 1000
const toDeal = (m: Doc): Deal => ({ cake: S(m.cake), cakeText: S(m.cakeText), avoid: S(m.avoid) })
const toItems = (v: unknown): Item[] => L(v).filter(M).map(i => ({ label: S(i.label), amount: N(i.amount) }))

export function toOrder(id: string, x: Doc): Order {
  const p = M(x.proposal), b = M(x.brief), c = M(x.custom), total = N(x.total)
  return {
    id, userId: S(x.userId), customerName: S(x.customerName), customerPhone: S(x.customerPhone), imageKey: S(x.imageKey), isCustom: x.isCustom === true,
    lines: L(x.lines).filter(M).map(l => ({ productId: S(l.productId), name: S(l.name), option: S(l.option), quantity: N(l.quantity), unitPrice: N(l.unitPrice), cakeText: S(l.cakeText) })),
    custom: c && Object.fromEntries(['size', 'tiers', 'base', 'filling', 'color', 'cakeText', 'budget', 'referenceImageUrl', 'aiImageUrl'].map(k => [k, S(c[k])])) as Order['custom'],
    status: oneOf(x.status, STATUS, 'WAITING'), subtotal: N(x.subtotal), shippingFee: N(x.shippingFee), discount: N(x.discount), total,
    delivery: oneOf(x.delivery, DELIVERY, 'PICKUP'), address: S(x.address), payment: oneOf(x.payment, PAYMENT, 'COD'),
    receiveAt: N(x.receiveAt), createdAt: N(x.createdAt), completedAt: N(x.completedAt), note: S(x.note), quoteNote: S(x.quoteNote), quoteItems: toItems(x.quoteItems),
    brief: b && { occasion: S(b.occasion), people: S(b.people), allergy: S(b.allergy), contact: oneOf(b.contact, CONTACT, 'APP'), story: S(b.story) },
    deal: M(x.deal) && toDeal(x.deal as Doc), talk: N(x.talk),
    proposal: p && Object.keys(p).length ? { no: N(p.no), deal: toDeal(M(p.deal) ?? {}), receiveAt: N(p.receiveAt), address: S(p.address), items: toItems(p.items),
      subtotal: N(p.subtotal), shippingFee: N(p.shippingFee), total: N(p.total), note: S(p.note) } : null,
    quoteUntil: N(x.quoteUntil), quoteNo: N(x.quoteNo),
    // Đơn từ bản cũ chỉ đánh dấu đã cọc / đã thu đủ: đổi sang số tiền tương ứng
    received: typeof x.received === 'number' ? N(x.received) : x.paid === true ? total : x.depositPaid === true ? depositOf(total) : 0,
    refundDue: typeof x.refundDue === 'number' ? N(x.refundDue) : x.status === 'CANCELLED' && x.depositPaid === true ? depositOf(total) : 0,
    refunded: N(x.refunded), cancelReason: S(x.cancelReason), cancelledBy: S(x.cancelledBy),
    log: L(x.log).filter(e => M(e) && Object.hasOwn(LOG, e.type)).map(e => ({ at: N(e.at), type: e.type, by: e.by === 'shop' ? 'shop' : 'customer', uid: S(e.uid), name: S(e.name), text: S(e.text),
      amount: N(e.amount), method: oneOf<Method>(e.method, METHOD, ''), ref: S(e.ref) })),
  }
}
/** Phần ghi xuống Firestore: chỉ những trường đã đổi so với trước. Trường tính sẵn (paid, depositPaid) đi theo số tiền. */
export function changedFields(before: Order, after: Order) {
  const doc = (o: Order): Doc => ({ ...o, proposal: o.proposal ?? {}, depositPaid: o.received > 0, paid: paid(o) }), a = doc(before), b = doc(after), out: Doc = {}
  for (const k of Object.keys(b)) if (k !== 'id' && JSON.stringify(a[k]) !== JSON.stringify(b[k])) out[k] = b[k]
  return out
}

// ---------------------------------------------------------------- Suy ra từ đơn (Models.kt)
const AGREED = ['AWAITING_DEPOSIT', 'CONFIRMED', 'IN_PROGRESS', 'READY', 'DELIVERING']
export const isActive = (o: Order) => o.status !== 'DONE' && o.status !== 'CANCELLED'
export const isAgreed = (o: Order) => AGREED.includes(o.status)
export const needsQuote = (o: Order) => o.isCustom || !!o.brief
export const needsDeposit = (o: Order) => needsQuote(o) || o.payment === 'DEPOSIT'
export const deposit = (o: Order) => depositOf(o.total)
export const depositMissing = (o: Order) => needsDeposit(o) ? Math.max(0, deposit(o) - o.received) : 0
export const due = (o: Order) => o.status === 'CANCELLED' ? 0 : Math.max(0, o.total - o.received)
export const paid = (o: Order) => o.total > 0 && o.received >= o.total
export const refundLeft = (o: Order) => Math.max(0, o.refundDue - o.refunded)
export const linesTotal = (o: Order) => o.lines.reduce((s, l) => s + l.unitPrice * l.quantity, 0)
const pending = (o: Order, open: LogType, ...close: LogType[]) => { const e = o.log.findLast(e => e.type === open || close.includes(e.type)); return e?.type === open ? e : null }
export const openTalkNote = (o: Order) => pending(o, 'TALK_NOTE', 'TALK_OK', 'MESSAGE', 'QUOTE_SENT')
export const openTransfer = (o: Order) => pending(o, 'TRANSFER_REPORTED', 'MONEY_IN', 'TRANSFER_NOT_FOUND')
export const openIssue = (o: Order) => pending(o, 'ISSUE', 'ISSUE_RESOLVED')
export const openCancelRequest = (o: Order) => {
  const i = isActive(o) ? o.log.findLastIndex(e => e.type === 'CANCEL_REQUEST') : -1
  return i >= 0 && !o.log.slice(i + 1).some(e => e.by === 'shop' && e.type === 'MESSAGE') ? o.log[i] : null
}
const TALK = ['PLACED', 'MESSAGE', 'TALK_NOTE', 'TALK_OK', 'QUOTE_CHANGE']
const talkTurn = (o: Order) => o.log.findLast(e => TALK.includes(e.type))?.by === 'shop' ? 'customer' : 'shop'
export const shopTalks = (o: Order) => needsQuote(o) && o.status === 'WAITING' && talkTurn(o) === 'shop'
export const customerTalks = (o: Order) => needsQuote(o) && o.status === 'WAITING' && talkTurn(o) === 'customer'
export const canPropose = (o: Order) => needsQuote(o) && o.refunded === 0 && ['AWAITING_DEPOSIT', 'CONFIRMED', 'IN_PROGRESS', 'READY'].includes(o.status)
/** Tiệm đã hoàn thêm tiền mà khách chưa xác nhận */
export const refundUnseen = (o: Order) => o.refunded > 0 && !!pending(o, 'REFUND_OUT', 'REFUND_SEEN')
/** Khách tự hủy được, hoàn đủ tiền: khi tiệm chưa bắt đầu làm */
export const freeCancel = (o: Order) => ['WAITING', 'QUOTED', 'AWAITING_DEPOSIT', 'CONFIRMED'].includes(o.status)
export const canReportIssue = (o: Order, now: number) => o.status === 'DONE' && now - o.completedAt <= ISSUE_HOURS * 3_600_000
export const unanswered = (o: Order) => { const e = o.log.at(-1); return e?.type === 'MESSAGE' && e.by === 'customer' ? e : null }
export const statusLabel = (o: Order) => o.status !== 'WAITING' ? STATUS[o.status] : needsQuote(o) ? 'Đang trao đổi' : 'Chờ xác nhận'
export function summary(o: Order) {
  const one = (l: Line) => l.name + (l.option.split(' · ')[0].endsWith('cm') ? ' ' + l.option.split(' · ')[0] : '') + (l.quantity > 1 ? ` ×${l.quantity}` : '')
  const c = o.custom
  return c ? (o.lines[0] ? `Theo mẫu ${o.lines[0].name}: ` : '') + `Bánh ${c.tiers} ${c.size} · ${c.base} · ${c.color}` : o.lines.map(one).join(', ')
}
export function dealOf(o: Order): Deal {
  if (o.deal) return o.deal
  const c = o.custom
  const lines = o.lines.map(l => l.name + (c ? '' : ', ' + l.option.replaceAll(' · ', ', ')) + (l.quantity > 1 ? ` ×${l.quantity}` : '')).join('; ')
  return { cake: [lines.trim() ? lines : null, c ? `Bánh ${c.tiers} ${c.size}, cốt ${c.base}, nhân ${c.filling}, màu ${c.color}` : null].filter(x => x !== null).join('. '),
    cakeText: c && c.cakeText !== 'Không' ? c.cakeText : o.lines.map(l => l.cakeText).filter(t => t.trim()).join('; '), avoid: o.brief?.allergy ?? '' }
}
export function missingFor(o: Order) {
  const b = o.brief, out: string[] = []
  if (!b?.allergy.trim()) out.push('Có ai dị ứng hay kiêng gì không')
  if (!b?.people.trim()) out.push('Khoảng mấy người ăn')
  if (!b?.occasion.trim()) out.push('Bánh dùng dịp gì')
  if (!dealOf(o).cakeText.trim() && o.custom?.cakeText !== 'Không') out.push('Có viết chữ lên bánh không')
  if (o.delivery === 'SHIP' && o.address.trim().length < 10) out.push('Địa chỉ giao cụ thể')
  return out
}
/** Câu hỏi soạn sẵn theo mẫu, không qua AI. Không hứa giờ, không nói giá. */
export function draftQuestion(o: Order) {
  const miss = missingFor(o)
  const hello = o.log.some(e => e.type === 'MESSAGE' && e.by === 'shop') ? '' : `Chào ${o.customerName}, tiệm nhận được yêu cầu của bạn: ${dealOf(o).cake}, nhận ${when(o.receiveAt)}. `
  return (hello + (miss.length ? 'Bạn cho tiệm hỏi thêm: ' + miss.map(s => s[0].toLowerCase() + s.slice(1)).join('; ') + '?'
    : 'Bạn còn muốn dặn gì về trang trí hay độ ngọt không? Xong tiệm gửi phiếu chốt để bạn xem.')).slice(0, TEXT_MAX)
}

// ---------------------------------------------------------------- Thao tác của hai phía (OrderFlow.apply)
export const TEXT_MAX = 500, MAX_LOG = 200
/** Khách báo bánh có vấn đề trong chừng này giờ sau khi nhận */
export const ISSUE_HOURS = 24
/** Bản điều khoản khách đồng ý cùng phiếu chốt (Policies.VERSION). App đổi thì đổi ở đây, ca thử đối chiếu sẽ báo nếu quên. */
export const POLICY_VERSION = '29/12/2026'
/** Khách đang thao tác trên đơn của mình */
export const customer = (uid: string, name: string): Actor =>
  ({ uid, name: name.trim() ? name : 'Khách', isAdmin: false, side: 'customer' })
const CUSTOMER_ONLY: Record<CustomerAction['do'], true> = { AcceptQuote: true, ConfirmTalk: true, AcceptChange: true, RejectChange: true,
  AskQuoteChange: true, DeclineQuote: true, ReportTransfer: true, CustomerCancel: true, RequestCancel: true, ConfirmReceived: true,
  ReportIssue: true, ConfirmRefund: true }
export class Refuse extends Error {}
function no(m: string): never { throw new Refuse(m) }
const inRange = (n: number, a: number, b: number) => Number.isSafeInteger(n) && n >= a && n <= b

/** Kiểm tra và áp một thao tác. Sai bước, sai phía hoặc sai tiền thì ném Refuse có câu giải thích, đơn giữ nguyên. */
export function apply(o: Order, a: Action, by: Actor, now: number): Order {
  const side = by.side ?? 'shop'
  if (side === 'customer' && by.uid !== o.userId) no('Đơn này không phải của bạn.')
  // Khách dừng ở 150 dòng (khớp luật Firestore) để tiệm luôn còn chỗ làm nốt đơn
  if (o.log.length >= (side === 'shop' ? MAX_LOG : MAX_LOG - 50)) no('Đơn đã quá nhiều ghi chép, hai bên liên hệ qua điện thoại giúp nhé.')
  if (Object.hasOwn(CUSTOMER_ONLY, a.do)) { if (side !== 'customer') no('Bước này phải do khách tự xác nhận.') }
  else if (a.do !== 'Message' && side !== 'shop') no('Chỉ tiệm làm được bước này.')
  const add = (patch: Partial<Order>, type: LogType, text = '', amount = 0, method: Method = '', ref = ''): Order => ({ ...o, ...patch,
    log: [...o.log, { at: now, type, by: side, uid: by.uid, name: by.name,
      text: text.trim().slice(0, TEXT_MAX), amount, method, ref: ref.trim().slice(0, 40) }] })
  // Dấu đã trao đổi: tiệm nói trước là 1, khách đáp lại là 2
  const spoken = !needsQuote(o) ? {} : { talk: side === 'shop' ? Math.max(o.talk, 1) : o.talk >= 1 ? 2 : 0 }
  const admin = () => { if (!by.isAdmin) no('Bước này cần tài khoản quản trị.') }
  const need = (...s: Status[]) => { if (!s.includes(o.status)) no(`Đơn ${o.id} đang ở bước “${STATUS[o.status]}” nên chưa làm được việc này.`) }
  const words = (t: string, what: string, min = 3) => { if (t.trim().length < min) no(`Bạn ghi ${what} giúp nhé.`) }

  switch (a.do) {
    case 'Confirm':
      need('WAITING')
      if (needsQuote(o)) no('Bánh này cần trao đổi với khách rồi gửi phiếu chốt trước.')
      return add({ status: depositMissing(o) > 0 ? 'AWAITING_DEPOSIT' : 'CONFIRMED' }, 'CONFIRMED', '', o.total)
    case 'SendQuote': {
      if (!needsQuote(o)) no('Chỉ bánh kem và bánh đặt riêng mới cần phiếu chốt.')
      const change = isAgreed(o)
      if (change) { if (!canPropose(o)) no(`Đơn ${o.id} đang ở bước “${STATUS[o.status]}” hoặc đã có khoản hoàn nên không đổi phiếu được nữa.`) } else need('WAITING', 'QUOTED')
      if (!change && o.talk < 2 && o.quoteNo === 0) no('Hai bên chưa trao đổi. Nhắn hoặc gọi khách trước, khách đáp lại rồi mới gửi được phiếu.')
      const items = a.items.filter(i => i.label.trim() || i.amount !== 0)
      if (!items.length) no('Phiếu cần ít nhất một khoản tiền.')
      if (items.some(i => !i.label.trim() || !(i.amount > 0))) no('Mỗi khoản cần có tên và số tiền lớn hơn 0.')
      if (a.shippingFee < 0) no('Phí giao chưa đúng.')
      const sub = items.reduce((s, i) => s + i.amount, 0)
      if (!inRange(sub, 50_000, 50_000_000)) no('Tổng tiền bánh phải từ 50.000đ đến 50.000.000đ.')
      if (!change && a.validUntil <= now) no('Hạn trả lời phải ở phía sau.')
      const d = a.deal ?? dealOf(o), deal = { cake: d.cake.trim().slice(0, TEXT_MAX), cakeText: d.cakeText.trim().slice(0, 60), avoid: d.avoid.trim().slice(0, 200) }
      words(deal.cake, 'bánh gồm mẫu, cỡ, vị')
      const at = a.receiveAt || o.receiveAt
      if (a.receiveAt >= 1 && a.receiveAt <= now) no('Giờ nhận bánh đã qua, chọn lại giờ.')
      const address = ((a.address ?? '').trim() || o.address).slice(0, 200)
      if (o.delivery === 'SHIP' && a.deal) words(address, 'địa chỉ giao', 6)
      const shippingFee = o.delivery === 'PICKUP' ? 0 : a.shippingFee, total = sub + shippingFee - o.discount
      if (total <= 0) no('Tổng sau giảm giá phải lớn hơn 0.')
      const clean = items.map(i => ({ label: i.label.trim().slice(0, 60), amount: i.amount })), note = a.note.trim().slice(0, TEXT_MAX)
      const n = Math.max(o.quoteNo, o.proposal?.no ?? 0) + 1, line = `Lần ${n}` + (note ? '. ' + note : '')
      return change ? add({ proposal: { no: n, deal, receiveAt: at, address, items: clean, subtotal: sub, shippingFee, total, note } }, 'CHANGE_SENT', line, total)
        : add({ status: 'QUOTED', quoteItems: clean, subtotal: sub, shippingFee, total, quoteNote: note, quoteUntil: a.validUntil, quoteNo: n, deal, receiveAt: at, address }, 'QUOTE_SENT', line, total)
    }
    case 'WithdrawChange': if (!o.proposal) no('Không có đề nghị đổi nào đang chờ.'); return add({ proposal: null }, 'CHANGE_WITHDRAWN')
    case 'RecordMoney': {
      if (o.total <= 0 || o.status === 'WAITING' || o.status === 'QUOTED') no('Hai bên chưa chốt đơn nên chưa thu tiền được.')
      if (!(a.amount > 0)) no('Nhập số tiền thực nhận.')
      if (a.method === 'TRANSFER') words(a.ref, 'mã giao dịch hoặc 4 số cuối tài khoản chuyển', 4)
      const fixed = o.log.findLastIndex(e => e.type === 'MONEY_FIX')
      if (a.method === 'TRANSFER' && o.log.slice(fixed + 1).some(e => e.type === 'MONEY_IN' && e.method === 'TRANSFER' && e.ref.toLowerCase() === a.ref.trim().toLowerCase()))
        no(`Khoản có mã ${a.ref.trim()} đã ghi vào đơn này rồi.`)
      const owed = o.status === 'CANCELLED' ? a.amount : Math.max(0, o.received + a.amount - o.total) - Math.max(0, o.received - o.total)
      const got = { received: o.received + a.amount, refundDue: o.refundDue + owed }
      return add({ ...got, status: o.status === 'AWAITING_DEPOSIT' && depositMissing({ ...o, ...got }) === 0 ? 'CONFIRMED' : o.status }, 'MONEY_IN', a.note ?? '', a.amount, a.method, a.ref ?? '')
    }
    case 'TransferNotFound':
      if (!openTransfer(o)) no('Khách chưa báo khoản chuyển nào đang chờ kiểm tra.')
      words(a.note, 'điều khách cần kiểm tra lại'); return add({}, 'TRANSFER_NOT_FOUND', a.note)
    case 'FixMoney': {
      admin(); words(a.reason, 'lý do sửa', 5)
      if (!inRange(a.amount, 1, o.received - o.refunded)) no(`Số tiền sửa phải từ 1đ đến ${vnd(o.received - o.refunded)}.`)
      const left = o.received - a.amount, fix = { received: left, refundDue: Math.min(o.refundDue, left) }
      return add({ ...fix, status: o.status === 'CONFIRMED' && depositMissing({ ...o, ...fix }) > 0 ? 'AWAITING_DEPOSIT' : o.status }, 'MONEY_FIX', a.reason, -a.amount)
    }
    case 'Refund':
      admin()
      if (refundLeft(o) <= 0) no('Đơn này không có khoản nào phải hoàn.')
      if (!inRange(a.amount, 1, refundLeft(o))) no(`Số tiền hoàn phải từ 1đ đến ${vnd(refundLeft(o))}.`)
      if (a.method === 'TRANSFER') words(a.ref, 'mã giao dịch hoàn tiền', 4)
      return add({ refunded: o.refunded + a.amount }, 'REFUND_OUT', '', a.amount, a.method, a.ref ?? '')
    case 'Advance': {
      if (openCancelRequest(o)) no('Khách đang xin hủy. Trả lời khách trước rồi hãy làm tiếp.')
      const next = ({ CONFIRMED: 'IN_PROGRESS', IN_PROGRESS: 'READY', READY: o.delivery === 'SHIP' ? 'DELIVERING' : 'DONE', DELIVERING: 'DONE' } as Partial<Record<Status, 'IN_PROGRESS' | 'READY' | 'DELIVERING' | 'DONE'>>)[o.status]
      if (!next) return no(({ WAITING: needsQuote(o) ? 'Bánh này cần trao đổi với khách rồi gửi phiếu chốt trước.' : 'Hãy xác nhận nhận đơn trước.', QUOTED: 'Đang chờ khách trả lời phiếu chốt.',
        AWAITING_DEPOSIT: 'Chưa nhận đủ cọc nên chưa làm bánh được.' } as Partial<Record<Status, string>>)[o.status] ?? `Đơn ${o.id} đã kết thúc.`)
      if (o.proposal) no('Đang chờ khách trả lời đề nghị đổi phiếu. Chờ khách hoặc rút đề nghị rồi hãy làm tiếp.')
      if (next === 'IN_PROGRESS' && depositMissing(o) > 0) no(`Còn thiếu ${vnd(depositMissing(o))} tiền cọc nên chưa làm bánh được.`)
      if (next === 'DONE' && due(o) > 0) no(`Còn ${vnd(due(o))} chưa thu. Ghi nhận tiền trước rồi mới hoàn tất đơn.`)
      return add({ status: next, completedAt: next === 'DONE' ? now : o.completedAt }, ({ IN_PROGRESS: 'STARTED', READY: 'READY', DELIVERING: 'DELIVERING', DONE: 'DONE' } as const)[next])
    }
    case 'DeliveryFailed': need('DELIVERING'); words(a.reason, 'lý do giao chưa được'); return add({ status: 'READY' }, 'DELIVERY_FAILED', a.reason)
    case 'ShopCancel': {
      if (!isActive(o)) no(`Đơn ${o.id} đã kết thúc.`)
      words(a.reason, 'lý do để khách hiểu', 5)
      const held = o.received - o.refunded
      if (!inRange(a.refund, 0, held)) no(`Số tiền hoàn phải từ 0đ đến ${vnd(held)}.`)
      if (a.refund < held) admin()
      return add({ status: 'CANCELLED', cancelReason: a.reason.trim().slice(0, TEXT_MAX), cancelledBy: 'shop', proposal: null, refundDue: o.refunded + a.refund }, 'CANCELLED', a.reason, a.refund)
    }
    case 'ResolveIssue': {
      if (!openIssue(o)) no('Đơn không có khiếu nại nào đang mở.')
      words(a.text, 'cách tiệm xử lý', 5)
      const held = Math.max(0, o.received - o.refunded - refundLeft(o))
      if (!inRange(a.refund, 0, held)) no(`Số tiền hoàn phải từ 0đ đến ${vnd(held)}.`)
      if (a.refund > 0) admin()
      return add({ refundDue: o.refundDue + a.refund }, 'ISSUE_RESOLVED', a.text, a.refund)
    }
    case 'Message': words(a.text, 'lời nhắn', 1); return add(spoken, 'MESSAGE', a.text)
    case 'NoteTalk':
      if (!needsQuote(o)) no('Đơn này không cần ghi cuộc trao đổi.')
      need('WAITING', 'QUOTED'); words(a.text, 'điều hai bên đã thống nhất', 10)
      return add(spoken, 'TALK_NOTE', `${a.channel}: ${a.text.trim()}`)
    // ------------------------------------------------------------ Khách
    case 'AcceptQuote':
      need('QUOTED')
      if (a.quoteNo !== o.quoteNo) no('Tiệm vừa gửi phiếu mới. Bạn xem lại rồi hãy đồng ý.')
      if (o.quoteUntil >= 1 && o.quoteUntil < now) no('Phiếu đã hết hạn. Bạn nhắn tiệm gửi lại nhé.')
      if (o.receiveAt >= 1 && o.receiveAt <= now) no('Giờ nhận trong phiếu đã qua. Bạn nhắn tiệm hẹn lại giờ nhé.')
      return add({ status: 'AWAITING_DEPOSIT' }, 'QUOTE_ACCEPTED', `Lần ${o.quoteNo}, đồng ý điều khoản bản ${POLICY_VERSION}`, o.total)
    case 'AskQuoteChange':
      need('QUOTED'); words(a.text, 'phần muốn sửa')
      return add({ status: 'WAITING' }, 'QUOTE_CHANGE', a.text)
    case 'DeclineQuote':
      need('QUOTED')
      return add({ status: 'CANCELLED', cancelledBy: 'customer',
        cancelReason: (a.reason.trim() || 'Khách không chốt phiếu').slice(0, TEXT_MAX) }, 'QUOTE_DECLINED', a.reason)
    case 'ReportTransfer':
      if (due(o) <= 0) no('Đơn này không còn khoản nào phải trả.')
      need('AWAITING_DEPOSIT', 'CONFIRMED', 'IN_PROGRESS', 'READY', 'DELIVERING')
      if (openTransfer(o)) no('Tiệm đang kiểm tra khoản bạn báo trước đó.')
      if (!inRange(a.amount, 1_000, due(o))) no(`Số tiền phải từ 1.000đ đến ${vnd(due(o))}.`)
      words(a.ref, 'mã giao dịch hoặc 4 số cuối tài khoản chuyển', 4)
      return add({}, 'TRANSFER_REPORTED', '', a.amount, 'TRANSFER', a.ref)
    case 'CustomerCancel':
      if (!freeCancel(o)) no('Tiệm đã bắt đầu làm bánh. Bạn gửi yêu cầu hủy để tiệm trả lời.')
      words(a.reason, 'lý do hủy')
      return add({ status: 'CANCELLED', cancelReason: a.reason.trim().slice(0, TEXT_MAX), cancelledBy: 'customer', proposal: null,
        refundDue: o.received }, 'CANCELLED', a.reason, o.received)
    case 'RequestCancel':
      need('IN_PROGRESS', 'READY', 'DELIVERING')
      if (openCancelRequest(o)) no('Tiệm đang xem yêu cầu hủy của bạn.')
      words(a.reason, 'lý do hủy')
      return add({}, 'CANCEL_REQUEST', a.reason)
    case 'ConfirmReceived':
      need('DONE')
      if (o.log.some(e => e.type === 'RECEIVED_OK')) no('Bạn đã xác nhận rồi.')
      return add({}, 'RECEIVED_OK')
    case 'ReportIssue':
      need('DONE')
      if (openIssue(o)) no('Tiệm đang xử lý khiếu nại trước của bạn.')
      if (!canReportIssue(o, now)) no(`Đã quá ${ISSUE_HOURS} giờ kể từ khi nhận bánh. Bạn gọi tiệm để được hỗ trợ.`)
      words(a.text, 'vấn đề của bánh', 5)
      return add({}, 'ISSUE', a.text)
    case 'ConfirmRefund':
      if (!refundUnseen(o)) no('Chưa có khoản hoàn nào cần xác nhận.')
      return add({}, 'REFUND_SEEN', '', o.refunded)
    case 'ConfirmTalk':
      if (!openTalkNote(o)) no('Không có nội dung nào cần xác nhận.')
      return add(spoken, 'TALK_OK')
    case 'RejectChange':
      if (!o.proposal) no('Tiệm không có đề nghị đổi nào đang chờ.')
      return add({ proposal: null }, 'CHANGE_REJECTED', a.reason)
    case 'AcceptChange': {
      const p = o.proposal ?? no('Tiệm đã rút đề nghị này.')
      if (a.no !== p.no) no('Tiệm vừa sửa đề nghị. Bạn xem lại rồi hãy đồng ý.')
      if (!canPropose(o)) no(`Đơn ${o.id} đang ở bước “${STATUS[o.status]}” nên không đổi phiếu được nữa.`)
      const next = { deal: p.deal, receiveAt: p.receiveAt, address: p.address, quoteItems: p.items, subtotal: p.subtotal,
        shippingFee: p.shippingFee, total: p.total, quoteNote: p.note, quoteNo: p.no, proposal: null,
        refundDue: Math.max(0, o.received - p.total) }
      // Chưa bắt đầu làm thì tổng mới có thể khiến cọc thiếu hoặc vừa đủ; đang làm rồi thì giữ nguyên bước
      const early = o.status === 'AWAITING_DEPOSIT' || o.status === 'CONFIRMED'
      const status = !early ? o.status : depositMissing({ ...o, ...next }) > 0 ? 'AWAITING_DEPOSIT' : 'CONFIRMED'
      return add({ ...next, status }, 'CHANGE_ACCEPTED', `Lần ${p.no}`, p.total)
    }
  }
}

/** Đang chờ bên nào và tiệm cần làm gì. side: 'shop' | 'customer' | null */
export function turn(o: Order, now: number): { side: Side | null; text: string } {
  const shop = (text: string) => ({ side: 'shop' as const, text }), cust = (text: string) => ({ side: 'customer' as const, text }), t = openTransfer(o)
  if (openIssue(o)) return shop('Khách báo bánh có vấn đề, cần trả lời.')
  if (openCancelRequest(o)) return shop('Khách xin hủy đơn, cần trả lời.')
  if (refundLeft(o) > 0) return shop(`Cần hoàn cho khách ${vnd(refundLeft(o))}.`)
  if (t) return shop(`Khách báo đã chuyển ${vnd(t.amount)}, cần đối chiếu sao kê.`)
  if (o.proposal) return cust('Chờ khách trả lời đề nghị đổi phiếu.')
  switch (o.status) {
    case 'WAITING':
      if (!needsQuote(o)) return shop('Cần xem và xác nhận nhận đơn.')
      if (openTalkNote(o)) return cust('Chờ khách xác nhận nội dung đã trao đổi.')
      if (talkTurn(o) === 'customer') return cust('Chờ khách trả lời.')
      return shop(o.talk < 2 ? `Cần ${o.brief ? CONTACT[o.brief.contact][1] : 'liên lạc với khách'} để trao đổi trước khi gửi phiếu chốt.` : 'Đã trao đổi. Gửi phiếu chốt để khách đồng ý.')
    case 'QUOTED': return o.quoteUntil >= 1 && o.quoteUntil < now ? shop('Phiếu đã hết hạn, cần gửi lại nếu còn nhận làm.') : cust('Đang chờ khách trả lời phiếu chốt.')
    case 'AWAITING_DEPOSIT': return cust(`Chờ khách đặt cọc ${vnd(depositMissing(o))}.`)
    case 'CONFIRMED': return shop('Đã chốt. Bấm bắt đầu khi thợ vào làm.')
    case 'IN_PROGRESS': return shop('Đang làm. Báo xong khi bánh hoàn thiện.')
    case 'READY': return o.delivery === 'SHIP' ? shop('Bánh đã xong, cần giao đi.') : cust('Chờ khách qua lấy bánh.')
    case 'DELIVERING': return shop('Đang giao. Thu đủ tiền rồi hoàn tất đơn.')
    case 'DONE': return { side: null, text: 'Đơn đã hoàn thành.' }
    default: return { side: null, text: 'Đơn đã hủy.' }
  }
}

/** Bước chính của tiệm: [chữ trên nút, hộp thoại] (shopMain trong app) */
export function mainStep(o: Order, isAdmin: boolean): [string, Ask] | null {
  if (openIssue(o)) return ['Trả lời khiếu nại', 'RESOLVE']
  if (openCancelRequest(o)) return ['Đồng ý hủy, chốt tiền hoàn', 'SHOP_CANCEL']
  if (refundLeft(o) > 0) return isAdmin ? ['Ghi đã hoàn tiền', 'REFUND'] : null
  if (openTransfer(o)) return ['Đã thấy tiền về', 'MONEY']
  if (o.proposal) return null
  switch (o.status) {
    case 'WAITING':
      if (!needsQuote(o)) return ['Xem lại và nhận đơn', 'CONFIRM']
      if (o.talk >= 2 || o.quoteNo > 0) return [shopTalks(o) ? 'Gửi phiếu chốt' : 'Gửi phiếu chốt luôn', 'QUOTE']
      if (customerTalks(o)) return null
      return !o.brief || o.brief.contact === 'APP' ? ['Soạn câu hỏi cho khách', 'HELP'] : ['Ghi lại cuộc trao đổi', 'TALK']
    case 'QUOTED': return ['Sửa và gửi lại phiếu', 'QUOTE']
    case 'AWAITING_DEPOSIT': return ['Ghi nhận tiền cọc', 'MONEY']
    case 'CONFIRMED': return ['Bắt đầu làm bánh', 'FINISH']
    case 'IN_PROGRESS': return ['Báo bánh đã xong', 'FINISH']
    case 'READY': if (o.delivery === 'SHIP') return ['Bắt đầu giao', 'FINISH'] // không giao thì rơi xuống như đang giao
    case 'DELIVERING': return due(o) > 0 ? [`Thu ${vnd(due(o))} còn lại`, 'MONEY'] : ['Hoàn tất đơn', 'FINISH']
    default: return null
  }
}
export function otherSteps(o: Order) {
  const out: [string, Ask][] = [], main = mainStep(o, true)?.[1]
  if (needsQuote(o) && o.status === 'WAITING') { if (main !== 'TALK') out.push(['Ghi cuộc gọi', 'TALK']); if (main !== 'HELP') out.push(['Trợ lý soạn nháp', 'HELP']) }
  if (o.proposal) out.push(['Rút đề nghị đổi', 'WITHDRAW']); else if (canPropose(o)) out.push(['Đổi phiếu', 'QUOTE'])
  if (openTransfer(o) && !openIssue(o) && !openCancelRequest(o) && refundLeft(o) === 0) out.push(['Chưa thấy tiền', 'NOT_FOUND'])
  if (openCancelRequest(o)) out.push(['Trả lời, chưa đồng ý hủy', 'KEEP'])
  if (o.status === 'DELIVERING') out.push(['Giao chưa được', 'DELIVERY_FAILED'])
  if (isActive(o) && !openCancelRequest(o)) out.push([o.status === 'WAITING' ? 'Từ chối' : 'Hủy đơn', 'SHOP_CANCEL'])
  return out
}

// ---------------------------------------------------------------- Nhóm việc (OrderFilter)
export const FILTER = { TODO: 'Cần xử lý', CONFIRM: 'Chờ xác nhận', TALK: 'Cần trao đổi', QUOTE: 'Cần gửi phiếu chốt', CHECK_MONEY: 'Cần đối chiếu tiền', REPLY: 'Khách chờ trả lời',
  REFUND: 'Cần hoàn tiền', LATE: 'Quá giờ hẹn', WAIT_CUSTOMER: 'Chờ khách', DEPOSIT: 'Chờ đặt cọc', EXPIRING: 'Phiếu sắp hết hạn', AGREED: 'Đã nhận đơn', MAKING: 'Đang làm',
  HANDOVER: 'Chờ giao', DEBT: 'Còn phải thu', DONE: 'Hoàn thành', CANCELLED: 'Đã hủy', ALL: 'Tất cả' }
export const TASKS: Filter[] = ['LATE', 'REPLY', 'CHECK_MONEY', 'REFUND', 'TALK', 'QUOTE', 'CONFIRM']
export const TABS: Filter[] = ['TODO', 'WAIT_CUSTOMER', 'AGREED', 'MAKING', 'HANDOVER', 'DONE', 'CANCELLED', 'ALL']
export function match(f: Filter, o: Order, now: number): boolean {
  switch (f) {
    case 'TODO': return TASKS.some(t => match(t, o, now))
    case 'CONFIRM': return o.status === 'WAITING' && !needsQuote(o)
    case 'TALK': return shopTalks(o) && o.talk < 2
    case 'QUOTE': return needsQuote(o) && (shopTalks(o) && o.talk >= 2 || o.status === 'QUOTED' && o.quoteUntil >= 1 && o.quoteUntil < now)
    case 'CHECK_MONEY': return !!openTransfer(o)
    case 'REPLY': return !!unanswered(o) && !shopTalks(o) || !!openIssue(o) || !!openCancelRequest(o)
    case 'REFUND': return refundLeft(o) > 0
    case 'LATE': return isAgreed(o) && o.receiveAt >= 1 && o.receiveAt < now
    case 'WAIT_CUSTOMER': return customerTalks(o) || !!o.proposal || o.status === 'QUOTED' && !match('QUOTE', o, now) || match('DEPOSIT', o, now)
    case 'DEPOSIT': return o.status === 'AWAITING_DEPOSIT' && !openTransfer(o)
    case 'EXPIRING': return o.status === 'QUOTED' && o.quoteUntil >= now && o.quoteUntil <= now + 6 * 3_600_000
    case 'AGREED': return o.status === 'CONFIRMED'
    case 'MAKING': return o.status === 'IN_PROGRESS'
    case 'HANDOVER': return o.status === 'READY' || o.status === 'DELIVERING'
    case 'DEBT': return isAgreed(o) && due(o) > 0
    case 'DONE': return o.status === 'DONE'
    case 'CANCELLED': return o.status === 'CANCELLED'
    default: return true
  }
}
export function searchOrder(o: Order, query: string) {
  const q = query.trim().toLowerCase().replace(/^#/, ''), digits = q.replace(/\D/g, '')
  return !q || o.id.toLowerCase().includes(q) || o.customerName.toLowerCase().includes(q) || digits.length >= 3 && o.customerPhone.replace(/\D/g, '').includes(digits)
}
export function overLimit(o: Order, products: Product[], orders: Order[]) {
  const day = dayOf(o.receiveAt), qty = (x: Order, id: string) => x.lines.filter(l => l.productId === id).reduce((s, l) => s + l.quantity, 0)
  return [...new Set(o.lines.map(l => l.productId))].flatMap(id => {
    const p = products.find(p => p.id === id && p.dailyLimit > 0)
    if (!p) return []
    const before = orders.filter(x => x.id !== o.id && (isAgreed(x) || x.status === 'DONE') && dayOf(x.receiveAt) === day).reduce((s, x) => s + qty(x, id), 0), add = qty(o, id)
    return before + add > p.dailyLimit ? [`${p.name}: đã nhận ${before}, đơn này thêm ${add}, sức làm ${p.dailyLimit} mỗi ngày`] : []
  })
}

// ---------------------------------------------------------------- Khách liên hệ (Contact.kt)
export const toContact = (id: string, x: Doc): Contact => ({ uid: id, name: S(x.name), phone: S(x.phone), open: x.open === true, aiPart: S(x.aiPart),
  messages: L(x.messages).filter(M).map(m => ({ at: N(m.at), side: m.side === 'shop' ? 'shop' : 'customer', uid: S(m.uid), name: S(m.name), text: S(m.text), invite: m.invite === true, product: S(m.product), order: S(m.order) })) })
export const waitingSince = (c: Contact) => c.open ? c.messages[c.messages.findLastIndex(m => m.side === 'shop') + 1]?.at ?? 0 : 0
export function sendContact(c: Contact | null, by: Actor, text: string, now: number, order = ''): Contact {
  const said = text.trim().slice(0, TEXT_MAX)
  if (!said) no('Bạn chưa nhập lời nhắn.')
  if (!c) return no('Khách chưa mở cuộc liên hệ nào.')
  if (c.messages.length >= 300) no('Cuộc trò chuyện đã quá dài. Bạn gọi điện để nói tiếp giúp tiệm nhé.')
  return { ...c, open: true, messages: [...c.messages, { at: now, side: 'shop', uid: by.uid, name: by.name, text: said, invite: false, product: '', order }] }
}
/** Người đang nhắn, lấy từ hồ sơ users/{uid} */
export type Asker = { uid: string; name: string; phone: string; blocked?: boolean }
/**
 * Khách nhắn người của tiệm. Chưa có cuộc nào thì mở cuộc mới, đã khép thì mở lại và nối tiếp.
 * aiPart là đoạn hỏi trợ lý khách đồng ý gửi kèm: chỉ nhận lúc mở cuộc, đang nói chuyện thì giữ đoạn cũ.
 */
export function askShop(c: Contact | null, by: Asker, customerUid: string, text: string, now: number,
  { aiPart = '', product = '' }: { aiPart?: string; product?: string } = {}): Contact {
  const said = text.trim().slice(0, TEXT_MAX)
  if (!said) no('Bạn chưa nhập lời nhắn.')
  if (by.uid !== customerUid) no('Cuộc trò chuyện này không thuộc tài khoản của bạn.')
  if (by.blocked) no('Tài khoản đang tạm khoá, bạn gọi tiệm để được hỗ trợ.')
  if (c && c.messages.length >= 300) no('Cuộc trò chuyện đã quá dài. Bạn gọi điện để nói tiếp giúp tiệm nhé.')
  return { uid: c?.uid ?? by.uid, name: by.name, phone: by.phone, open: true, aiPart: c?.open ? c.aiPart : aiPart.slice(0, 6_000),
    messages: [...c?.messages ?? [], { at: now, side: 'customer', uid: by.uid, name: by.name, text: said, invite: false,
      product: product.slice(0, 80), order: '' }] }
}
/** Phần ghi xuống contacts/{uid}. Luật Firestore đòi updatedAt bằng đúng giờ của lời nhắn cuối. */
export const contactDoc = ({ uid: _, ...c }: Contact): Doc => ({ ...c, updatedAt: c.messages.at(-1)?.at ?? 0 })
/** Mẫu khách hỏi gần nhất trong cuộc nhắn */
export const askedCake = (c: Contact, menu: Product[]) => { const m = c.messages.findLast(m => m.product); return m && menu.find(p => p.id === m.product) }
/** Đơn tiệm lập ngay từ cuộc nhắn (Contact.kt): khách không phải điền lại phiếu, nhưng vẫn phải tự đồng ý phiếu chốt. */
export function orderFromContact(id: string, c: Contact, cake: Product | undefined, delivery: Order['delivery'], by: Actor, now: number): Order {
  if (!c.messages.some(m => m.side === 'shop') || !c.messages.some(m => m.side === 'customer')) no('Trả lời khách trước đã, hai bên thống nhất rồi hãy lập phiếu.')
  return { id, userId: c.uid, customerName: c.name, customerPhone: c.phone, imageKey: cake?.imageKey || 'bow', isCustom: false, custom: null, status: 'WAITING', subtotal: 0, shippingFee: 0, discount: 0, total: 0, delivery, address: '', payment: 'DEPOSIT',
    lines: cake ? [{ productId: cake.id, name: cake.name, option: 'theo trao đổi', quantity: 1, unitPrice: 0, cakeText: '' }] : [], receiveAt: dayStart(dayOf(now) + 1) + 10 * 3_600_000, createdAt: now, completedAt: 0, note: '', quoteNote: '', quoteItems: [],
    brief: { occasion: '', people: '', allergy: '', contact: 'APP', story: '' }, deal: null, talk: 2, proposal: null, quoteUntil: 0, quoteNo: 0, received: 0, refundDue: 0, refunded: 0, cancelReason: '', cancelledBy: '',
    log: [{ at: now, type: 'SHOP_OPENED', by: 'shop', uid: by.uid, name: by.name, text: '', amount: 0, method: '', ref: '' }] }
}
export function inbox(contacts: Contact[], orders: Order[]): Waiting[] {
  return [...contacts.filter(c => waitingSince(c) > 0).map(c => ({ key: 'k-' + c.uid, uid: c.uid, orderId: '', name: c.name, text: c.messages.at(-1)!.text, since: waitingSince(c) })),
    ...orders.filter(shopTalks).map(o => ({ key: 'o-' + o.id, uid: o.userId, orderId: o.id, name: o.customerName,
      text: o.log.findLast(e => e.by === 'customer' && e.type !== 'PLACED' && e.text.trim())?.text ?? summary(o),
      since: o.log[o.log.findLastIndex(e => e.by === 'shop') + 1]?.at ?? o.createdAt }))].sort((a, b) => a.since - b.since)
}

// ---------------------------------------------------------------- Sổ thu chi (ShopReport.kt)
export function ledger(orders: Order[]): Row[] {
  return orders.flatMap(o => {
    const rows: Row[] = o.log.filter(e => ['MONEY_IN', 'MONEY_FIX', 'REFUND_OUT'].includes(e.type))
      .map(e => ({ at: e.at, order: o, type: e.type, amount: e.type === 'REFUND_OUT' ? -e.amount : e.amount, method: e.method, ref: e.ref, by: e.name, note: e.text }))
    const old = o.received - rows.filter(r => r.type !== 'REFUND_OUT').reduce((s, r) => s + r.amount, 0)
    return old === 0 ? rows : [...rows, { at: o.completedAt > 0 ? o.completedAt : o.createdAt, order: o, type: 'MONEY_IN', amount: old, method: '', ref: '', by: 'Bản cũ', note: 'Ghi từ trước khi có sổ thu chi' } satisfies Row]
  }).sort((a, b) => b.at - a.at)
}
export const PERIODS = ['Hôm nay', '7 ngày', '30 ngày', 'Tháng']
/** [ngày đầu, ngày cuối] tính theo dayOf */
export function period(i: number, now: number): [number, number] { const t = dayOf(now); return [i === 0 ? t : i === 1 ? t - 6 : i === 2 ? t - 29 : t - parts(now).d + 1, t] }
export function report(rows: Row[], [from, to]: [number, number]) {
  const r = rows.filter(x => x.at > 0 && dayOf(x.at) >= from && dayOf(x.at) <= to), sum = (f: (x: Row) => boolean) => r.filter(f).reduce((s, x) => s + x.amount, 0)
  const net = sum(() => true), cash = sum(x => x.method === 'CASH'), transfer = sum(x => x.method === 'TRANSFER')
  return { rows: r, net, cash, transfer, other: net - cash - transfer, moneyIn: sum(x => x.type !== 'REFUND_OUT'), refunds: 0 - sum(x => x.type === 'REFUND_OUT') }
}
