// Phần đọc cuộc trao đổi: khuôn dữ liệu, quyền và hạn mức. Không gọi AI thật.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { clean, parse, question, slip } from '../src/slip.js';

const now = Date.parse('2026-12-30T10:05:00+07:00');
test('chỉ nhận cuộc trao đổi đúng khuôn, vừa đủ dài', () => {
  for (const bad of [null, {}, { talk: [] }, { talk: 'x' }, { talk: [{ text: '  ' }] }, { talk: Array(61).fill({ text: 'a' }) }, { talk: Array(20).fill({ text: 'a'.repeat(500) }) }]) assert.equal(clean(bad, now), null);
  const ok = clean({ talk: [{ shop: true, text: 'Dạ 450k' }, { shop: 'true', text: 'ok' }, { text: '' }], cake: 'Nơ hồng', now: 5 }, now);
  assert.deepEqual(ok, { talk: [{ shop: true, text: 'Dạ 450k' }, { shop: false, text: 'ok' }], cake: 'Nơ hồng', now });
});
test('câu hỏi ghi đúng ngày giờ Việt Nam và ai nói', () => {
  const [head, days, , ...said] = question({ talk: [{ shop: true, text: 'Dạ' }, { shop: false, text: 'mai lấy' }], cake: '', now }).split('\n');
  assert.equal(head, 'Bây giờ là 10:05 Thứ Tư, ngày 2026-12-30.');
  assert.match(days, /^Lịch: Thứ Tư 2026-12-30; Thứ Năm 2026-12-31 \(mai\); Thứ Sáu 2027-01-01 \(mốt\); Thứ Bảy 2027-01-02; /);
  assert.deepEqual(said, ['Tiệm: Dạ', 'Khách: mai lấy']);
});
test('lấy được JSON dù AI nói thêm', () => {
  assert.deepEqual(parse('Đây ạ:\n```json\n{"cake":"a"}\n```'), { cake: 'a' });
  assert.equal(parse('không có gì'), null); assert.equal(parse('{hỏng'), null);
});
test('chưa đăng nhập thì từ chối, không gọi AI; trang của tiệm mới được gọi từ trình duyệt', async () => {
  const env = { AI: { run: () => assert.fail('không được gọi AI') }, FIREBASE_PROJECT_ID: 'x' };
  assert.equal((await slip(new Request('https://w/slip', { method: 'POST', body: '{}' }), env)).status, 401);
  const pre = (origin) => slip(new Request('https://w/slip', { method: 'OPTIONS', headers: { origin } }), env).then((r) => r.headers.get('access-control-allow-origin'));
  assert.equal(await pre('https://nguyenbao-bakery.web.app'), 'https://nguyenbao-bakery.web.app');
  assert.equal(await pre('https://nguyenbao-bakery.web.app.xau.com'), null);
});
