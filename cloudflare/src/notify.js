/**
 * Báo tức thì cho máy của bên kia, kể cả khi app đã tắt hẳn.
 *
 *   App hoặc web vừa ghi xong ──POST /notify──▶ Worker ──Firebase Cloud Messaging──▶ máy khách hoặc máy của tiệm
 *
 * POST /notify  { order: "DH1031" } hoặc { contact: "<uid khách>" }
 *
 * Tin gửi đi không mang nội dung gì, chỉ đánh thức app; app tự đọc Firestore bằng quyền của chính nó rồi mới hiện thông báo.
 * Nhờ vậy không lộ tên hay lời nhắn qua đường khác, và không báo lặp với phần app tự nghe.
 * Dùng chung bí mật FIREBASE_SERVICE_ACCOUNT với bank.js (thêm vai trò Firebase Cloud Messaging API Admin).
 */
import { verifyFirebaseToken } from './auth.js';
import { accessToken, firestore } from './bank.js';

const FRESH = 3 * 60_000;
const cors = (request) => {
  const from = request.headers.get('origin') || '';
  return /^https:\/\/nguyenbao-bakery\.(web\.app|firebaseapp\.com)$/.test(from) ? { 'Access-Control-Allow-Origin': from, 'Access-Control-Allow-Headers': 'Authorization, Content-Type', 'Access-Control-Allow-Methods': 'POST', Vary: 'Origin' } : {};
};

/** Ai cần biết: khách của đơn hoặc cả tiệm. Trả null khi người gọi không vừa ghi gì, để không ai dùng đường này gọi liên tục được. */
export function target(uid, isStaff, body, doc, now) {
  const last = body.order ? doc.log?.at(-1) : doc.messages?.at(-1), owner = body.order ? doc.userId : body.contact;
  if (!last || last.uid !== uid || Math.abs(now - last.at) > FRESH) return null;
  if (isStaff) return owner === uid ? null : { field: 'uid', value: owner };
  return owner === uid ? { field: 'staff', value: true } : null;
}

async function send(env, token) {
  const base = env.FCM_BASE || 'https://fcm.googleapis.com/v1';
  const res = await fetch(`${base}/projects/${env.FIREBASE_PROJECT_ID}/messages:send`, { method: 'POST', headers: { Authorization: `Bearer ${await accessToken(env)}`, 'Content-Type': 'application/json' },
    body: JSON.stringify({ message: { token, data: { check: '1' }, android: { priority: 'HIGH', ttl: '86400s', collapse_key: 'check' } } }) });
  if (res.ok) { await res.body?.cancel(); return 'sent'; }
  const status = (await res.json().catch(() => null))?.error?.details?.find((d) => d.errorCode)?.errorCode;
  if (res.status === 404 || status === 'UNREGISTERED') return 'gone'; // đã gỡ app
  console.error('fcm', res.status, status); return 'failed';
}

export async function notify(request, env) {
  const headers = { 'Cache-Control': 'no-store', ...cors(request) }, reply = (data, status = 200) => Response.json(data, { status, headers });
  if (request.method === 'OPTIONS') return new Response(null, { status: 204, headers });
  if (request.method !== 'POST') return reply({ error: 'Không có đường dẫn này.' }, 404);
  try {
    if (!env.FIREBASE_SERVICE_ACCOUNT) return reply({ error: 'Máy chủ chưa có khoá tài khoản dịch vụ Firebase.' }, 503);
    const token = /^Bearer (.+)$/.exec(request.headers.get('authorization') || '')?.[1];
    const uid = token && await verifyFirebaseToken(token, env.FIREBASE_PROJECT_ID, env.JWKS_URL || undefined);
    if (!uid) return reply({ error: 'Bạn cần đăng nhập.' }, 401);
    const raw = await request.text(), b = raw.length <= 300 ? JSON.parse(raw || '{}') : {};
    const body = /^(DH|YC|TN)\d{3,7}$/.test(b.order || '') ? { order: b.order } : /^[\w-]{1,128}$/.test(b.contact || '') ? { contact: b.contact } : null;
    if (!body) return reply({ error: 'Thiếu mã đơn hoặc mã khách.' }, 400);
    const db = firestore(env), [me, doc] = await Promise.all([db.get(`users/${uid}`), db.get(body.order ? `orders/${body.order}` : `contacts/${body.contact}`)]);
    const to = doc && target(uid, ['ADMIN', 'STAFF'].includes(me?.data.role), body, doc.data, Date.now());
    if (!to) return reply({ error: 'Không có gì mới để báo.' }, 403);
    const devices = await db.find('pushTokens', to.field, to.value, 20), done = await Promise.all(devices.map(async (d) => [d, await send(env, d)]));
    const gone = done.filter((x) => x[1] === 'gone').map((x) => x[0]);
    if (gone.length) await db.remove(gone.map((d) => `pushTokens/${d}`));
    return reply({ sent: done.filter((x) => x[1] === 'sent').length });
  } catch (e) {
    console.error(e); return reply({ error: 'Máy chủ gặp lỗi, thông báo sẽ tới chậm hơn.' }, e.status || (e instanceof SyntaxError ? 400 : 500));
  }
}
