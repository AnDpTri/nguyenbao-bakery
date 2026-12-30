// Đối chiếu phần tự điền phiếu chốt với app (SlipReader.kt). Dữ liệu do WebParityExport.kt xuất ra.
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import test from 'node:test'
import * as F from '../../web-shared/flow.ts'
import { fillSlip, moneyIn, talkOfOrder, toFacts } from '../../web-shared/slip.ts'

const g: any = JSON.parse(readFileSync(new URL('../../app/build/web-parity.json', import.meta.url), 'utf8'))

test('đọc số tiền trong câu nhắn', () => { for (const [text, want] of g.money) assert.deepEqual([...moneyIn(text)].sort((a, b) => a - b), want, text) })

test(`tự điền phiếu chốt: ${g.slips.length} tình huống`, () => {
  const seen = new Set<string>()
  for (const [i, c] of g.slips.entries()) {
    const o = F.toOrder(c.order.id, c.order.data), r = fillSlip(o, c.facts, c.talk, g.now), want = F.toOrder(o.id, c.out.data)
    assert.deepEqual(talkOfOrder(o).map(l => [l.shop, l.text]), c.own, `lời trao đổi ${i}`)
    assert.deepEqual({ read: r.read, missing: r.missing }, { read: c.out.read, missing: c.out.missing }, `tình huống ${i}`)
    for (const k of ['deal', 'delivery', 'address', 'receiveAt', 'quoteItems', 'quoteNote', 'shippingFee'] as const) assert.deepEqual(r.order[k], want[k], `tình huống ${i}, ${k}`)
    r.missing.forEach(m => seen.add(m))
  }
  assert.ok(seen.size >= 7, 'đủ loại mục còn thiếu')
})

test('AI trả sai khuôn thì không làm hỏng phiếu', () => {
  assert.equal(toFacts(null), null); assert.equal(toFacts('x'), null)
  assert.deepEqual(toFacts({ cake: 5, items: [{ label: 'Bánh', amount: '450000' }, null], noText: 'true' }), { cake: '', cakeText: '', noText: false, avoid: '', delivery: '', address: '', date: '', time: '', note: '', items: [{ label: 'Bánh', amount: 450000 }, { label: '', amount: 0 }] })
})
