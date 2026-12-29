/*
 * Giá giỏ hàng của khách. Chép đúng từ app: Pricing.kt, Promo.kt (voucherOff), CartScreen.kt, CartViewModel.kt.
 * Máy chủ tính lại từng dòng ở firestore.rules (linePrice, shippingOk, discountOk), nên số ở đây sai là đơn bị từ chối.
 * Ưu đãi đặt sớm và combo Noel chỉ dành cho bánh kem, mà bánh kem thì chưa có giá, nên không có mặt trong hoá đơn.
 */
import { needsTalk } from './products.ts'
import type { Campaign, Line, Order, Product, ShopSettings } from './types.ts'

/** Luật Firestore kiểm giá từng dòng và không có vòng lặp, nên mỗi đơn chỉ được chừng này dòng */
export const MAX_LINES = 6
export const SIZES = [{ label: '16cm', people: '6–8 người', extra: 0 }, { label: '18cm', people: '8–10 người', extra: 60_000 },
  { label: '20cm', people: '12–14 người', extra: 120_000 }]
export const FLAVORS = ['Vani', 'Socola', 'Trà xanh']
export const ADDONS = [{ id: 'candle', label: 'Nến số', price: 10_000 }, { id: 'card', label: 'Thiệp chúc mừng', price: 15_000 },
  { id: 'knife', label: 'Dao, đĩa, nĩa', price: 0 }]

export type CartItem = { productId: string; sizeIndex: number; flavorIndex: number; addonIds: string[]; quantity: number; cakeText: string
  /** Số trên nến khi chọn "Nến số", ví dụ "18" */
  candleNumber: string }
/** Dòng món ghi vào đơn mới: kèm cỡ và phụ kiện để máy chủ kiểm lại đúng giá */
export type PricedLine = Line & { sizeIndex: number; addonIds: string[] }
export type CartLine = { product: Product; line: PricedLine }
export type Voucher = Pick<Campaign, 'kind' | 'value' | 'maxOff' | 'minOrder'>
/** asks: giỏ có bánh kem nên chỉ gửi yêu cầu, mọi số tiền bằng 0 tới khi tiệm báo giá */
export type Bill = { asks: boolean; sub: number; ship: number; off: number; total: number }

/** Giá một món kèm phụ kiện. Bánh kem không niêm yết giá nên là 0, màn hình hiện "Liên hệ". */
export const unitPrice = (p: Product, addonIds: string[]) => needsTalk(p) ? 0
  : p.price + addonIds.reduce((s, id) => s + (ADDONS.find(a => a.id === id)?.price ?? 0), 0)

/** Ghép món trong giỏ với thực đơn hôm nay, nên giá luôn là giá mới nhất chứ không phải giá lúc bỏ vào giỏ */
export function cartLine(i: CartItem, p: Product): CartLine {
  const extras = i.addonIds.flatMap(id => ADDONS.filter(a => a.id === id))
    .map(a => a.id === 'candle' && i.candleNumber.trim() ? `${a.label} ${i.candleNumber}` : a.label)
  const option = [p.sized ? `${SIZES[i.sizeIndex].label} · ${FLAVORS[i.flavorIndex]}` : p.unit, ...extras].join(' · ')
  return { product: p, line: { productId: p.id, name: p.name, option, quantity: i.quantity, unitPrice: unitPrice(p, i.addonIds),
    cakeText: i.cakeText, sizeIndex: p.sized ? i.sizeIndex : 0, addonIds: i.addonIds } }
}
export const shipping = (sub: number, delivery: Order['delivery'], s: Pick<ShopSettings, 'shippingFee' | 'freeShipFrom'>) =>
  delivery === 'PICKUP' || sub === 0 || sub >= s.freeShipFrom ? 0 : s.shippingFee

/** Tiền một voucher giảm cho đơn, 0 nếu chưa đủ điều kiện. Hạn dùng do nơi gọi kiểm. */
export function voucherOff(v: Voucher, sub: number, ship: number) {
  if (sub < v.minOrder) return 0
  if (v.kind === 'FREESHIP') return ship
  if (v.kind === 'AMOUNT') return Math.min(v.value, sub)
  const off = Math.trunc(sub * v.value / 100)
  return v.maxOff > 0 ? Math.min(off, v.maxOff) : off
}
/** Trần giảm giá của máy chủ (discountOk): vượt một đồng là cả đơn bị từ chối */
export const discountCap = (sub: number, ship: number) => ship + Math.min(Math.trunc(sub / 2), 200_000)

export function bill(lines: CartLine[], delivery: Order['delivery'], shop: Pick<ShopSettings, 'shippingFee' | 'freeShipFrom'>,
  voucher: Voucher | null = null): Bill {
  if (lines.some(l => needsTalk(l.product))) return { asks: true, sub: 0, ship: 0, off: 0, total: 0 }
  const sub = lines.reduce((s, l) => s + l.line.unitPrice * l.line.quantity, 0), ship = shipping(sub, delivery, shop)
  const off = voucher ? Math.min(voucherOff(voucher, sub, ship), discountCap(sub, ship)) : 0
  return { asks: false, sub, ship, off, total: Math.max(0, sub + ship - off) }
}
/** Vì sao giỏ chưa đặt được, rỗng là được */
export function cartProblem(lines: CartLine[]) {
  if (lines.length > MAX_LINES) return `Mỗi đơn tối đa ${MAX_LINES} món khác nhau, bạn tách thành hai đơn giúp tiệm.`
  if (!lines.length) return 'Giỏ hàng đang trống.'
  if (lines.some(l => l.product.status !== 'SELLING')) return 'Giỏ có món tạm hết hoặc đã ngừng bán. Bạn xóa món đó để tiếp tục đặt hàng.'
  return ''
}
