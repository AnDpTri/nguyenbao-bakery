// Tự điền phiếu chốt từ cuộc trao đổi. Bản song song của SlipReader.kt, đối chiếu bằng web-admin/tests/slip.test.ts.
import { dealOf } from './flow.ts'
import type { Contact, Order } from './types.ts'

export type TalkLine = { shop: boolean; text: string }
/** Điều AI đọc được, chưa kiểm. Mục nào cuộc trao đổi không nói tới thì để trống. */
export type SlipFacts = { cake: string; cakeText: string; noText: boolean; avoid: string; delivery: string; address: string; date: string; time: string; items: { label: string; amount: number }[]; note: string }
export type SlipReady = { order: Order; missing: string[]; read: boolean }

const trim = (all: TalkLine[]) => {
  let room = 6_000; const out: TalkLine[] = []
  for (const l of all.slice(-40).reverse()) { room -= l.text.length; if (room < 0) break; out.unshift(l) }
  return out
}
export function talkOfContact(c: Contact): TalkLine[] {
  const from = c.messages.findLastIndex(m => m.order.trim()) + 1
  const before = from > 0 ? [] : c.aiPart.split(/\r\n|\n|\r/).filter(l => l.startsWith('Khách: ')).map(l => ({ shop: false, text: l.slice(7) }))
  return trim([...before, ...c.messages.slice(from).filter(m => !m.invite).map(m => ({ shop: m.side === 'shop', text: m.text }))])
}
export function talkOfOrder(o: Order): TalkLine[] {
  const b = o.brief, told = [dealOf(o).cake, b?.occasion?.trim() && 'Dịp: ' + b.occasion, b?.people?.trim() && 'Số người: ' + b.people, b?.allergy?.trim() && 'Dị ứng: ' + b.allergy, b?.story, o.note].filter((t): t is string => !!t?.trim())
  return trim([...told.map(text => ({ shop: false, text })), ...o.log.filter(e => e.text.trim() && ['MESSAGE', 'TALK_NOTE', 'QUOTE_CHANGE'].includes(e.type)).map(e => ({ shop: e.by === 'shop', text: e.text }))])
}

/** Mọi số tiền có trong một câu: "450k", "1tr2", "1 triệu rưỡi", "450.000đ" */
export function moneyIn(text: string): Set<number> {
  const t = text.toLowerCase(), out = new Set<number>(), tenths = (s: string) => Number(s.padEnd(6, '0').slice(0, 6))
  for (const m of t.matchAll(/(?<!\d)\d{1,3}(?:[.,]\d{3})+(?!\d)/g)) out.add(Number(m[0].replace(/\D/g, '')))
  for (const m of t.matchAll(/(?<![\d.,])(\d+)(?:[.,](\d+))?\s*(?:triệu|trieu|tr|củ)\s*(rưỡi|ruoi|\d{1,3})?(?![\d\p{L}])/gu)) out.add(Number(m[1]) * 1_000_000 + (m[2] ? tenths(m[2]) : 0) + (!m[3] ? 0 : /^\d/.test(m[3]) ? tenths(m[3]) : 500_000))
  for (const m of t.matchAll(/(?<![\d.,])(\d+)(?:[.,](\d))?\s*(?:k|nghìn|nghin|ngàn|ngan)(?!\p{L})/gu)) out.add(Number(m[1]) * 1_000 + Number(m[2] ?? 0) * 100)
  for (const m of t.matchAll(/(?<![\d.,])\d{5,9}(?![\d.,]*\d)/g)) out.add(Number(m[0]))
  return out
}

const ALLERGY = /dị ứng|di ung|kiêng|kieng|không ăn được|khong an duoc|ăn chay|tiểu đường/, PLAIN_TOP = /(không|ko|khong|k|khỏi|khoi|đừng|dung) (cần |can )?(viết|viet|ghi|chữ|chu)/, SIZE = /\d{2} ?cm/, SHIPPING = /phí giao|phi giao|tiền ship|phí ship|giao hàng|^ship/
const moment = (date: string, time: string) => {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(date)) return NaN
  const at = Date.parse(`${date}T${time}:00+07:00`)
  return new Date(at + 7 * 3_600_000).toISOString().slice(0, 10) === date ? at : NaN
}

/** Ghép điều AI đọc được vào đơn nháp. Tiền chỉ được điền khi chính tiệm đã nói đúng số đó; dị ứng khách đã khai luôn được giữ. */
export function fillSlip(o: Order, f: SlipFacts | null, talk: TalkLine[], now: number): SlipReady {
  if (!f) return { order: o, missing: [], read: false }
  const base = dealOf(o), said = new Set(talk.filter(l => l.shop).flatMap(l => [...moneyIn(l.text)])), tidy = (s: string, max: number) => s.trim().slice(0, max), head = (s: string) => s.charAt(0).toUpperCase() + s.slice(1)
  // "Không viết chữ" phải do chính lời nhắn nói ra, AI không được tự kết luận
  const noText = f.noText && talk.some(l => PLAIN_TOP.test(l.text.toLowerCase()))
  // Cỡ chỉ thấy ở khoản tiền thì đưa cả vào mô tả, thợ làm theo dòng này
  const inItems = f.items.map(i => SIZE.exec(i.label.toLowerCase())?.[0]).find(Boolean), sized = (c: string) => SIZE.test(c.toLowerCase()) || !inItems ? c : `${c}, ${inItems}`.slice(0, 400)
  const cake0 = tidy(f.cake, 400), cake = cake0.length > 3 && !moneyIn(cake0).size ? sized(head(cake0)) : base.cake, words = noText ? '' : tidy(f.cakeText, 60) || base.cakeText
  const read = talk.some(l => ALLERGY.test(l.text.toLowerCase())) ? tidy(f.avoid, 200) : ''
  const avoid = !base.avoid.trim() || read.includes(base.avoid) ? read || base.avoid : !read || base.avoid !== 'Không có' ? base.avoid : read
  const ship = f.delivery === 'SHIP' || (f.delivery !== 'PICKUP' && o.delivery === 'SHIP'), address = tidy(f.address, 200) || o.address
  const hour = /^([01]\d|2[0-3]):[0-5]\d$/.test(f.time), t = moment(f.date, hour ? f.time : '10:00'), at = t > now && t < now + 60 * 86_400_000 ? t : 0
  const named = f.items.map(i => ({ label: head(tidy(i.label, 60)), amount: said.has(i.amount) ? i.amount : 0 })).filter(i => i.label).slice(0, 8)
  const fee = named.find(i => SHIPPING.test(i.label.toLowerCase()) && i.amount > 0)?.amount, items = named.filter(i => !SHIPPING.test(i.label.toLowerCase()))
  const missing: string[] = []
  if (cake.length < 4) missing.push('Mẫu, cỡ, vị bánh')
  if (!at) missing.push('Ngày giờ nhận'); else if (!hour) missing.push('Giờ nhận')
  if (ship && address.length < 6) missing.push('Địa chỉ giao')
  if (!items.some(i => i.amount > 0) && !o.quoteItems.length) missing.push('Giá'); else if (items.some(i => !i.amount)) missing.push('Tiền của vài khoản')
  if (!words.trim() && !noText) missing.push('Chữ trên bánh')
  if (!avoid.trim()) missing.push('Dị ứng, kiêng')
  const note = tidy(f.note, 300)
  return { read: true, missing, order: { ...o, deal: { cake, cakeText: words, avoid }, delivery: ship ? 'SHIP' : 'PICKUP', address, receiveAt: at || o.receiveAt, quoteItems: items.length ? items : o.quoteItems, quoteNote: moneyIn(note).size ? o.quoteNote : note, shippingFee: ship ? fee ?? o.shippingFee : 0 } }
}

/** Đưa JSON của AI về đúng khuôn; thiếu hay sai kiểu thì coi như không đọc được mục đó */
export function toFacts(j: any): SlipFacts | null {
  if (!j || typeof j !== 'object') return null
  const s = (v: unknown) => typeof v === 'string' ? v.normalize('NFC') : ''
  return { cake: s(j.cake), cakeText: s(j.cakeText), noText: j.noText === true, avoid: s(j.avoid), delivery: s(j.delivery), address: s(j.address), date: s(j.date), time: s(j.time), note: s(j.note),
    items: (Array.isArray(j.items) ? j.items : []).map((i: any) => ({ label: s(i?.label), amount: Math.round(Number(i?.amount)) || 0 })) }
}
