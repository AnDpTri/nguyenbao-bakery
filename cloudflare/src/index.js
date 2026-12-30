/**
 * Nguyên Bảo Bakery · máy chủ dựng mô hình 3D (Cloudflare Worker).
 *
 *   App ──ảnh + mã đăng nhập Firebase──▶ Worker ──khoá Tripo──▶ Tripo
 *
 * POST /start            thân là ảnh JPEG/PNG   → { taskId }
 * GET  /status?job=…     → { status: running|success|failed, progress, message? }
 * GET  /model?job=…      → file GLB
 * GET  /check            → { ok } : thử khoá và đường gọi tới Tripo, không dựng gì, không tốn tiền
 *
 * /notify                : báo tức thì cho máy của bên kia, xem notify.js
 * /slip                  : đọc cuộc trao đổi để điền sẵn phiếu chốt, xem slip.js
 * /bank/*                : nhận tin tiền về từ ngân hàng, xem bank.js
 *
 * Khoá Tripo chỉ nằm trong secret TRIPO_API_KEY. Mỗi lần dựng tốn tiền nên có hạn mức theo khách và theo ngày.
 */
import { DurableObject } from 'cloudflare:workers';
import { bank } from './bank.js';
import { notify } from './notify.js';
import { slip } from './slip.js';
import { verifyFirebaseToken, signJob, openJob } from './auth.js';

const MAX_IMAGE = 4 * 1024 * 1024;

class Fail extends Error {
  constructor(status, message, refund = false) { super(message); this.status = status; this.refund = refund; }
}
const reply = (data, status = 200) => Response.json(data, { status, headers: { 'Cache-Control': 'no-store' } });

/** Bộ đếm lượt dựng trong ngày. Một đối tượng duy nhất nên hai yêu cầu cùng lúc không vượt được hạn mức. */
export class Quota extends DurableObject {
  async take(day, uid, userLimit, totalLimit) {
    let d = await this.ctx.storage.get('day');
    if (!d || d.day !== day) d = { day, total: 0, users: {} };
    if (d.total >= totalLimit) return 'total';
    if ((d.users[uid] || 0) >= userLimit) return 'user';
    d.total += 1; d.users[uid] = (d.users[uid] || 0) + 1;
    await this.ctx.storage.put('day', d);
    return 'ok';
  }
  async giveBack(day, uid) {
    const d = await this.ctx.storage.get('day');
    if (!d || d.day !== day || !d.users[uid]) return;
    d.total -= 1; d.users[uid] -= 1;
    await this.ctx.storage.put('day', d);
  }
}

/** Gọi Tripo. Lỗi Tripo trả lời rõ ràng thì hoàn lượt; mất phản hồi thì không, vì việc có thể đã được tạo và tính tiền. */
async function tripo(env, path, init = {}) {
  const base = env.TRIPO_BASE || 'https://openapi.tripo3d.ai/v3';
  const res = await fetch(base + path, { ...init, headers: { ...init.headers, Authorization: `Bearer ${env.TRIPO_API_KEY}` } });
  const body = await res.json().catch(() => null);
  if (res.ok && body?.code === 0) return body.data;
  console.error('Tripo', path.split('?')[0], res.status, body?.code, body?.message);
  if (body?.code === 2010) throw new Fail(503, 'Tài khoản dựng 3D của tiệm đã hết tiền.', true);
  if (res.status === 429) throw new Fail(429, 'Đang có nhiều yêu cầu dựng 3D, bạn thử lại sau ít phút.', true);
  throw new Fail(502, 'Dịch vụ dựng 3D đang gặp lỗi, bạn thử lại sau.', !!body?.code);
}

async function start(request, env, uid) {
  const type = (request.headers.get('content-type') || '').split(';')[0];
  if (type !== 'image/jpeg' && type !== 'image/png') throw new Fail(415, 'Chỉ nhận ảnh JPEG hoặc PNG.');
  if (Number(request.headers.get('content-length') || 0) > MAX_IMAGE) throw new Fail(413, 'Ảnh quá lớn (tối đa 4 MB).');
  const bytes = await request.arrayBuffer();
  if (bytes.byteLength > MAX_IMAGE) throw new Fail(413, 'Ảnh quá lớn (tối đa 4 MB).');
  if (bytes.byteLength < 1000) throw new Fail(400, 'Thiếu ảnh bánh.');
  // Chế độ thử 0 đồng: không dựng mới, trả lại một mô hình đã dựng xong (Tripo giữ kết quả 7 ngày)
  if (env.TEST_TASK_ID) return reply({ taskId: await signJob(env.TRIPO_API_KEY, uid, env.TEST_TASK_ID) });

  const day = new Date(Date.now() + 7 * 3600e3).toISOString().slice(0, 10); // ngày theo giờ Việt Nam
  const quota = env.QUOTA.get(env.QUOTA.idFromName('all'));
  const took = await quota.take(day, uid, Number(env.USER_DAILY_LIMIT), Number(env.TOTAL_DAILY_LIMIT));
  if (took === 'user') throw new Fail(429, `Mỗi ngày bạn dựng được tối đa ${env.USER_DAILY_LIMIT} mô hình 3D.`);
  if (took === 'total') throw new Fail(429, 'Hôm nay tiệm đã hết lượt dựng 3D, bạn quay lại vào ngày mai.');

  let creating = false;
  try {
    const form = new FormData();
    form.append('file', new Blob([bytes], { type }), type === 'image/png' ? 'cake.png' : 'cake.jpg');
    const { file_token } = await tripo(env, '/files', { method: 'POST', body: form });
    const spec = {
      input: file_token, model: env.TRIPO_MODEL, texture: true, pbr: true,
      texture_quality: env.TRIPO_TEXTURE, orientation: 'align_image',
      compress: 'geometry', // nén lưới meshopt, trình xem trong app có sẵn bộ giải nén
    };
    if (Number(env.FACE_LIMIT) > 0) spec.face_limit = Number(env.FACE_LIMIT);
    creating = true;
    const task = await tripo(env, '/generation/image-to-model', {
      method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(spec),
    });
    return reply({ taskId: await signJob(env.TRIPO_API_KEY, uid, task.task_id) });
  } catch (e) {
    if (!creating || e.refund) await quota.giveBack(day, uid);
    throw e;
  }
}

async function task(env, uid, job) {
  const id = await openJob(env.TRIPO_API_KEY, uid, job);
  if (!id) throw new Fail(404, 'Không tìm thấy mô hình này.');
  return tripo(env, `/tasks/${id}`);
}

async function status(env, uid, job) {
  const t = await task(env, uid, job);
  if (t.status === 'success') return reply({ status: 'success', progress: 100 });
  if (['failed', 'cancelled', 'banned', 'expired'].includes(t.status)) {
    console.warn('Tripo không dựng được', t.status, t.error_message);
    return reply({ status: 'failed', message: 'Không dựng được mô hình từ ảnh này. Bạn thử ảnh khác, chụp rõ cả chiếc bánh.' });
  }
  return reply({ status: 'running', progress: t.progress ?? 0 });
}

async function model(env, uid, job) {
  const url = (await task(env, uid, job)).output?.model_url;
  if (!url) throw new Fail(404, 'Mô hình chưa xong hoặc đã hết hạn.');
  const file = await fetch(url);
  if (!file.ok) throw new Fail(502, 'Chưa tải được mô hình 3D.');
  const headers = { 'Content-Type': 'model/gltf-binary', 'Cache-Control': 'private, no-store' };
  const size = file.headers.get('content-length');
  if (size) headers['Content-Length'] = size;
  return new Response(file.body, { headers });
}

let checked = { at: 0 };
/** Hỏi số dư Tripo (miễn phí). Ai cũng gọi được nên chỉ trả lời thông hay không, và nhớ kết quả 1 phút. */
async function check(env) {
  if (Date.now() - checked.at > 60_000) {
    const { balance } = await tripo(env, '/account/balance');
    checked = { at: Date.now(), ok: true, enoughForOneModel: balance >= 30 };
  }
  return reply({ ok: checked.ok, enoughForOneModel: checked.enoughForOneModel, testMode: !!env.TEST_TASK_ID });
}

export default {
  async fetch(request, env) {
    const url = new URL(request.url), route = `${request.method} ${url.pathname}`;
    if (url.pathname === '/notify') return notify(request, env);
    if (url.pathname === '/slip') return slip(request, env);
    if (url.pathname.startsWith('/bank/')) return bank(request, env, url);
    try {
      if (!['POST /start', 'GET /status', 'GET /model', 'GET /check'].includes(route)) throw new Fail(404, 'Không có đường dẫn này.');
      if (!env.TRIPO_API_KEY) throw new Fail(503, 'Máy chủ dựng 3D chưa được bật.');
      if (route === 'GET /check') return await check(env);
      const token = /^Bearer (.+)$/.exec(request.headers.get('authorization') || '')?.[1];
      const uid = token && await verifyFirebaseToken(token, env.FIREBASE_PROJECT_ID, env.JWKS_URL || undefined);
      if (!uid) throw new Fail(401, 'Bạn cần đăng nhập để dựng mô hình 3D.');
      if (route === 'POST /start') return await start(request, env, uid);
      const job = url.searchParams.get('job');
      return route === 'GET /status' ? await status(env, uid, job) : await model(env, uid, job);
    } catch (e) {
      if (!(e instanceof Fail)) console.error(e);
      return reply({ error: e instanceof Fail ? e.message : 'Máy chủ dựng 3D gặp lỗi, bạn thử lại sau.' }, e.status || 500);
    }
  },
};
