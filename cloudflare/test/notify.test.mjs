// Thông báo tức thì với Worker thật trên máy; Firestore, Google và FCM đều là giả, không gọi ra ngoài.
import { test, before, after } from 'node:test';
import assert from 'node:assert/strict';
import http from 'node:http';
import { spawn, execSync } from 'node:child_process';
import { webcrypto as c } from 'node:crypto';

const PORT = 18796, MOCK = 18797, API = `http://127.0.0.1:${PORT}`, PROJECT = 'demo-nguyenbao', now = Date.now();
let mock, dev, pair, jwk, log = '', pushed = [];
const b64 = (x) => Buffer.from(JSON.stringify(x)).toString('base64url');
const wrap = (v) => typeof v === 'string' ? { stringValue: v } : typeof v === 'boolean' ? { booleanValue: v } : typeof v === 'number' ? { integerValue: String(v) } : Array.isArray(v) ? { arrayValue: { values: v.map(wrap) } } : { mapValue: { fields: all(v) } };
const all = (o) => Object.fromEntries(Object.entries(o).map(([k, v]) => [k, wrap(v)]));
const e = (uid, at = Date.now()) => ({ uid, at, text: 'bí mật' });
const db = {
  'users/chu': { role: 'ADMIN' }, 'users/nv': { role: 'STAFF' }, 'users/lan': { role: 'CUSTOMER' }, 'users/ha': { role: 'CUSTOMER' },
  'pushTokens/may-lan': { uid: 'lan', staff: false }, 'pushTokens/may-lan-cu': { uid: 'lan', staff: false }, 'pushTokens/may-chu': { uid: 'chu', staff: true }, 'pushTokens/may-nv': { uid: 'nv', staff: true }, 'pushTokens/may-ha': { uid: 'ha', staff: false },
  'orders/DH1001': { userId: 'lan', log: [e('lan', 1), e('chu')] }, 'orders/DH1002': { userId: 'lan', log: [e('lan')] }, 'orders/DH1003': { userId: 'lan', log: [e('chu', now - 9e5)] },
  'contacts/lan': { messages: [e('lan')] }, 'contacts/ha': { messages: [e('ha', 1), e('nv')] },
};
function google(q, r) {
  let raw = ''; q.on('data', (d) => raw += d).on('end', () => {
    const say = (d, s = 200) => { r.writeHead(s, { 'Content-Type': 'application/json' }); r.end(JSON.stringify(d)); }, root = `projects/${PROJECT}/databases/(default)/documents/`;
    if (q.url === '/jwks') return say({ keys: [jwk] });
    if (q.url === '/token') return say({ access_token: 'x', expires_in: 3600 });
    if (q.url.endsWith('messages:send')) { const m = JSON.parse(raw).message; if (m.token === 'may-lan-cu') return say({ error: { details: [{ errorCode: 'UNREGISTERED' }] } }, 404); pushed.push(m); return say({ name: 'ok' }); }
    if (q.url.endsWith(':runQuery')) { const f = JSON.parse(raw).structuredQuery.where.fieldFilter, want = Object.values(f.value)[0]; return say(Object.entries(db).filter(([k, v]) => k.startsWith('pushTokens/') && v[f.field.fieldPath] === want).map(([k]) => ({ document: { name: root + k } })).concat({ readTime: 'x' })); }
    if (q.url.endsWith(':commit')) { for (const w of JSON.parse(raw).writes) delete db[w.delete.split('/documents/')[1]]; return say({}); }
    const k = decodeURIComponent(q.url.split('/documents/')[1] || ''); return db[k] ? say({ fields: all(db[k]), updateTime: 'x' }) : say({}, 404);
  });
}
async function ring(uid, body, headers = {}) {
  const t = Math.floor(Date.now() / 1000), p = b64({ alg: 'RS256', kid: 'k1' }) + '.' + b64({ aud: PROJECT, iss: `https://securetoken.google.com/${PROJECT}`, sub: uid, iat: t - 5, exp: t + 3600 });
  const tok = p + '.' + Buffer.from(await c.subtle.sign('RSASSA-PKCS1-v1_5', pair.privateKey, Buffer.from(p))).toString('base64url');
  pushed = []; const r = await fetch(API + '/notify', { method: 'POST', headers: { ...uid && { Authorization: 'Bearer ' + tok }, ...headers }, body: typeof body === 'string' ? body : JSON.stringify(body) });
  return [r.status, pushed.map((m) => m.token).sort(), r];
}
before(async () => {
  pair = await c.subtle.generateKey({ name: 'RSASSA-PKCS1-v1_5', modulusLength: 2048, publicExponent: new Uint8Array([1, 0, 1]), hash: 'SHA-256' }, true, ['sign', 'verify']);
  jwk = { ...(await c.subtle.exportKey('jwk', pair.publicKey)), kid: 'k1' };
  const pem = `-----BEGIN PRIVATE KEY-----\n${Buffer.from(await c.subtle.exportKey('pkcs8', pair.privateKey)).toString('base64')}\n-----END PRIVATE KEY-----\n`, G = `http://127.0.0.1:${MOCK}`;
  mock = http.createServer(google).listen(MOCK, '127.0.0.1');
  const vars = { FIREBASE_PROJECT_ID: PROJECT, FIRESTORE_BASE: G + '/v1', FCM_BASE: G + '/fcm', GOOGLE_TOKEN_URL: G + '/token', JWKS_URL: G + '/jwks', FIREBASE_SERVICE_ACCOUNT: JSON.stringify({ client_email: 'thu@x', private_key: pem }) };
  dev = spawn(process.execPath, ['node_modules/wrangler/bin/wrangler.js', 'dev', '--local', '--ip', '127.0.0.1', '--port', String(PORT), '--inspector-port', '18798', '--persist-to', `.wrangler/test-${Date.now()}`, ...Object.entries(vars).flatMap(([k, v]) => ['--var', `${k}:${v}`])],
    { cwd: new URL('..', import.meta.url), env: { ...process.env, CI: '1', WRANGLER_SEND_METRICS: 'false' } });
  dev.stdout.on('data', (d) => log += d); dev.stderr.on('data', (d) => log += d);
  for (let i = 0; ; i++) { try { await fetch(API + '/'); break; } catch { if (i > 100) throw new Error('Worker không khởi động:\n' + log); await new Promise((r) => setTimeout(r, 300)); } }
});
after(() => { mock.close(); mock.closeAllConnections(); if (process.platform === 'win32') try { execSync(`taskkill /pid ${dev.pid} /T /F`, { stdio: 'ignore' }); } catch {} else dev.kill(); });

test('tiệm ghi đơn thì báo đúng khách, máy đã gỡ app thì xoá khỏi danh sách', async () => {
  const [s, to] = await ring('chu', { order: 'DH1001' }); assert.equal(s, 200, log); assert.deepEqual(to, ['may-lan']);
  assert.deepEqual(pushed[0].data, { check: '1' }, 'tín hiệu không mang nội dung'); assert.ok(!('notification' in pushed[0])); assert.equal(db['pushTokens/may-lan-cu'], undefined);
});
test('khách ghi đơn hoặc nhắn thì báo mọi máy của tiệm', async () => {
  assert.deepEqual((await ring('lan', { order: 'DH1002' })).slice(0, 2), [200, ['may-chu', 'may-nv']]); assert.deepEqual((await ring('lan', { contact: 'lan' })).slice(0, 2), [200, ['may-chu', 'may-nv']]);
  assert.deepEqual((await ring('nv', { contact: 'ha' })).slice(0, 2), [200, ['may-ha']]);
});
test('không vừa ghi gì, đơn người khác, chưa đăng nhập, dữ liệu rác: không báo ai', async () => {
  for (const [uid, body, want] of [['chu', { order: 'DH1003' }, 403], ['nv', { order: 'DH1001' }, 403], ['ha', { order: 'DH1002' }, 403], ['ha', { contact: 'lan' }, 403], ['chu', { order: 'DH9999' }, 403], ['', { order: 'DH1002' }, 401], ['chu', { order: '../users/chu' }, 400], ['chu', 'không phải json', 400]])
    { const [s, to] = await ring(uid, body); assert.deepEqual([s, to], [want, []], `${uid} ${JSON.stringify(body)}`); }
});
test('trình duyệt chỉ gọi được từ trang của tiệm', async () => {
  const ask = (origin) => fetch(API + '/notify', { method: 'OPTIONS', headers: { Origin: origin } });
  assert.equal((await ask('https://nguyenbao-bakery.web.app')).headers.get('access-control-allow-origin'), 'https://nguyenbao-bakery.web.app'); assert.equal((await ask('https://xau.example')).headers.get('access-control-allow-origin'), null);
});
