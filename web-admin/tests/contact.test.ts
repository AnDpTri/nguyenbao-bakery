// Đối chiếu nhắn tin ở mục Liên hệ với app (ContactFlow), cả hai phía. Dữ liệu do WebParityExport.kt xuất ra.
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import test from 'node:test'
import * as F from '../../web-shared/flow.ts'

const g: any = JSON.parse(readFileSync(new URL('../../app/build/web-parity.json', import.meta.url), 'utf8'))
/** Chạy và trả về [kết quả, câu từ chối]; lỗi lạ thì ném tiếp để không bị nhầm thành từ chối đúng */
function attempt<T>(job: () => T): [T | null, string | null] {
  try { return [job(), null] } catch (e) { if (!(e instanceof F.Refuse)) throw e; return [null, e.message] }
}

test(`nhắn tin: ${g.says.length} tình huống`, () => {
  const seen = new Set<string | null>()
  for (const [i, c] of g.says.entries()) {
    const before = c.before && F.toContact(c.before.id, c.before.data)
    const [after, error] = attempt(() => c.by.staff ? F.sendContact(before, c.by, c.text, c.now, c.order)
      : F.askShop(before, c.by, c.customerUid, c.text, c.now, { aiPart: c.aiPart, product: c.product }))
    assert.equal(error, c.error, `tình huống ${i}`)
    assert.deepEqual(after && { id: after.uid, data: F.contactDoc(after) }, c.after, `tình huống ${i}`)
    seen.add(error)
  }
  assert.equal(seen.size, 6, 'đủ 5 câu từ chối và ca nhắn được')
})
