// Đối chiếu giá giỏ hàng với app (Pricing, Promos, CartLine). Dữ liệu do WebParityExport.kt xuất ra.
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import test from 'node:test'
import * as C from '../../web-shared/cart.ts'
import * as P from '../../web-shared/products.ts'
import * as Shop from '../../web-shared/shop.ts'

const g: any = JSON.parse(readFileSync(new URL('../../app/build/web-parity.json', import.meta.url), 'utf8'))

test('bảng cỡ, cốt, phụ kiện và số dòng tối đa giống app', () => {
  assert.deepEqual({ maxLines: C.MAX_LINES, sizes: C.SIZES.map(s => [s.label, s.people, s.extra]), flavors: C.FLAVORS,
    addons: C.ADDONS.map(a => [a.id, a.label, a.price]) }, g.cartRules)
})
test(`giỏ hàng: ${g.carts.length} tình huống`, () => {
  let capped = 0
  for (const [i, c] of g.carts.entries()) {
    const lines = c.lines.map((l: any) => C.cartLine(l.item, P.toProduct(l.product.id, l.product.data)))
    assert.deepEqual(lines.map((l: any) => l.line), c.lines.map((l: any) => l.line), `giỏ ${i}`)
    const b = C.bill(lines, c.delivery, Shop.toSettings(c.shop), c.voucher), cap = C.discountCap(c.sub, c.ship), off = Math.min(c.off, cap)
    // App chưa chặn trần, máy chủ thì có: phần vượt trần bị máy chủ từ chối cả đơn nên bản web cắt ngay từ đây
    if (c.off > cap) capped++
    assert.deepEqual(b, { asks: c.asks, sub: c.sub, ship: c.ship, off, total: c.total + c.off - off }, `giỏ ${i}`)
  }
  assert.ok(capped > 5, 'chưa đủ giỏ chạm trần giảm giá')
})
test('giỏ chưa đặt được thì nói rõ vì sao', () => {
  const p = P.toProduct('pizza', { name: 'Pizza', price: 25_000, unit: 'cái', categoryId: 'man', status: 'SELLING' })
  const item = { productId: 'pizza', sizeIndex: 0, flavorIndex: 0, addonIds: [], quantity: 1, cakeText: '', candleNumber: '' }
  const line = (x = p) => C.cartLine(item, x)
  assert.equal(C.cartProblem([]), 'Giỏ hàng đang trống.')
  assert.equal(C.cartProblem(Array(6).fill(line())), '')
  assert.equal(C.cartProblem(Array(7).fill(line())), 'Mỗi đơn tối đa 6 món khác nhau, bạn tách thành hai đơn giúp tiệm.')
  assert.equal(C.cartProblem([line({ ...p, status: 'SOLD_OUT' })]),
    'Giỏ có món tạm hết hoặc đã ngừng bán. Bạn xóa món đó để tiếp tục đặt hàng.')
})
test('trần giảm giá: phí giao cộng nửa tiền bánh, nhiều nhất phí giao cộng 200.000đ', () => {
  assert.deepEqual([[25_001, 0], [100_000, 20_000], [900_000, 0]].map(([s, f]) => C.discountCap(s, f)), [12_500, 70_000, 200_000])
})
