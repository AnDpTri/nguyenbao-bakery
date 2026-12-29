// Webhook ngân hàng với Worker thật trên máy, không gọi ra ngoài.
//   node --test test/bank.test.mjs            Firestore giả nhỏ ở cuối file (đọc, ghi có điều kiện)
// Muốn thử với bộ giả lập Firestore của Google (cần Java 25), chạy trong thư mục firebase/:
//   firebase emulators:exec --only firestore --project demo-nguyenbao "node --test ../cloudflare/test/bank.test.mjs"
import { test, before, after } from 'node:test';
import assert from 'node:assert/strict';
import http from 'node:http';
import { spawn, execSync } from 'node:child_process';
import { webcrypto as c, createHmac } from 'node:crypto';

const PORT = 18794, MOCK = 18795, DB = process.env.FIRESTORE_EMULATOR_HOST || `127.0.0.1:${MOCK}`, API = `http://127.0.0.1:${PORT}`, PROJECT = 'demo-nguyenbao', SECRET = 'bi-mat-thu';
const ROOT = `projects/${PROJECT}/databases/(default)/documents`;
let mock, dev, pair, jwk, log = '', n = 1000;
const b64 = (x) => Buffer.from(typeof x === 'string' ? x : JSON.stringify(x)).toString('base64url');
const wrap = (v) => typeof v === 'string' ? { stringValue: v } : typeof v === 'boolean' ? { booleanValue: v } : typeof v === 'number' ? { integerValue: String(v) } : Array.isArray(v) ? { arrayValue: { values: v.map(wrap) } } : { mapValue: { fields: all(v) } };
const all = (o) => Object.fromEntries(Object.entries(o).map(([k, v]) => [k, wrap(v)]));
const un = (v) => 'integerValue' in v ? Number(v.integerValue) : 'arrayValue' in v ? (v.arrayValue.values || []).map(un) : 'mapValue' in v ? Object.fromEntries(Object.entries(v.mapValue.fields || {}).map(([k, x]) => [k, un(x)])) : Object.values(v)[0];
const own = { Authorization: 'Bearer owner', 'Content-Type': 'application/json' };
const put = async (p, d) => { const r = await fetch(`http://${DB}/v1/${ROOT}/${p}`, { method: 'PATCH', headers: own, body: JSON.stringify({ fields: all(d) }) }); if (!r.ok) throw Error(await r.text()); };
const get = async (p) => { const r = await fetch(`http://${DB}/v1/${ROOT}/${p}`, { headers: own }); return r.ok ? un({ mapValue: await r.json() }) : null; };
const order = async (o = {}) => { const id = `TN${++n}`; await put(`orders/${id}`, { isTest: true, total: 450000, status: 'AWAITING_DEPOSIT', isCustom: true, payment: 'DEPOSIT', received: 0, refundDue: 0, refunded: 0, note: 'giữ nguyên', log: [{ at: 1, type: 'PLACED', by: 'customer' }], ...o }); return id; };

const pay = (id, amount, more = {}) => ({ id: ++n, gateway: 'MBBank', transactionDate: '2026-12-25 10:00:00', accountNumber: '0123456789', subAccount: null, code: null, content: `NB${id} chuyen khoan`, transferType: 'in', description: '', transferAmount: amount, accumulated: 0, referenceCode: `FT${n}`, ...more });
const hook = (body, { secret = SECRET, ts = Math.floor(Date.now() / 1000), sent = body } = {}) => {
  const raw = JSON.stringify(sent);
  return fetch(API + '/bank/webhook', { method: 'POST', body: raw, headers: { 'Content-Type': 'application/json', 'X-SePay-Timestamp': String(ts), 'X-SePay-Signature': 'sha256=' + createHmac('sha256', secret).update(`${ts}.${JSON.stringify(body)}`).digest('hex') } });
};
const sent = async (b) => { const r = await hook(b); assert.equal(r.status, 200, await r.clone().text()); assert.deepEqual(await r.json(), { success: true }); return get(`bankTx/${b.id}`); };
async function app(path, uid, body) {
  const now = Math.floor(Date.now() / 1000), p = b64({ alg: 'RS256', kid: 'k1' }) + '.' + b64({ aud: PROJECT, iss: `https://securetoken.google.com/${PROJECT}`, sub: uid, iat: now - 5, exp: now + 3600 });
  const tok = p + '.' + Buffer.from(await c.subtle.sign('RSASSA-PKCS1-v1_5', pair.privateKey, Buffer.from(p))).toString('base64url');
  return fetch(API + path, { method: body ? 'POST' : 'GET', headers: { Authorization: 'Bearer ' + tok }, body: body && JSON.stringify(body) });
}

before(async () => {
  pair = await c.subtle.generateKey({ name: 'RSASSA-PKCS1-v1_5', modulusLength: 2048, publicExponent: new Uint8Array([1, 0, 1]), hash: 'SHA-256' }, true, ['sign', 'verify']);
  jwk = { ...(await c.subtle.exportKey('jwk', pair.publicKey)), kid: 'k1' };
  const pem = `-----BEGIN PRIVATE KEY-----\n${Buffer.from(await c.subtle.exportKey('pkcs8', pair.privateKey)).toString('base64')}\n-----END PRIVATE KEY-----\n`;
  mock = http.createServer((q, r) => { if (q.url.startsWith('/v1/')) return fake(q, r); r.writeHead(200, { 'Content-Type': 'application/json' }); r.end(JSON.stringify(q.url === '/jwks' ? { keys: [jwk] } : { access_token: 'owner', expires_in: 3600 })); }).listen(MOCK, '127.0.0.1');
  await put('users/chu', { role: 'ADMIN', name: 'Bảo' }); await put('users/nv', { role: 'STAFF', name: 'NV' });
  await put('settings/shop', { bankAccount: '0123456789' });
  const vars = { SEPAY_SECRET: SECRET, FIREBASE_PROJECT_ID: PROJECT, FIRESTORE_BASE: `http://${DB}/v1`, GOOGLE_TOKEN_URL: `http://127.0.0.1:${MOCK}/token`, JWKS_URL: `http://127.0.0.1:${MOCK}/jwks`,
    FIREBASE_SERVICE_ACCOUNT: JSON.stringify({ client_email: 'thu@x', private_key: pem }) };
  const cwd = new URL('..', import.meta.url);
  dev = spawn(process.execPath, ['node_modules/wrangler/bin/wrangler.js', 'dev', '--local', '--ip', '127.0.0.1', '--port', String(PORT), '--persist-to', `.wrangler/test-${Date.now()}`,
    ...Object.entries(vars).flatMap(([k, v]) => ['--var', `${k}:${v}`])], { cwd, env: { ...process.env, CI: '1', WRANGLER_SEND_METRICS: 'false' } });
  dev.stdout.on('data', (d) => log += d); dev.stderr.on('data', (d) => log += d);
  for (let i = 0; ; i++) { try { await fetch(API + '/'); break; } catch { if (i > 100) throw new Error('Worker không khởi động:\n' + log); await new Promise((r) => setTimeout(r, 300)); } }
});
after(() => {
  mock.close(); mock.closeAllConnections();
  if (process.platform === 'win32') try { execSync(`taskkill /pid ${dev.pid} /T /F`, { stdio: 'ignore' }); } catch {} else dev.kill();
});

test('sai chữ ký, tin cũ hoặc nội dung bị sửa thì không ghi gì', async () => {
  const id = await order(), b = pay(id, 135000);
  assert.equal((await hook(b, { secret: 'khac' })).status, 401);
  assert.equal((await hook(b, { ts: Math.floor(Date.now() / 1000) - 400 })).status, 401);
  assert.equal((await hook(b, { sent: { ...b, transferAmount: 9e6 } })).status, 401);
  assert.equal((await get(`orders/${id}`)).received, 0); assert.equal(await get(`bankTx/${b.id}`), null);
});

test('đủ cọc thì chốt đơn, ghi đúng một dòng có mã giao dịch', async () => {
  const id = await order(), b = pay(id, 135000), t = await sent(b), o = await get(`orders/${id}`);
  assert.equal(t.state, 'MATCHED'); assert.equal(t.orderId, id);
  assert.equal(o.status, 'CONFIRMED'); assert.equal(o.received, 135000); assert.equal(o.paid, false); assert.equal(o.depositPaid, true); assert.equal(o.note, 'giữ nguyên');
  assert.equal(o.log.length, 2); assert.deepEqual([o.log[1].type, o.log[1].uid, o.log[1].amount, o.log[1].ref], ['MONEY_IN', 'bank', 135000, b.referenceCode]);
});

test('SePay gửi lại, kể cả cùng lúc, vẫn chỉ ghi một lần', async () => {
  const id = await order(), b = pay(id, 135000);
  await Promise.all([hook(b), hook(b), hook(b)]); await sent(b);
  const o = await get(`orders/${id}`); assert.equal(o.received, 135000); assert.equal(o.log.length, 2);
});

test('hai khoản khác nhau tới cùng lúc đều được ghi', async () => {
  const id = await order(); await Promise.all([sent(pay(id, 100000)), sent(pay(id, 50000))]);
  const o = await get(`orders/${id}`); assert.equal(o.received, 150000); assert.equal(o.log.length, 3); assert.equal(o.status, 'CONFIRMED');
});

test('thiếu cọc thì vẫn chờ, thừa và đơn đã hủy thì thành tiền phải hoàn', async () => {
  const a = await order(); await sent(pay(a, 50000)); assert.equal((await get(`orders/${a}`)).status, 'AWAITING_DEPOSIT');
  const b = await order({ status: 'READY', received: 135000 }); await sent(pay(b, 400000)); const x = await get(`orders/${b}`); assert.equal(x.refundDue, 85000); assert.equal(x.paid, true);
  const d = await order({ status: 'CANCELLED' }); await sent(pay(d, 135000)); const y = await get(`orders/${d}`); assert.equal(y.refundDue, 135000); assert.equal(y.status, 'CANCELLED');
});

test('khoản không rõ thì để riêng, không đụng đơn', async () => {
  const id = await order(), real = await order({ isTest: false }), open = await order({ status: 'QUOTED' });
  const hand = await order({ received: 135000, log: [{ type: 'MONEY_IN', method: 'TRANSFER', amount: 135000, uid: 'nv', ref: '6789' }] });
  for (const [b, why] of [[pay('', 1000, { content: 'tien an trua' }), /không có mã/], [pay('TN9999', 1000), /Không có đơn/], [pay(id, 1000, { content: `NB ${id} NB ${real}` }), /nhiều mã/],
    [pay(id, 1000, { accountNumber: '999' }), /tài khoản khác/], [pay(real, 135000), /chế độ thử/], [pay(open, 135000), /chưa chốt/], [pay(hand, 135000), /ghi tay/]]) {
    const t = await sent(b); assert.equal(t.state, 'UNMATCHED', String(why)); assert.match(t.reason, why);
  }
  assert.equal((await get(`orders/${id}`)).received, 0); assert.equal((await get(`orders/${real}`)).received, 0); assert.equal((await get(`orders/${hand}`)).received, 135000);
});

test('tiệm ghi tay cùng mã trước thì không cộng hai lần; tiền ra thì bỏ qua', async () => {
  const id = await order({ received: 135000, log: [{ type: 'MONEY_IN', method: 'TRANSFER', amount: 135000, uid: 'nv', ref: 'ft777' }] });
  assert.equal((await sent(pay(id, 135000, { referenceCode: 'FT777' }))).state, 'MATCHED'); assert.equal((await get(`orders/${id}`)).received, 135000);
  const b = pay(id, 135000, { transferType: 'out' }); await hook(b); assert.equal(await get(`bankTx/${b.id}`), null);
});

test('chỉ chủ tiệm gắn được khoản chưa rõ, mỗi khoản một lần', async () => {
  const id = await order(), b = pay('', 135000, { content: 'chuyen tien banh' }); await sent(b); const tx = String(b.id);
  assert.equal((await app('/bank/status', 'nv')).status, 403); assert.equal((await app('/bank/assign', 'la', { tx, order: id })).status, 403);
  assert.equal((await app('/bank/assign', 'chu', { tx, order: 'TN9999' })).status, 404);
  const two = await Promise.all([app('/bank/assign', 'chu', { tx, order: id }), app('/bank/assign', 'chu', { tx, order: id })]);
  assert.deepEqual(two.map((r) => r.status).sort(), [200, 409]);
  const o = await get(`orders/${id}`); assert.equal(o.received, 135000); assert.equal(o.status, 'CONFIRMED'); assert.equal((await get(`bankTx/${tx}`)).by, 'Bảo');
  const s = await (await app('/bank/status', 'chu')).json(); assert.equal(s.secret, true); assert.equal(s.live, false); assert.ok(s.lastAt > 0);
});

/** Firestore giả: GET, PATCH và :commit nguyên khối với điều kiện exists / updateTime, trả đúng mã lỗi của bản thật. */
const store = new Map(); let clock = 0;
function fake(q, r) {
  const chunks = []; q.on('data', (d) => chunks.push(d)).on('end', () => {
    const path = decodeURIComponent(q.url.slice(4)), body = chunks.length ? JSON.parse(Buffer.concat(chunks)) : null;
    const send = (s, d) => { r.writeHead(s, { 'Content-Type': 'application/json' }); r.end(JSON.stringify(d)); };
    const save = (name, fields) => store.set(name, { name, fields, updateTime: `t${++clock}` });
    if (q.method === 'GET') return store.has(path) ? send(200, store.get(path)) : send(404, { error: { status: 'NOT_FOUND' } });
    if (q.method === 'PATCH') { save(path, body.fields); return send(200, {}); }
    for (const w of body.writes) {
      const have = store.get(w.update.name), p = w.currentDocument || {};
      if (p.exists === false && have) return send(409, { error: { status: 'ALREADY_EXISTS' } });
      if (p.updateTime && have?.updateTime !== p.updateTime) return send(400, { error: { status: 'FAILED_PRECONDITION' } });
    }
    for (const w of body.writes) {
      const mask = w.updateMask?.fieldPaths;
      save(w.update.name, mask ? { ...store.get(w.update.name)?.fields, ...Object.fromEntries(mask.map((k) => [k, w.update.fields[k]])) } : w.update.fields);
    }
    send(200, {});
  });
}
