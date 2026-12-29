// Đối chiếu thao tác của khách trên đơn với app. Dữ liệu do WebParityExport.kt xuất ra.
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import test from 'node:test'
import * as F from '../../web-shared/flow.ts'

const g: any = JSON.parse(readFileSync(new URL('../../app/build/web-parity.json', import.meta.url), 'utf8'))
/** Chạy và trả về [kết quả, câu từ chối]; lỗi lạ thì ném tiếp để không bị nhầm thành từ chối đúng */
function attempt<T>(job: () => T): [T | null, string | null] {
  try { return [job(), null] } catch (e) { if (!(e instanceof F.Refuse)) throw e; return [null, e.message] }
}

test(`thao tác của khách: ${g.customer.length} tình huống`, () => {
  for (const [i, c] of g.customer.entries()) {
    const at = `tình huống ${i}, ${c.action.do}, đơn ${c.id} ${c.before.status}`, before = F.toOrder(c.id, c.before)
    const [changed, error] = attempt(() => F.changedFields(before, F.apply(before, c.action, c.by, c.now)))
    assert.equal(error, c.error, at)
    assert.deepEqual(changed, c.changed ?? null, at)
  }
})
test('bộ tình huống đủ mọi thao tác và mọi câu từ chối phía khách', () => {
  const won = g.customer.filter((c: any) => !c.error && c.by.side === 'customer').map((c: any) => c.action.do)
  for (const k of ['AcceptQuote', 'ConfirmTalk', 'AcceptChange', 'RejectChange', 'AskQuoteChange', 'DeclineQuote', 'ReportTransfer',
    'CustomerCancel', 'RequestCancel', 'ConfirmReceived', 'ReportIssue', 'ConfirmRefund', 'Message'])
    assert.ok(won.filter((x: string) => x === k).length >= 10, 'chưa đủ tình huống thành công cho ' + k)
  const said = new Set(g.customer.map((c: any) => c.error).filter(Boolean)), all = [...said].join('\n')
  for (const t of ['Đơn này không phải của bạn', 'quá nhiều ghi chép', 'Chỉ tiệm làm được bước này', 'phải do khách tự xác nhận',
    'chưa làm được việc này', 'Tiệm vừa gửi phiếu mới', 'Phiếu đã hết hạn', 'Giờ nhận trong phiếu đã qua', 'phần muốn sửa',
    'không còn khoản nào phải trả', 'khoản bạn báo trước đó',
    'Số tiền phải từ 1.000đ', '4 số cuối', 'Tiệm đã bắt đầu làm bánh', 'lý do hủy', 'đang xem yêu cầu hủy',
    'Bạn đã xác nhận rồi', 'khiếu nại trước của bạn',
    'Đã quá 24 giờ', 'vấn đề của bánh', 'Chưa có khoản hoàn nào', 'lời nhắn',
    'Không có nội dung nào cần xác nhận', 'không có đề nghị đổi nào đang chờ',
    'Tiệm đã rút đề nghị này', 'Tiệm vừa sửa đề nghị', 'nên không đổi phiếu được nữa'])
    assert.ok(all.includes(t), 'chưa có tình huống nào bị từ chối vì: ' + t)
})
test('không ghi phía nào thì vẫn là tiệm, như trang quản trị đang gọi', () => {
  const c = g.customer.find((c: any) => c.action.do === 'Message' && !c.error && c.by.side === 'customer'), o = F.toOrder(c.id, c.before)
  assert.equal(F.apply(o, { do: 'Message', text: 'dạ' }, { uid: 'nv', name: 'Tiệm', isAdmin: false }, c.now).log.at(-1)!.by, 'shop')
  assert.deepEqual(F.customer('u1', ' '), { uid: 'u1', name: 'Khách', isAdmin: false, side: 'customer' })
})
