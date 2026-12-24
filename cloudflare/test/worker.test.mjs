// Chạy Worker thật trên máy (wrangler dev) với Tripo và Google giả: không gọi ra ngoài, không tốn tiền.
import { test, before, after } from 'node:test';
import assert from 'node:assert/strict';
import http from 'node:http';
import { spawn, execSync } from 'node:child_process';
import { webcrypto as c } from 'node:crypto';

const MOCK = 18791, PORT = 18790, API = `http://127.0.0.1:${PORT}`, PROJECT = 'nguyenbao-bakery', KEY = 'khoa-gia';
const GLB = Buffer.from('glTF' + 'x'.repeat(5000)), IMG = Buffer.alloc(3000, 7);
let mock, dev, pair, jwk, seen = [], mode = 'ok', log = '';
const b64 = (x) => Buffer.from(typeof x === 'string' ? x : JSON.stringify(x)).toString('base64url');

async function token(uid, over = {}, key = pair.privateKey) {
  const now = Math.floor(Date.now() / 1000);
  const p = b64({ alg: 'RS256', kid: 'k1' }) + '.' + b64({ aud: PROJECT, iss: `https://securetoken.google.com/${PROJECT}`, sub: uid, iat: now - 5, exp: now + 3600, ...over });
  return p + '.' + Buffer.from(await c.subtle.sign('RSASSA-PKCS1-v1_5', key, Buffer.from(p))).toString('base64url');
}
const call = async (path, tok, init = {}) => fetch(API + path, { ...init, headers: { ...init.headers, ...(tok && { Authorization: 'Bearer ' + tok }) } });
const start = async (uid) => call('/start', await token(uid), { method: 'POST', headers: { 'Content-Type': 'image/jpeg' }, body: IMG });

before(async () => {
  const alg = { name: 'RSASSA-PKCS1-v1_5', modulusLength: 2048, publicExponent: new Uint8Array([1, 0, 1]), hash: 'SHA-256' };
  pair = await c.subtle.generateKey(alg, true, ['sign', 'verify']);
  jwk = { ...(await c.subtle.exportKey('jwk', pair.publicKey)), kid: 'k1' };
  mock = http.createServer((req, res) => {
    const chunks = []; req.on('data', (d) => chunks.push(d)).on('end', () => {
      const body = Buffer.concat(chunks), send = (d, s = 200) => { res.writeHead(s, { 'Content-Type': 'application/json' }); res.end(JSON.stringify(d)); };
      if (req.url === '/jwks') return send({ keys: [jwk] });
      if (req.url === '/file.glb') { res.writeHead(200, { 'Content-Length': GLB.length }); return res.end(GLB); }
      seen.push({ url: req.url, auth: req.headers.authorization, body });
      if (req.url === '/account/balance') return send({ code: 0, data: { balance: 140 } });
      if (req.url === '/files') return mode === 'busy' ? send({ code: 1007 }, 429) : send({ code: 0, data: { file_token: 'file_1' } });
      if (req.url === '/generation/image-to-model') return mode === 'broke' ? send({ code: 2010 }, 403) : send({ code: 0, data: { task_id: 'task-123456' } });
      send({ code: 0, data: mode === 'running' ? { status: 'running', progress: 40 } : { status: 'success', output: { model_url: `http://127.0.0.1:${MOCK}/file.glb` } } });
    });
  }).listen(MOCK, '127.0.0.1');
  const vars = { TRIPO_API_KEY: KEY, TRIPO_BASE: `http://127.0.0.1:${MOCK}`, JWKS_URL: `http://127.0.0.1:${MOCK}/jwks` };
  dev = spawn(process.execPath, ['node_modules/wrangler/bin/wrangler.js', 'dev', '--local', '--ip', '127.0.0.1', '--port', String(PORT), '--persist-to', `.wrangler/test-${Date.now()}`,
    ...Object.entries(vars).flatMap(([k, v]) => ['--var', `${k}:${v}`])], { env: { ...process.env, CI: '1', WRANGLER_SEND_METRICS: 'false' } });
  dev.stdout.on('data', (d) => log += d); dev.stderr.on('data', (d) => log += d);
  for (let i = 0; ; i++) {
    try { await fetch(API + '/'); break; } catch { if (i > 100) throw new Error('Worker không khởi động:\n' + log); await new Promise((r) => setTimeout(r, 400)); }
  }
});
after(() => {
  mock.close(); mock.closeAllConnections();
  if (process.platform === 'win32') try { execSync(`taskkill /pid ${dev.pid} /T /F`, { stdio: 'ignore' }); } catch {} else dev.kill();
});

test('từ chối khi chưa đăng nhập hoặc mã giả', async () => {
  const other = await c.subtle.generateKey({ name: 'RSASSA-PKCS1-v1_5', modulusLength: 2048, publicExponent: new Uint8Array([1, 0, 1]), hash: 'SHA-256' }, true, ['sign', 'verify']);
  const bad = [null, 'abc', await token('a', { exp: 1000 }), await token('a', { aud: 'du-an-khac' }), await token('a', { iss: 'https://securetoken.google.com/khac' }), await token('a', {}, other.privateKey)];
  for (const t of bad) assert.equal((await call('/start', t, { method: 'POST', headers: { 'Content-Type': 'image/jpeg' }, body: IMG })).status, 401);
  assert.equal(seen.length, 0, 'không được gọi Tripo');
});

test('từ chối file không phải ảnh hoặc quá lớn', async () => {
  const t = await token('a');
  assert.equal((await call('/start', t, { method: 'POST', headers: { 'Content-Type': 'text/plain' }, body: IMG })).status, 415);
  assert.equal((await call('/start', t, { method: 'POST', headers: { 'Content-Type': 'image/jpeg' }, body: Buffer.alloc(5e6) })).status, 413);
  assert.equal(seen.length, 0);
});

test('/check chỉ hỏi số dư, không dựng, không lộ số tiền', async () => {
  seen = [];
  assert.deepEqual(await (await call('/check')).json(), { ok: true, enoughForOneModel: true, testMode: false });
  assert.deepEqual(seen.map((s) => s.url), ['/account/balance']);
});

test('Tripo báo lỗi rõ ràng thì hoàn lượt', async () => {
  for (mode of ['busy', 'broke', 'busy', 'broke']) assert.ok([429, 503].includes((await start('a')).status));
  mode = 'ok';
});

test('dựng, xem tiến độ, tải GLB; khách khác không xem được', async () => {
  seen = [];
  const r = await start('a'); const text = await r.text();
  assert.equal(r.status, 200, text);
  assert.ok(!text.includes(KEY), 'không lộ khoá');
  const { taskId } = JSON.parse(text), q = encodeURIComponent(taskId), mine = await token('a');
  assert.ok(seen.every((s) => s.auth === 'Bearer ' + KEY));
  assert.ok(seen[0].body.includes(IMG), 'ảnh tới Tripo nguyên vẹn');
  assert.deepEqual(JSON.parse(seen[1].body), { input: 'file_1', model: 'v3.1-20260211', texture: true, pbr: true, texture_quality: 'standard', orientation: 'align_image', compress: 'geometry' });
  mode = 'running';
  assert.deepEqual(await (await call('/status?job=' + q, mine)).json(), { status: 'running', progress: 40 });
  mode = 'ok';
  assert.equal((await (await call('/status?job=' + q, mine)).json()).status, 'success');
  assert.deepEqual(Buffer.from(await (await call('/model?job=' + q, mine)).arrayBuffer()), GLB);
  assert.equal((await call('/model?job=' + q, await token('b'))).status, 404);
});

test('hạn mức mỗi khách 3, cả tiệm 5, kể cả gọi cùng lúc', async () => {
  const a = (await Promise.all(Array.from({ length: 6 }, () => start('a')))).map((r) => r.status);
  assert.equal(a.filter((s) => s === 200).length, 2, 'khách a đã dùng 1, còn 2');
  const b = (await Promise.all(['b', 'c', 'd', 'e'].map(start))).map((r) => r.status);
  assert.equal(b.filter((s) => s === 200).length, 2, 'cả tiệm còn 2');
});
