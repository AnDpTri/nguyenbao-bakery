/**
 * Nhận tin tiền về từ SePay và ghi vào đúng đơn trong Firestore.
 *
 *   Ngân hàng ──▶ SePay ──webhook có chữ ký──▶ Worker ──tài khoản dịch vụ──▶ Firestore
 *
 * POST /bank/webhook   SePay gọi. Sai chữ ký hoặc quá 5 phút thì bỏ.
 * GET  /bank/status    chủ tiệm bấm "Kiểm tra kết nối"
 * POST /bank/assign    chủ tiệm gắn một khoản chưa rõ vào đơn { tx, order } hoặc bỏ qua { tx, ignore: "lý do" }
 *
 * Bí mật: SEPAY_SECRET, FIREBASE_SERVICE_ACCOUNT (nội dung file JSON). BANK_MODE = "test" thì chỉ ghi vào đơn thử nghiệm.
 * Quy tắc cộng tiền phải khớp OrderFlow.RecordMoney trong app.
 */
import { verifyFirebaseToken } from './auth.js';

class Fail extends Error { constructor(status, message) { super(message); this.status = status; } }
const reply = (data, status = 200) => Response.json(data, { status, headers: { 'Cache-Control': 'no-store' } });
const enc = new TextEncoder();
const b64url = (x) => btoa(typeof x === 'string' ? x : String.fromCharCode(...new Uint8Array(x))).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');

// ---------------------------------------------------------------- Firestore REST
const wrap = (v) => v === null || v === undefined ? { nullValue: null } : typeof v === 'string' ? { stringValue: v } : typeof v === 'boolean' ? { booleanValue: v }
  : typeof v === 'number' ? { integerValue: String(v) } : Array.isArray(v) ? { arrayValue: { values: v.map(wrap) } } : { mapValue: { fields: wrapAll(v) } };
const wrapAll = (o) => Object.fromEntries(Object.entries(o).map(([k, v]) => [k, wrap(v)]));
const open = (v) => v === undefined ? undefined : 'integerValue' in v ? Number(v.integerValue) : 'arrayValue' in v ? (v.arrayValue.values || []).map(open)
  : 'mapValue' in v ? openAll(v.mapValue.fields || {}) : 'nullValue' in v ? null : Object.values(v)[0];
const openAll = (f) => Object.fromEntries(Object.entries(f).map(([k, v]) => [k, open(v)]));

let access = { token: '', until: 0, mail: '' };
export async function accessToken(env) {
  let sa;
  try { sa = JSON.parse(env.FIREBASE_SERVICE_ACCOUNT); } catch { throw new Fail(503, 'Khoá tài khoản dịch vụ Firebase chưa đúng định dạng JSON.'); }
  if (access.mail === sa.client_email && Date.now() < access.until) return access.token;
  const now = Math.floor(Date.now() / 1000), aud = 'https://oauth2.googleapis.com/token';
  const body = b64url(JSON.stringify({ alg: 'RS256', typ: 'JWT' })) + '.' + b64url(JSON.stringify({ iss: sa.client_email, scope: 'https://www.googleapis.com/auth/datastore https://www.googleapis.com/auth/firebase.messaging', aud, iat: now, exp: now + 3600 }));
  const der = Uint8Array.from(atob(String(sa.private_key).replace(/-----[^-]+-----|\s/g, '')), (c) => c.charCodeAt(0));
  const key = await crypto.subtle.importKey('pkcs8', der, { name: 'RSASSA-PKCS1-v1_5', hash: 'SHA-256' }, false, ['sign']);
  const jwt = body + '.' + b64url(await crypto.subtle.sign('RSASSA-PKCS1-v1_5', key, enc.encode(body)));
  const res = await fetch(env.GOOGLE_TOKEN_URL || aud, { method: 'POST', body: new URLSearchParams({ grant_type: 'urn:ietf:params:oauth:grant-type:jwt-bearer', assertion: jwt }) });
  if (!res.ok) { console.error('google token', res.status); throw new Fail(503, 'Google từ chối khoá tài khoản dịch vụ.'); }
  const t = await res.json();
  access = { token: t.access_token, until: Date.now() + (t.expires_in - 120) * 1000, mail: sa.client_email };
  return access.token;
}

export function firestore(env) {
  const root = `projects/${env.FIREBASE_PROJECT_ID}/databases/(default)/documents`, base = (env.FIRESTORE_BASE || 'https://firestore.googleapis.com/v1') + '/' + root;
  const call = async (path, init = {}) => fetch(base + path, { ...init, headers: { Authorization: `Bearer ${await accessToken(env)}`, 'Content-Type': 'application/json' } });
  return {
    async get(path) {
      const res = await call('/' + path);
      if (res.status === 404) return null;
      if (!res.ok) { console.error('firestore get', res.status); throw new Fail(502, 'Chưa đọc được dữ liệu đơn.'); }
      const d = await res.json();
      return { raw: d.fields || {}, data: openAll(d.fields || {}), at: d.updateTime };
    },
    /** Mã các tài liệu có [field] bằng [value] */
    async find(from, field, value, limit) {
      const res = await call(':runQuery', { method: 'POST', body: JSON.stringify({ structuredQuery: { from: [{ collectionId: from }], where: { fieldFilter: { field: { fieldPath: field }, op: 'EQUAL', value: wrap(value) } }, select: { fields: [{ fieldPath: '__name__' }] }, limit } }) });
      if (!res.ok) { console.error('firestore find', res.status); throw new Fail(502, 'Chưa đọc được dữ liệu.'); }
      return (await res.json()).filter((x) => x.document).map((x) => decodeURIComponent(x.document.name.split('/').pop()));
    },
    remove: (paths) => call(':commit', { method: 'POST', body: JSON.stringify({ writes: paths.map((p) => ({ delete: `${root}/${p}` })) }) }).then((r) => r.body?.cancel()),
    write: (path, fields, more = {}) => ({ update: { name: `${root}/${path}`, fields }, ...more }),
    /** true khi ghi xong; false khi có bên khác vừa ghi trước, cần đọc lại */
    async commit(writes) {
      const res = await call(':commit', { method: 'POST', body: JSON.stringify({ writes }) });
      if (res.ok) return true;
      const err = (await res.json().catch(() => null))?.error;
      if (['ABORTED', 'FAILED_PRECONDITION', 'ALREADY_EXISTS'].includes(err?.status)) return false;
      console.error('firestore commit', res.status, err?.message);
      throw new Fail(502, 'Chưa ghi được vào dữ liệu đơn.');
    },
  };
}

// ---------------------------------------------------------------- Quy tắc
/** Mã đơn trong nội dung chuyển khoản. Ngân hàng có thể bỏ dấu cách hoặc chèn thêm chữ hai đầu. */
export function orderCodes(text) {
  return [...new Set([...String(text).toUpperCase().matchAll(/NB[^A-Z0-9]{0,3}((?:DH|YC|TN)\d{3,6})(?!\d)/g)].map((m) => m[1]))];
}
const deposit = (total) => Math.round(total * 0.3 / 1000) * 1000;
const over = (o, got) => Math.max(0, got - o.total);

/** Cộng một khoản vào đơn. Trả { fields } để ghi, hoặc { reason } khi phải để người xem. */
export function book(o, tx, { test = false, byHand = false } = {}, now = Date.now()) {
  const log = o.log || [];
  if (test && o.isTest !== true) return { reason: 'Đang ở chế độ thử, chỉ ghi vào đơn thử nghiệm' };
  if (!(o.total > 0) || o.status === 'WAITING' || o.status === 'QUOTED') return { reason: 'Hai bên chưa chốt đơn này' };
  if (log.length >= 200) return { reason: 'Sổ ghi của đơn đã đầy' };
  const manual = log.filter((e) => e.type === 'MONEY_IN' && e.method === 'TRANSFER' && e.uid !== 'bank');
  if (manual.some((e) => e.ref && e.ref.toUpperCase() === tx.ref.toUpperCase())) return { already: true, reason: 'Tiệm đã ghi tay khoản này' };
  if (!byHand && manual.some((e) => e.amount === tx.amount)) return { reason: 'Đơn đã có khoản chuyển khoản cùng số tiền do tiệm ghi tay' };
  const was = 'received' in o ? o.received : o.paid ? o.total : o.depositPaid ? deposit(o.total) : 0;
  const due = 'refundDue' in o ? o.refundDue : 0;
  const received = was + tx.amount;
  const needsDeposit = o.isCustom === true || o.brief != null || o.payment === 'DEPOSIT';
  const refundDue = due + (o.status === 'CANCELLED' ? tx.amount : over(o, received) - over(o, was));
  const status = o.status === 'AWAITING_DEPOSIT' && (!needsDeposit || received >= deposit(o.total)) ? 'CONFIRMED' : o.status;
  return {
    fields: { received, refundDue, status, depositPaid: received > 0, paid: received >= o.total },
    entry: { at: now, type: 'MONEY_IN', by: 'shop', uid: 'bank', name: 'Hệ thống ngân hàng', text: byHand ? 'Chủ tiệm gắn khoản này vào đơn' : `Tự ghi khi ${tx.gateway || 'ngân hàng'} báo tiền về`, amount: tx.amount, method: 'TRANSFER', ref: tx.ref.slice(0, 40) },
  };
}

function orderWrite(db, id, doc, b) {
  const log = { arrayValue: { values: [...(doc.raw.log?.arrayValue?.values || []), wrap(b.entry)] } };
  return db.write(`orders/${id}`, { ...wrapAll(b.fields), log }, { updateMask: { fieldPaths: [...Object.keys(b.fields), 'log'] }, currentDocument: { updateTime: doc.at } });
}

// ---------------------------------------------------------------- Đường dẫn
async function signed(request, secret, raw) {
  const ts = request.headers.get('x-sepay-timestamp') || '', sig = /^sha256=([0-9a-f]{64})$/i.exec(request.headers.get('x-sepay-signature') || '')?.[1];
  if (!sig || !/^\d{9,11}$/.test(ts) || Math.abs(Date.now() / 1000 - Number(ts)) > 300) return false;
  const key = await crypto.subtle.importKey('raw', enc.encode(secret), { name: 'HMAC', hash: 'SHA-256' }, false, ['verify']);
  const head = enc.encode(ts + '.'), all = new Uint8Array(head.length + raw.length);
  all.set(head); all.set(raw, head.length);
  return crypto.subtle.verify('HMAC', key, Uint8Array.from(sig.match(/../g), (h) => parseInt(h, 16)), all);
}

async function webhook(request, env) {
  if (Number(request.headers.get('content-length') || 0) > 20_000) throw new Fail(413, 'Tin quá dài.');
  const raw = new Uint8Array(await request.arrayBuffer());
  if (raw.length > 20_000) throw new Fail(413, 'Tin quá dài.');
  if (!await signed(request, env.SEPAY_SECRET, raw)) throw new Fail(401, 'Chữ ký không đúng.');
  let b; try { b = JSON.parse(new TextDecoder().decode(raw)); } catch { throw new Fail(400, 'Tin không phải JSON.'); }
  if (!Number.isSafeInteger(b.id) || !Number.isSafeInteger(b.transferAmount)) throw new Fail(400, 'Tin thiếu mã hoặc số tiền.');
  const db = firestore(env), test = env.BANK_MODE !== 'live';
  const seen = () => db.write('bank/status', wrapAll({ lastAt: Date.now(), lastTx: String(b.id), test }));
  // Tiền đi ra không liên quan đơn khách: chỉ ghi nhận là kênh vẫn thông
  if (b.transferType !== 'in' || b.transferAmount <= 0) { await db.commit([seen()]); return reply({ success: true }, 200); }

  const at = Date.parse(String(b.transactionDate || '').replace(' ', 'T') + '+07:00');
  const tx = { at: Number.isFinite(at) ? at : Date.now(), amount: b.transferAmount, gateway: String(b.gateway || '').slice(0, 40), account: String(b.accountNumber || '').slice(0, 30),
    content: String(b.content || b.description || '').slice(0, 300), ref: String(b.referenceCode || b.id).slice(0, 40), test };
  const codes = orderCodes(`${b.code || ''} ${b.content || ''}`);
  for (let i = 0; i < 5; i++) {
    if (await db.get(`bankTx/${b.id}`)) return reply({ success: true }); // SePay gửi lại: đã ghi rồi
    const shop = (await db.get('settings/shop'))?.data;
    const doc = codes.length === 1 ? await db.get(`orders/${codes[0]}`) : null;
    const wrong = shop?.bankAccount && tx.account && shop.bankAccount !== tx.account;
    const got = wrong ? { reason: 'Tiền vào tài khoản khác với tài khoản ghi trong Cài đặt tiệm' } : codes.length > 1 ? { reason: 'Nội dung có nhiều mã đơn' }
      : !codes.length ? { reason: 'Nội dung không có mã đơn' } : !doc ? { reason: `Không có đơn ${codes[0]}` } : book(doc.data, tx, { test });
    const state = got.entry || got.already ? 'MATCHED' : 'UNMATCHED';
    const writes = [db.write(`bankTx/${b.id}`, wrapAll({ ...tx, state, orderId: state === 'MATCHED' ? codes[0] : '', guess: codes[0] || '', reason: got.reason || '', by: '', doneAt: 0 }), { currentDocument: { exists: false } }), seen()];
    if (got.entry) writes.push(orderWrite(db, codes[0], doc, got));
    if (await db.commit(writes)) return reply({ success: true });
  }
  throw new Fail(503, 'Đơn đang có người ghi, SePay sẽ gửi lại.');
}

async function admin(request, env, db) {
  const token = /^Bearer (.+)$/.exec(request.headers.get('authorization') || '')?.[1];
  const uid = token && await verifyFirebaseToken(token, env.FIREBASE_PROJECT_ID, env.JWKS_URL || undefined);
  if (!uid) throw new Fail(401, 'Bạn cần đăng nhập.');
  const me = (await db.get(`users/${uid}`))?.data;
  if (me?.role !== 'ADMIN') throw new Fail(403, 'Chỉ chủ tiệm dùng được mục này.');
  return { uid, name: me.name || 'Chủ tiệm' };
}

async function assign(request, env, db, me) {
  const b = await request.json().catch(() => ({}));
  if (!/^\d{1,20}$/.test(b.tx || '')) throw new Fail(400, 'Thiếu mã giao dịch.');
  const ignore = String(b.ignore || '').trim().slice(0, 200), order = String(b.order || '').trim().toUpperCase();
  if (!ignore && !/^(DH|YC|TN)\d{3,6}$/.test(order)) throw new Fail(400, 'Mã đơn chưa đúng, ví dụ DH1031.');
  for (let i = 0; i < 5; i++) {
    const t = await db.get(`bankTx/${b.tx}`);
    if (!t) throw new Fail(404, 'Không thấy khoản tiền này.');
    if (t.data.state !== 'UNMATCHED') throw new Fail(409, 'Khoản này đã được xử lý rồi.');
    const done = (state, more) => db.write(`bankTx/${b.tx}`, wrapAll({ state, by: me.name, byUid: me.uid, doneAt: Date.now(), ...more }),
      { updateMask: { fieldPaths: ['state', 'by', 'byUid', 'doneAt', ...Object.keys(more)] }, currentDocument: { updateTime: t.at } });
    if (ignore) { if (await db.commit([done('IGNORED', { reason: ignore })])) return reply({ ok: true }); continue; }
    const doc = await db.get(`orders/${order}`);
    if (!doc) throw new Fail(404, `Không có đơn ${order}.`);
    const got = book(doc.data, t.data, { test: t.data.test === true, byHand: true });
    if (!got.entry) throw new Fail(409, got.reason + '.');
    if (await db.commit([done('ASSIGNED', { orderId: order }), orderWrite(db, order, doc, got)])) return reply({ ok: true });
  }
  throw new Fail(503, 'Đơn đang có người ghi, bạn thử lại.');
}

export async function bank(request, env, url) {
  const route = `${request.method} ${url.pathname}`;
  try {
    if (!['POST /bank/webhook', 'GET /bank/status', 'POST /bank/assign'].includes(route)) throw new Fail(404, 'Không có đường dẫn này.');
    if (!env.FIREBASE_SERVICE_ACCOUNT) throw new Fail(503, 'Máy chủ chưa có khoá tài khoản dịch vụ Firebase.');
    if (route === 'POST /bank/webhook') {
      if (!env.SEPAY_SECRET) throw new Fail(503, 'Máy chủ chưa có khoá SePay.');
      return await webhook(request, env);
    }
    const db = firestore(env), me = await admin(request, env, db);
    if (route === 'POST /bank/assign') return await assign(request, env, db, me);
    return reply({ secret: !!env.SEPAY_SECRET, live: env.BANK_MODE === 'live', lastAt: (await db.get('bank/status'))?.data.lastAt || 0 });
  } catch (e) {
    if (!(e instanceof Fail)) console.error(e);
    return reply({ error: e instanceof Fail ? e.message : 'Máy chủ gặp lỗi, bạn thử lại sau.' }, e.status || 500);
  }
}
