// Thử hành vi của firestore.rules trên bộ giả lập, không cần cài thêm thư viện.
// Chạy trong thư mục firebase/:
//   firebase emulators:exec --only firestore --project demo-nguyenbao "node tests/rules.test.mjs"
const HOST = process.env.FIRESTORE_EMULATOR_HOST ?? '127.0.0.1:8080'
const PROJECT = process.env.GCLOUD_PROJECT ?? 'demo-nguyenbao'
const ROOT = `projects/${PROJECT}/databases/(default)/documents`
const b64 = o => Buffer.from(JSON.stringify(o)).toString('base64url')
const EMAIL = { khach: 'Lan@gmail.com' } // email trong mã đăng nhập, Firebase có thể đổi hoa thường
const token = uid => uid === 'owner' ? 'owner' : `${b64({ alg: 'none', typ: 'JWT' })}.${b64({ sub: uid, user_id: uid, ...EMAIL[uid] ? { email: EMAIL[uid].toLowerCase() } : {}, iss: `https://securetoken.google.com/${PROJECT}`, aud: PROJECT,
  iat: Math.floor(Date.now() / 1000), exp: Math.floor(Date.now() / 1000) + 3600, auth_time: 1, firebase: { sign_in_provider: uid.startsWith('an-') ? 'anonymous' : 'password', identities: {} } })}.`
const enc = v => v === null ? { nullValue: null } : Array.isArray(v) ? { arrayValue: { values: v.map(enc) } }
  : typeof v === 'object' ? { mapValue: { fields: fields(v) } } : typeof v === 'string' ? { stringValue: v } : typeof v === 'boolean' ? { booleanValue: v } : { integerValue: String(v) }
const fields = o => Object.fromEntries(Object.entries(o).map(([k, v]) => [k, enc(v)]))
async function call(uid, method, path, body) {
  const r = await fetch(`http://${HOST}/v1/${path}`, { method, headers: { ...(uid ? { Authorization: `Bearer ${token(uid)}` } : {}), 'Content-Type': 'application/json' }, body: body && JSON.stringify(body) })
  return { ok: r.ok, status: r.status, text: r.ok ? '' : (await r.text()) }
}
const commit = (uid, ...writes) => call(uid, 'POST', `${ROOT}:commit`, { writes })
const name = p => `${ROOT}/${p}`
const create = (uid, p, d) => commit(uid, { update: { name: name(p), fields: fields(d) }, currentDocument: { exists: false } })
const update = (uid, p, d) => commit(uid, { update: { name: name(p), fields: fields(d) }, updateMask: { fieldPaths: Object.keys(d) }, currentDocument: { exists: true } })
const remove = (uid, p) => commit(uid, { delete: name(p) })
const get = (uid, p) => call(uid, 'GET', name(p))
const put = async (p, d) => { const r = await commit('owner', { update: { name: name(p), fields: fields(d) } }); if (!r.ok) throw Error(r.text) }

let pass = 0; const bad = []
function judge(want, label, r) {
  // Luật bị lỗi khi tính (thiếu trường, quá giới hạn) cũng trả 403: hiện chi tiết để không nhầm với chặn đúng
  const denied = r.status === 403
  if (want ? r.ok : denied) pass++; else bad.push(`${want ? 'PHẢI CHO' : 'PHẢI CHẶN'}: ${label} → ${r.status} ${r.text.replace(/\s+/g, ' ').slice(0, 260)}`)
}
const yes = async (l, p) => judge(true, l, await p)
const no = async (l, p) => judge(false, l, await p)

const C = 'khach', X = 'nguoila', S = 'nhanvien', A = 'chutiem'
const now = () => Date.now()
const e = (type, by, uid, amount = 0, more = {}) => ({ at: now(), type, by, uid, name: uid, text: '', amount, method: '', ref: '', ...more })
const c = (t, a, m) => e(t, 'customer', C, a, m), s = (t, a, m) => e(t, 'shop', S, a, m), ad = (t, a, m) => e(t, 'shop', A, a, m)
const line = (o = {}) => ({ productId: 'bento', name: 'Bento', option: 'hộp', quantity: 1, unitPrice: 120000, cakeText: '', sizeIndex: 0, addonIds: [], ...o })
const order = (o = {}) => ({ userId: C, customerName: 'Lan', customerPhone: '09', isCustom: false, lines: [line()], imageKey: 'bento', status: 'WAITING', subtotal: 120000, shippingFee: 20000,
  discount: 0, total: 140000, delivery: 'SHIP', address: 'x', payment: 'COD', receiveAt: now() + 9e6, createdAt: now(), completedAt: 0, note: '', quoteNote: '', depositPaid: false, paid: false,
  received: 0, refundDue: 0, refunded: 0, log: [c('PLACED', 140000)], quoteItems: [], quoteUntil: 0, quoteNo: 0, cancelReason: '', cancelledBy: '', ...o })
const log0 = [{ ...c('PLACED', 140000), at: 1 }]
let n = 0
/** Đặt sẵn một đơn ở trạng thái cần thử, trả về đường dẫn */
const at = async (o = {}) => { const p = `orders/DH${++n}`; await put(p, order({ log: log0, ...o })); return p }
/** Thao tác hợp lệ: thêm một dòng sổ và đổi các trường kèm theo */
const step = (uid, p, entry, d = {}, log = log0) => update(uid, p, { ...d, log: [...log, entry] })

for (const [u, role] of [[C, 'CUSTOMER'], [X, 'CUSTOMER'], [S, 'STAFF'], [A, 'ADMIN']]) await put(`users/${u}`, { name: u, email: '', phone: '', role })
await put('users/bichan', { name: 'b', role: 'CUSTOMER', blocked: true })
await put('products/bento', { name: 'Bento', price: 120000, categoryId: 'pizza', sized: false, available: true, status: 'SELLING' })
await put('products/kem', { name: 'Kem', price: 320000, categoryId: 'kem', sized: true, available: true, status: 'SELLING' })
await put('products/het', { name: 'Hết', price: 120000, categoryId: 'pizza', sized: false, available: false, status: 'SOLD_OUT' })
await put('products/nhap', { name: 'Nháp', categoryId: 'pizza', sized: false, price: 1, available: false, status: 'DRAFT' })
await put('productPrivate/bento', { cost: 50000, note: '', history: [{ at: 1, field: 'giá' }] })

// ---------- Đặt đơn
await yes('khách đặt đơn', create(C, 'orders/DH9001', order()))
await yes('đơn từ app cũ, chưa có sổ ghi', (() => { const o = order(); for (const k of ['log', 'received', 'refundDue', 'refunded', 'quoteItems', 'quoteUntil', 'quoteNo']) delete o[k]; return create(C, 'orders/DH9002', o) })())
await yes('đơn 6 dòng món', create(C, 'orders/DH9003', order({ lines: Array(6).fill(line()), subtotal: 720000, shippingFee: 0, total: 720000 })))
await no('mua ngay bánh kem, bỏ qua trao đổi', create(C, 'orders/DH9004', order({ lines: [line({ productId: 'kem', sizeIndex: 2, addonIds: ['candle'], unitPrice: 450000 })], subtotal: 450000, total: 470000 })))
await yes('yêu cầu đặt riêng', create(C, 'orders/DH9005', order({ isCustom: true, lines: [], subtotal: 0, shippingFee: 0, total: 0 })))
const full = line({ addonIds: ['candle', 'card'], unitPrice: 145000 })
await yes('6 dòng món, dòng nào cũng kèm nến và thiệp', create(C, 'orders/DH9031', order({ lines: Array(6).fill(full), subtotal: 870000, shippingFee: 0, total: 870000 })))
await no('7 dòng món', create(C, 'orders/DH9032', order({ lines: Array(7).fill(line()), subtotal: 840000, shippingFee: 0, total: 840000 })))
await no('một phụ kiện ghi hai lần', create(C, 'orders/DH9033', order({ lines: [line({ addonIds: ['candle', 'candle'], unitPrice: 140000 })], subtotal: 140000, total: 160000 })))
await no('phụ kiện lạ', create(C, 'orders/DH9034', order({ lines: [line({ addonIds: ['vang'] })] })))
await no('số lượng lẻ', create(C, 'orders/DH9035', order({ lines: [line({ quantity: 0 })], subtotal: 0, total: 20000 })))
await no('đơn không có món', create(C, 'orders/DH9036', order({ lines: [], subtotal: 0, total: 20000 })))
await no('dòng thứ 6 sai giá', create(C, 'orders/DH9037', order({ lines: [...Array(5).fill(line()), line({ unitPrice: 1 })], subtotal: 600001, shippingFee: 0, total: 600001 })))
await no('đặt hộ người khác', create(X, 'orders/DH9006', order()))
await no('sửa giá món', create(C, 'orders/DH9007', order({ lines: [line({ unitPrice: 1000 })], subtotal: 1000, total: 21000 })))
await no('món tạm hết', create(C, 'orders/DH9008', order({ lines: [line({ productId: 'het' })] })))
await no('tự ghi đã trả tiền khi đặt', create(C, 'orders/DH9009', order({ received: 140000 })))
await no('đặt đơn đã nhận sẵn', create(C, 'orders/DH9010', order({ status: 'CONFIRMED' })))
await no('giả dòng tiệm nhận tiền lúc đặt', create(C, 'orders/DH9011', order({ log: [s('MONEY_IN', 140000)] })))
const ask = (o = {}) => order({ brief: { occasion: 'Sinh nhật', people: '6–8 người', allergy: 'Không có', contact: 'APP', story: '' }, lines: [line({ productId: 'kem', sizeIndex: 1, unitPrice: 0 })],
  payment: 'DEPOSIT', subtotal: 0, shippingFee: 0, total: 0, talk: 0, proposal: {}, ...o })
await yes('gửi yêu cầu bánh kem', create(C, 'orders/DH9020', ask()))
await no('yêu cầu chưa có giá mà tự ghi giảm giá', create(C, 'orders/DH9021', ask({ discount: 30000 })))
await yes('yêu cầu 6 dòng bánh kem', create(C, 'orders/DH9022', ask({ lines: Array(6).fill(line({ productId: 'kem', sizeIndex: 1, addonIds: ['card', 'candle'], unitPrice: 0 })) })))
await no('yêu cầu bánh kem tự ghi giá', create(C, 'orders/DH9023', ask({ lines: [line({ productId: 'kem', sizeIndex: 1, unitPrice: 380000 })] })))
await no('yêu cầu tự ghi đã trao đổi', create(C, 'orders/DH9023', ask({ talk: 2 })))
await no('yêu cầu tự ghi giá', create(C, 'orders/DH9024', ask({ total: 1000, subtotal: 1000 })))
await no('yêu cầu đòi giảm quá trần', create(C, 'orders/DH9025', ask({ discount: 400000 })))
await no('yêu cầu kèm sẵn đề nghị', create(C, 'orders/DH9026', ask({ proposal: { total: 1 } })))
await no('khách bị chặn', create('bichan', 'orders/DH9012', order({ userId: 'bichan', log: [{ ...c('PLACED'), uid: 'bichan' }] })))

// ---------- Đọc
const r1 = await at()
await yes('khách đọc đơn mình', get(C, r1)); await yes('nhân viên đọc đơn', get(S, r1))
await no('người lạ đọc đơn', get(X, r1)); await no('chưa đăng nhập đọc đơn', get(null, r1))

// ---------- Tiệm làm từng bước
await yes('nhận đơn trả sau', step(S, await at(), s('CONFIRMED', 140000), { status: 'CONFIRMED' }))
await yes('nhận đơn cần cọc', step(S, await at({ payment: 'DEPOSIT' }), s('CONFIRMED', 140000), { status: 'AWAITING_DEPOSIT' }))
await yes('nhận đơn cũ chưa có sổ', (async () => { const p = `orders/DH${++n}`, o = order(); for (const k of ['log', 'received', 'refundDue', 'refunded', 'quoteItems', 'quoteUntil', 'quoteNo']) delete o[k]; await put(p, o); return update(S, p, { status: 'CONFIRMED', log: [s('CONFIRMED', 140000)] }) })())
await yes('bắt đầu làm', step(S, await at({ status: 'CONFIRMED' }), s('STARTED'), { status: 'IN_PROGRESS' }))
await yes('làm xong', step(S, await at({ status: 'IN_PROGRESS' }), s('READY'), { status: 'READY' }))
await yes('đi giao', step(S, await at({ status: 'READY' }), s('DELIVERING'), { status: 'DELIVERING' }))
await yes('giao chưa được', step(S, await at({ status: 'DELIVERING' }), s('DELIVERY_FAILED'), { status: 'READY' }))
await yes('ghi thu tiền', step(S, await at({ status: 'DELIVERING' }), s('MONEY_IN', 140000), { received: 140000, depositPaid: true, paid: true }))
await yes('thu cọc thì chốt đơn', step(S, await at({ status: 'AWAITING_DEPOSIT', payment: 'DEPOSIT' }), s('MONEY_IN', 42000), { received: 42000, depositPaid: true, status: 'CONFIRMED' }))
await yes('thu thừa thành khoản phải hoàn', step(S, await at({ status: 'READY' }), s('MONEY_IN', 150000), { received: 150000, refundDue: 10000, depositPaid: true, paid: true }))
await yes('hoàn tất khi đủ tiền', step(S, await at({ status: 'DELIVERING', received: 140000 }), s('DONE'), { status: 'DONE', completedAt: now() }))
await yes('gửi phiếu chốt', step(S, await at({ isCustom: true, talk: 2, total: 0, subtotal: 0, shippingFee: 0 }), s('QUOTE_SENT', 520000), { status: 'QUOTED', subtotal: 500000, shippingFee: 20000, total: 520000, quoteItems: [{ label: 'Bánh', amount: 500000 }], quoteUntil: now() + 1e7, quoteNo: 1, quoteNote: 'x' }))
await yes('chưa thấy tiền', step(S, await at({ status: 'AWAITING_DEPOSIT' }), s('TRANSFER_NOT_FOUND')))
await yes('nhắn khách', step(S, await at(), s('MESSAGE')))
await yes('tiệm từ chối đơn', step(S, await at(), s('CANCELLED'), { status: 'CANCELLED', cancelReason: 'Kín lịch rồi', cancelledBy: 'shop' }))
await yes('nhân viên hủy, hoàn đủ', step(S, await at({ status: 'CONFIRMED', received: 42000 }), s('CANCELLED', 42000), { status: 'CANCELLED', cancelReason: 'Kín lịch rồi', cancelledBy: 'shop', refundDue: 42000 }))
await yes('trả lời khiếu nại', step(S, await at({ status: 'DONE', received: 140000 }), s('ISSUE_RESOLVED')))
await yes('quản trị hoàn tiền', step(A, await at({ status: 'CANCELLED', received: 42000, refundDue: 42000 }), ad('REFUND_OUT', 42000), { refunded: 42000 }))
await yes('quản trị sửa khoản ghi nhầm', step(A, await at({ status: 'READY', received: 140000, depositPaid: true, paid: true }), ad('MONEY_FIX', -40000), { received: 100000, paid: false }))

await no('hoàn tất khi chưa thu đủ', step(S, await at({ status: 'DELIVERING', received: 100000 }), s('DONE'), { status: 'DONE' }))
await no('đổi tiền không có dòng ghi', update(S, await at({ status: 'READY' }), { received: 140000 }))
await no('ghi tiền lệch số trong dòng', step(S, await at({ status: 'READY' }), s('MONEY_IN', 40000), { received: 140000 }))
await no('ghi thu mà không cộng tiền', step(S, await at({ status: 'READY' }), s('MONEY_IN', 40000)))
await no('lén đổi tiền trong lời nhắn', step(S, await at({ status: 'READY' }), s('MESSAGE'), { received: 140000 }))
await no('lén tăng khoản phải hoàn trong lời nhắn', step(S, await at({ status: 'READY', received: 140000 }), s('MESSAGE'), { refundDue: 140000 }))
await no('đặt cờ đã trả trong lời nhắn', step(S, await at({ status: 'READY' }), s('MESSAGE'), { paid: true }))
await no('đổi ngày hoàn thành trong lời nhắn', step(S, await at({ status: 'DONE', received: 140000 }), s('MESSAGE'), { completedAt: 5 }))
await no('đổi lý do hủy trong lời nhắn', step(S, await at({ status: 'CANCELLED', cancelledBy: 'customer', cancelReason: 'Đổi ý' }), s('MESSAGE'), { cancelReason: 'Khách bom hàng' }))
await no('nhân viên hoàn tiền', step(S, await at({ status: 'CANCELLED', received: 42000, refundDue: 42000 }), s('REFUND_OUT', 42000), { refunded: 42000 }))
await no('nhân viên sửa khoản đã ghi', step(S, await at({ status: 'READY', received: 140000 }), s('MONEY_FIX', -40000), { received: 100000 }))
await no('nhân viên hủy mà giữ tiền', step(S, await at({ status: 'CONFIRMED', received: 42000 }), s('CANCELLED'), { status: 'CANCELLED', cancelReason: 'Kín lịch rồi', cancelledBy: 'shop' }))
await no('nhân viên hứa hoàn tiền khi trả khiếu nại', step(S, await at({ status: 'DONE', received: 140000 }), s('ISSUE_RESOLVED', 50000), { refundDue: 50000 }))
await no('hoàn quá số phải hoàn', step(A, await at({ status: 'CANCELLED', received: 42000, refundDue: 42000 }), ad('REFUND_OUT', 50000), { refunded: 50000 }))
await no('quản trị xoá dòng sổ', update(A, await at({ log: [...log0, s('MESSAGE')] }), { log: log0 }))
await no('quản trị sửa dòng cũ', update(A, await at(), { log: [{ ...log0[0], amount: 1 }, ad('MESSAGE')] }))
await no('ghi hai dòng một lúc', update(S, await at(), { log: [...log0, s('MESSAGE'), s('MESSAGE')] }))
await no('ghi lùi giờ', step(S, await at(), s('MESSAGE', 0, { at: now() - 3600000 })))
await no('nhân viên mạo tên quản trị', step(S, await at(), ad('MESSAGE')))
await no('tiệm mạo lời khách', step(S, await at({ isCustom: true, status: 'QUOTED', quoteUntil: now() + 1e7 }), c('QUOTE_ACCEPTED', 140000), { status: 'AWAITING_DEPOSIT' }))
await no('đổi giá đơn đã nhận', step(S, await at({ status: 'CONFIRMED' }), s('MESSAGE'), { total: 200000 }))
await no('phiếu chốt lại đơn đã chốt', step(S, await at({ isCustom: true, status: 'CONFIRMED' }), s('QUOTE_SENT', 300000), { status: 'QUOTED', subtotal: 280000, total: 300000 }))
await no('nhảy bước', step(S, await at(), s('READY'), { status: 'READY' }))
await no('nhận đơn riêng khi chưa phiếu chốt', step(S, await at({ isCustom: true, total: 0 }), s('CONFIRMED'), { status: 'CONFIRMED' }))
await no('làm bánh khi chưa có cọc', step(S, await at({ status: 'AWAITING_DEPOSIT', payment: 'DEPOSIT' }), s('STARTED'), { status: 'IN_PROGRESS' }))
await no('nhận đơn cần cọc mà bỏ qua cọc', step(S, await at({ payment: 'DEPOSIT' }), s('CONFIRMED', 140000), { status: 'CONFIRMED' }))
await no('chốt đơn khi cọc còn thiếu', step(S, await at({ status: 'AWAITING_DEPOSIT', payment: 'DEPOSIT' }), s('MONEY_IN', 1000), { received: 1000, depositPaid: true, status: 'CONFIRMED' }))
await no('đổi chủ đơn', step(A, await at(), ad('MESSAGE'), { userId: X }))
await no('xoá đơn thật', remove(A, await at()))

// ---------- Khách
const q = { isCustom: true, status: 'QUOTED', quoteUntil: now() + 1e7, quoteNo: 1 }
await yes('đồng ý phiếu chốt', step(C, await at(q), c('QUOTE_ACCEPTED', 140000), { status: 'AWAITING_DEPOSIT' }))
await yes('đề nghị sửa giá', step(C, await at(q), c('QUOTE_CHANGE'), { status: 'WAITING' }))
await yes('từ chối phiếu chốt', step(C, await at(q), c('QUOTE_DECLINED'), { status: 'CANCELLED', cancelReason: 'Đắt quá', cancelledBy: 'customer' }))
await yes('báo đã chuyển', step(C, await at({ status: 'AWAITING_DEPOSIT' }), c('TRANSFER_REPORTED', 42000)))
await yes('hủy khi chưa làm, được hoàn đủ', step(C, await at({ status: 'CONFIRMED', received: 42000 }), c('CANCELLED', 42000), { status: 'CANCELLED', cancelReason: 'Đổi ý', cancelledBy: 'customer', refundDue: 42000 }))
await yes('xin hủy khi đang làm', step(C, await at({ status: 'IN_PROGRESS' }), c('CANCEL_REQUEST')))
await yes('xác nhận nhận bánh', step(C, await at({ status: 'DONE', received: 140000, completedAt: now() }), c('RECEIVED_OK')))
await yes('khiếu nại', step(C, await at({ status: 'DONE', received: 140000, completedAt: now() }), c('ISSUE')))
await yes('xác nhận nhận tiền hoàn', step(C, await at({ status: 'CANCELLED', received: 42000, refundDue: 42000, refunded: 42000 }), c('REFUND_SEEN', 42000)))
await yes('nhắn tiệm', step(C, await at(), c('MESSAGE')))
await no('khách tự ghi tiệm nhận tiền', step(C, await at({ status: 'AWAITING_DEPOSIT' }), c('MONEY_IN', 42000), { received: 42000 }))
await no('khách mạo dòng của tiệm', step(C, await at({ status: 'AWAITING_DEPOSIT' }), e('MONEY_IN', 'shop', C, 42000), { received: 42000, status: 'CONFIRMED' }))
await no('đồng ý phiếu chốt hết hạn', step(C, await at({ ...q, quoteUntil: now() - 1000 }), c('QUOTE_ACCEPTED', 140000), { status: 'AWAITING_DEPOSIT' }))
await no('đồng ý rồi tự hạ giá', step(C, await at(q), c('QUOTE_ACCEPTED', 140000), { status: 'AWAITING_DEPOSIT', total: 1000 }))
await no('tự hủy khi đang làm', step(C, await at({ status: 'IN_PROGRESS' }), c('CANCELLED'), { status: 'CANCELLED', cancelReason: 'Đổi ý', cancelledBy: 'customer' }))
await no('hủy rồi đòi hoàn nhiều hơn đã trả', step(C, await at({ status: 'CONFIRMED', received: 42000 }), c('CANCELLED', 140000), { status: 'CANCELLED', cancelReason: 'Đổi ý', cancelledBy: 'customer', refundDue: 140000 }))
await no('khách đổi trạng thái không ghi sổ', update(C, await at(q), { status: 'IN_PROGRESS' }))
await no('khách nhận bánh khi chưa giao', step(C, await at({ status: 'READY' }), c('RECEIVED_OK')))
await no('người lạ nhắn vào đơn', step(X, await at(), e('MESSAGE', 'customer', X)))
await no('khách sửa lời nhắn cũ', update(C, await at(), { log: [{ ...log0[0], text: 'khác' }, c('MESSAGE')] }))

// ---------- Trao đổi, phiếu chốt, đổi phiếu
const deal = { cake: 'Bánh 20cm vani', cakeText: 'Mừng thọ', avoid: '' }, soon = now() + 9e7
const W = { ...ask(), log: log0 }, quote = { status: 'QUOTED', subtotal: 500000, shippingFee: 20000, total: 520000, quoteItems: [{ label: 'Bánh', amount: 500000 }], quoteUntil: now() + 1e7, quoteNo: 1, quoteNote: 'x', deal, receiveAt: soon, address: 'số 5' }
await yes('tiệm nhắn trước', step(S, await at(W), s('MESSAGE'), { talk: 1 }))
await yes('tiệm ghi lại cuộc gọi', step(S, await at(W), s('TALK_NOTE'), { talk: 1 }))
await yes('khách đáp lại', step(C, await at({ ...W, talk: 1 }), c('MESSAGE'), { talk: 2 }))
await yes('khách xác nhận nội dung', step(C, await at({ ...W, talk: 1 }), c('TALK_OK'), { talk: 2 }))
await yes('gửi phiếu sau khi trao đổi', step(S, await at({ ...W, talk: 2 }), s('QUOTE_SENT', 520000), quote))
await yes('phiếu trừ khoản giảm đã hứa', step(S, await at({ ...W, talk: 2, discount: 30000 }), s('QUOTE_SENT', 490000), { ...quote, total: 490000 }))
await no('gửi phiếu khi chưa trao đổi', step(S, await at(W), s('QUOTE_SENT', 520000), quote))
await no('gửi phiếu khi khách chưa đáp', step(S, await at({ ...W, talk: 1 }), s('QUOTE_SENT', 520000), quote))
await no('phiếu quên giảm giá đã hứa', step(S, await at({ ...W, talk: 2, discount: 30000 }), s('QUOTE_SENT', 520000), quote))
await no('tiệm tự ghi khách đã đáp', step(S, await at(W), s('MESSAGE'), { talk: 2 }))
await no('tiệm xác nhận thay khách', step(S, await at({ ...W, talk: 1 }), s('TALK_OK'), { talk: 2 }))
await no('khách xác nhận khi tiệm chưa ghi gì', step(C, await at(W), c('TALK_OK')))
await no('nhận thẳng yêu cầu bánh kem', step(S, await at({ ...W, talk: 2 }), s('CONFIRMED'), { status: 'CONFIRMED' }))
const D1 = { ...W, ...quote, status: 'CONFIRMED', talk: 2, received: 156000, depositPaid: true }
const prop = { no: 2, deal: { ...deal, cake: 'Bánh 24cm' }, receiveAt: soon + 36e5, address: 'số 7', items: [{ label: 'Bánh', amount: 600000 }], subtotal: 600000, shippingFee: 20000, total: 620000, note: 'to hơn' }
const took = { deal: prop.deal, receiveAt: prop.receiveAt, address: prop.address, quoteItems: prop.items, subtotal: 600000, shippingFee: 20000, total: 620000, quoteNote: 'to hơn', quoteNo: 2, proposal: {}, refundDue: 0 }
await yes('đề nghị đổi phiếu', step(S, await at(D1), s('CHANGE_SENT', 620000), { proposal: prop }))
await yes('rút đề nghị', step(S, await at({ ...D1, proposal: prop }), s('CHANGE_WITHDRAWN'), { proposal: {} }))
await yes('khách giữ phiếu cũ', step(C, await at({ ...D1, proposal: prop }), c('CHANGE_REJECTED'), { proposal: {} }))
await yes('khách đồng ý, cọc thành thiếu', step(C, await at({ ...D1, proposal: prop }), c('CHANGE_ACCEPTED', 620000), { ...took, status: 'AWAITING_DEPOSIT' }))
await yes('khách đồng ý khi đang làm', step(C, await at({ ...D1, status: 'IN_PROGRESS', proposal: prop }), c('CHANGE_ACCEPTED', 620000), took))
await yes('hủy khi đang có đề nghị', step(C, await at({ ...D1, proposal: prop }), c('CANCELLED', 156000), { status: 'CANCELLED', cancelReason: 'Đổi ý', cancelledBy: 'customer', refundDue: 156000, proposal: {} }))
await no('tiệm tự đổi phiếu đã chốt', step(S, await at(D1), s('CHANGE_SENT', 620000), { total: 620000, subtotal: 600000 }))
await no('tiệm đồng ý thay khách', step(S, await at({ ...D1, proposal: prop }), s('CHANGE_ACCEPTED', 620000), { ...took, status: 'AWAITING_DEPOSIT' }))
await no('khách đồng ý rồi hạ giá', step(C, await at({ ...D1, proposal: prop }), c('CHANGE_ACCEPTED', 620000), { ...took, total: 100000, status: 'CONFIRMED' }))
await no('khách đồng ý mà lờ khoản cọc thiếu', step(C, await at({ ...D1, proposal: prop }), c('CHANGE_ACCEPTED', 620000), took))
await no('khách tự bịa đề nghị', step(C, await at(D1), c('CHANGE_ACCEPTED', 620000), took))
await no('khách sửa đề nghị của tiệm', step(C, await at({ ...D1, proposal: prop }), c('MESSAGE'), { proposal: { ...prop, total: 1 } }))
await no('làm tiếp khi chưa có trả lời', step(S, await at({ ...D1, proposal: prop }), s('STARTED'), { status: 'IN_PROGRESS' }))

// ---------- Liên hệ và tin ngân hàng
const say = (side, uid, more = {}) => ({ at: now(), side, uid, name: uid, text: 'xin chào', invite: false, ...more })
const talk = (m, more = {}) => ({ name: 'Lan', phone: '09', open: true, aiPart: '', updatedAt: m[m.length - 1].at, messages: m, ...more })
const m1 = say('customer', C), chat = async (id, uid = C, more = {}) => { const m = { ...m1, at: 1 }; await put(`contacts/${id}`, talk([{ ...m, uid }], more)); return m }
const opened = (uid, o = {}) => ({ userId: C, customerName: 'Khách', customerPhone: '', isCustom: false, lines: [line({ productId: 'kem', unitPrice: 0 })], brief: { occasion: '', people: '', allergy: '', contact: 'APP', story: '' }, talk: 2, proposal: {}, status: 'WAITING',
  subtotal: 0, shippingFee: 0, discount: 0, total: 0, received: 0, refundDue: 0, refunded: 0, paid: false, depositPaid: false, quoteNo: 0, quoteItems: [], delivery: 'PICKUP', address: '', payment: 'DEPOSIT', receiveAt: 1, createdAt: 1, note: '',
  log: [{ at: Date.now(), type: 'SHOP_OPENED', by: 'shop', uid, name: 'Tiệm', text: '', amount: 0, method: '', ref: '' }], ...o })
await no('tiệm lập đơn cho người chưa từng nhắn', create(S, 'orders/DH8001', opened(S)))
await chat(C)
await yes('nhân viên lập đơn từ cuộc nhắn', create(S, 'orders/DH8002', opened(S)))
await no('tiệm lập đơn có sẵn giá', create(S, 'orders/DH8003', opened(S, { total: 500000, subtotal: 500000 })))
await no('tiệm lập đơn coi như khách đã đồng ý', create(S, 'orders/DH8004', opened(S, { status: 'CONFIRMED' })))
await no('khách giả làm tiệm lập đơn', create(C, 'orders/DH8005', opened(C)))
await remove('owner', `contacts/${C}`)
await yes('khách mở cuộc liên hệ', create(C, 'contacts/khach', talk([m1])))
await yes('khách nhắn thêm', update(C, 'contacts/khach', (() => { const m = say('customer', C); return { updatedAt: m.at, messages: [m1, m] } })()))
const m0 = await chat('khach')
await yes('nhân viên trả lời', update(S, 'contacts/khach', (() => { const m = say('shop', S, { invite: true }); return { updatedAt: m.at, messages: [m0, m] } })()))
await chat('khach'); await yes('tiệm khép cuộc', update(S, 'contacts/khach', { open: false })); await yes('khách đọc cuộc của mình', get(C, 'contacts/khach'))
await no('người lạ đọc cuộc của khách', get(X, 'contacts/khach')); await no('mở cuộc thay người khác', create(X, 'contacts/moi', talk([say('customer', X)])))
await no('khách giả lời tiệm', update(C, 'contacts/khach', (() => { const m = say('shop', C); return { open: true, updatedAt: m.at, messages: [m0, m] } })()))
await no('nhân viên giả lời khách', update(S, 'contacts/khach', (() => { const m = say('customer', S); return { open: true, updatedAt: m.at, messages: [m0, m] } })()))
await no('nhân viên sửa lời khách', update(S, 'contacts/khach', (() => { const m = say('shop', S); return { open: true, updatedAt: m.at, messages: [{ ...m0, text: 'khác' }, m] } })()))
await no('nhân viên xoá cuộc', remove(S, 'contacts/khach')); await no('khách xoá riêng cuộc nhắn', remove(C, 'contacts/khach'))
await put('users/tamnghi', { name: 't', role: 'CUSTOMER' }); await chat('tamnghi', 'tamnghi'); await put('promos/tamnghi', { birthday: '' })
await yes('khách xoá tài khoản cùng cuộc nhắn', commit('tamnghi', { delete: name('promos/tamnghi') }, { delete: name('contacts/tamnghi') }, { delete: name('users/tamnghi') }))
const LAN = 'H5MO6ClrVcg4FbieSwoF4cc1wkm1', D = 'an-dungthu', dm = (more = {}) => ({ ...say('shop', S), uid: D, ...more })
{ const m = await chat(LAN, LAN)
  await yes('dùng thử đọc cuộc của khách thử', get(D, `contacts/${LAN}`)); await no('dùng thử đọc cuộc khách khác', get(D, 'contacts/khach'))
  await no('tài khoản thường đọc cuộc của khách thử', get(X, `contacts/${LAN}`))
  await yes('dùng thử trả lời khách thử', update(D, `contacts/${LAN}`, (() => { const r = dm(); return { open: true, updatedAt: r.at, messages: [{ ...m, uid: LAN }, r] } })()))
  await yes('dùng thử khép cuộc', update(D, `contacts/${LAN}`, { open: false }))
  await no('dùng thử trả lời khách khác', update(D, 'contacts/khach', (() => { const r = dm(); return { open: true, updatedAt: r.at, messages: [m0, r] } })()))
  await put('orders/DH9301', order({ userId: LAN, log: log0 })); await put('orders/DH9302', order({ log: log0 }))
  const dl = (type, amount = 0) => ({ ...c(type, amount), uid: LAN })
  await yes('dùng thử đóng vai khách thử nhắn trong đơn', update(D, 'orders/DH9301', { log: [...log0, dl('MESSAGE')] }))
  await no('dùng thử giả làm khách khác', update(D, 'orders/DH9302', { log: [...log0, c('MESSAGE')] })); await no('tài khoản thường giả làm khách thử', update(X, 'orders/DH9301', { log: [...log0, dl('MESSAGE'), dl('MESSAGE')] }))
  await yes('khách thử đặt bánh có sẵn', create(D, 'orders/DH9303', order({ userId: LAN, log: [dl('PLACED', 140000)] }))); await no('dùng thử đặt đơn cho khách khác', create(D, 'orders/DH9304', order()))
  await no('dùng thử xoá cuộc nhắn', remove(D, `contacts/${LAN}`)); await no('dùng thử tạo hồ sơ khách thử', create(D, `users/${LAN}`, { role: 'CUSTOMER' }))
  await yes('dùng thử đọc đơn khách thử', get(D, 'orders/DH9301')); await no('dùng thử đọc đơn khách khác', get(D, 'orders/DH9302'))
  await no('dùng thử đọc hồ sơ khách', get(D, 'users/khach')); await no('dùng thử sửa món', update(D, 'products/bento', { price: 1 })) }
await no('khách bị chặn nhắn tiệm', create('bichan', 'contacts/bichan', talk([say('customer', 'bichan')])))
await put('bankTx/1', { amount: 1, state: 'UNMATCHED' })
await yes('chủ tiệm đọc tiền ngân hàng', get(A, 'bankTx/1')); await no('nhân viên đọc tiền ngân hàng', get(S, 'bankTx/1')); await no('khách đọc tiền ngân hàng', get(C, 'bankTx/1'))
await no('chủ tiệm tự sửa tin ngân hàng', update(A, 'bankTx/1', { amount: 9 })); await no('tự tạo tin ngân hàng', create(A, 'bankTx/2', { amount: 9 }))

// ---------- Tài khoản và thực đơn
await yes('bật nhắc dịp', update(C, 'users/khach', { remindOk: true }))
await yes('tạo hồ sơ kèm đồng ý điều khoản', create('moi', 'users/moi', { name: 'm', email: '', phone: '', role: 'CUSTOMER', isGuest: false, createdAt: now(), termsVersion: '25/12/2026', termsAt: now() }))
await no('tự lên quản trị', update(C, 'users/khach', { role: 'ADMIN' }))
await no('tạo hồ sơ quản trị', create('moi2', 'users/moi2', { name: 'm', role: 'ADMIN' }))
await no('khách bị chặn tự bỏ chặn', update('bichan', 'users/bichan', { blocked: false }))
await yes('ai cũng xem thực đơn', get(null, 'products/bento'))
await yes('quản trị xem giá vốn', get(A, 'productPrivate/bento'))
await no('khách xem giá vốn', get(C, 'productPrivate/bento')); await no('nhân viên xem giá vốn', get(S, 'productPrivate/bento'))
await yes('quản trị sửa giá vốn kèm lịch sử', update(A, 'productPrivate/bento', { cost: 60000, history: [{ at: 1, field: 'giá' }, { at: 2, field: 'giá vốn' }] }))
await yes('sửa ghi chú, không đụng lịch sử', update(A, 'productPrivate/bento', { note: 'x' }))
await no('xoá lịch sử sửa giá', update(A, 'productPrivate/bento', { history: [] }))
await no('nhân viên sửa giá bán', update(S, 'products/bento', { price: 1 }))
await no('xoá món đã bán', remove(A, 'products/bento')); await yes('xoá bản nháp', remove(A, 'products/nhap'))

// ---------- Lỗ hổng đã vá 29/12/2026
await no('khách bị chặn xoá hồ sơ để hết chặn', remove('bichan', 'users/bichan'))
await yes('ghi đúng email đăng nhập, khác chữ hoa', update(C, 'users/khach', { email: 'Lan@Gmail.com' }))
await no('ghi email người khác vào hồ sơ', update(C, 'users/khach', { email: 'chutiem@gmail.com' }))
await no('lập hồ sơ bằng email người khác', create('moi3', 'users/moi3', { name: 'm', email: 'chutiem@gmail.com', role: 'CUSTOMER' }))
await yes('hồ sơ có sẵn email cũ vẫn sửa được số điện thoại', (await put('users/cu', { name: 'c', email: 'cu@x.vn', role: 'CUSTOMER' }), update('cu', 'users/cu', { phone: '09' })))
const long = Array.from({ length: 150 }, (_, i) => ({ ...log0[0], at: i + 1 })), full150 = { log: long }
await no('khách lấp đầy sổ ghi', step(C, await at(full150), c('MESSAGE'), {}, long)); await yes('tiệm vẫn ghi tiếp được', step(S, await at(full150), s('MESSAGE'), {}, long))
await no('lời nhắn dài quá', step(C, await at(), c('MESSAGE', 0, { text: 'x'.repeat(1001) })))
await no('đặt mã đơn lạ', create(C, 'orders/xyz', order())); await no('khách tạo đơn thử nghiệm', create(C, 'orders/TN900', order()))
await no('khách gắn cờ thử nghiệm', create(C, 'orders/DH7001', order({ isTest: true }))); await no('hẹn nhận trong quá khứ', create(C, 'orders/DH7002', order({ receiveAt: now() - 9e6 })))
await no('hẹn nhận sau hai năm', create(C, 'orders/DH7003', order({ receiveAt: now() + 6e10 }))); await no('ghi chú quá dài', create(C, 'orders/DH7004', order({ note: 'x'.repeat(1501) })))
await no('đồng ý phiếu đã qua giờ nhận', step(C, await at({ ...q, receiveAt: now() - 1000 }), c('QUOTE_ACCEPTED', 140000), { status: 'AWAITING_DEPOSIT' }))
const rv = (o = {}) => ({ userId: C, name: 'Lan', stars: 5, comment: 'ngon', productIds: ['bento'], createdAt: now(), hidden: false, ...o })
const done = async (o = {}) => (await at({ status: 'DONE', ...o })).split('/')[1]
await yes('đánh giá món đã mua', create(C, `reviews/${await done()}`, rv())); await no('đánh giá món không mua', create(C, `reviews/${await done()}`, rv({ productIds: ['bento', 'kem'] })))
await yes('đánh giá đơn 6 món', create(C, `reviews/${await done({ lines: [...Array(5).fill(line()), line({ productId: 'kem' })] })}`, rv({ productIds: ['bento', 'kem'] })))
await yes('đánh giá bánh đặt riêng, không có món trong thực đơn', create(C, `reviews/${await done({ isCustom: true, lines: [] })}`, rv({ productIds: [] })))
await no('đánh giá đơn chưa giao', create(C, `reviews/${(await at()).split('/')[1]}`, rv())); await no('đánh giá hộ', create(X, `reviews/${await done()}`, rv({ userId: X })))
const mine = (await at()).split('/')[1], ref = (o = {}) => ({ referrerCode: 'NBCHUTIE', friendName: 'Lan', orderId: mine, ...o })
await no('nhận giới thiệu khi chưa có đơn', create(C, 'referralCredits/khach', ref({ orderId: 'DH99999' }))); await no('nhận giới thiệu bằng đơn người khác', create(X, 'referralCredits/nguoila', ref()))
await no('tự giới thiệu mình', create(X, 'referralCredits/nguoila', ref({ referrerCode: 'NBNGUOIL', orderId: (await at({ userId: X })).split('/')[1] })))
await yes('bạn mới có đơn đầu', create(C, 'referralCredits/khach', ref())); await yes('người giới thiệu xem được', get(A, 'referralCredits/khach')); await no('người ngoài xem ai giới thiệu ai', get(X, 'referralCredits/khach'))

// App hỏi cả danh sách theo mã giới thiệu, luật cho truy vấn khắt khe hơn đọc một bản ghi
const credits = (uid, code) => call(uid, 'POST', `${ROOT}:runQuery`, { structuredQuery: { from: [{ collectionId: 'referralCredits' }], where: { fieldFilter: { field: { fieldPath: 'referrerCode' }, op: 'EQUAL', value: enc(code) } } } })
await yes('người giới thiệu xem danh sách lượt của mình', credits(A, 'NBCHUTIE')); await no('xem danh sách lượt của người khác', credits(X, 'NBCHUTIE'))
await yes('ghi máy nhận thông báo', create(C, 'pushTokens/may1', { uid: C, staff: false, at: now() })); await yes('máy đổi người đăng nhập', update(S, 'pushTokens/may1', { uid: S, staff: true, at: now() }))
await no('khách nhận thông báo của tiệm', create(C, 'pushTokens/may2', { uid: C, staff: true, at: now() })); await no('nhận thông báo của người khác', create(X, 'pushTokens/may3', { uid: C, staff: false, at: now() }))
await no('đọc danh sách máy', get(A, 'pushTokens/may1')); await no('gỡ máy của người khác', remove(C, 'pushTokens/may1')); await yes('đăng xuất thì gỡ máy', remove(S, 'pushTokens/may1'))
console.log(`${pass} đạt, ${bad.length} sai`); bad.forEach(b => console.log(' - ' + b))
process.exit(bad.length ? 1 : 0)
