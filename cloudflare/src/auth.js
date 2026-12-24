/** Kiểm tra mã đăng nhập Firebase (ID token) bằng khoá công khai của Google, không cần tài khoản dịch vụ. */
const JWKS_URL = 'https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com';
let cache = { url: '', keys: [], until: 0 };

const fromB64Url = (s) => Uint8Array.from(atob(s.replace(/-/g, '+').replace(/_/g, '/')), (c) => c.charCodeAt(0));
const json = (part) => JSON.parse(new TextDecoder().decode(fromB64Url(part)));

async function loadKeys(url, force) {
  if (!force && cache.url === url && Date.now() < cache.until) return cache.keys;
  const res = await fetch(url);
  if (!res.ok) throw new Error('jwks ' + res.status);
  const age = Number(/max-age=(\d+)/.exec(res.headers.get('cache-control') || '')?.[1] || 3600);
  cache = { url, keys: (await res.json()).keys, until: Date.now() + age * 1000 };
  return cache.keys;
}

/** Trả về uid nếu mã hợp lệ, null nếu không. */
export async function verifyFirebaseToken(token, projectId, jwksUrl = JWKS_URL) {
  try {
    const parts = token.split('.');
    if (parts.length !== 3) return null;
    const head = json(parts[0]), body = json(parts[1]), now = Math.floor(Date.now() / 1000);
    if (head.alg !== 'RS256' || !head.kid) return null;
    if (body.aud !== projectId || body.iss !== `https://securetoken.google.com/${projectId}`) return null;
    if (!body.sub || !(body.exp > now) || !(body.iat <= now + 300)) return null;
    const find = (keys) => keys.find((k) => k.kid === head.kid);
    const jwk = find(await loadKeys(jwksUrl)) || find(await loadKeys(jwksUrl, true)); // Google vừa đổi khoá thì tải lại
    if (!jwk) return null;
    const key = await crypto.subtle.importKey('jwk', jwk, { name: 'RSASSA-PKCS1-v1_5', hash: 'SHA-256' }, false, ['verify']);
    const ok = await crypto.subtle.verify('RSASSA-PKCS1-v1_5', key, fromB64Url(parts[2]), new TextEncoder().encode(parts[0] + '.' + parts[1]));
    return ok ? body.sub : null;
  } catch (e) {
    console.warn('token không hợp lệ:', e.message);
    return null;
  }
}

async function hmac(secret, text) {
  const key = await crypto.subtle.importKey('raw', new TextEncoder().encode('job:' + secret), { name: 'HMAC', hash: 'SHA-256' }, false, ['sign']);
  const sig = new Uint8Array(await crypto.subtle.sign('HMAC', key, new TextEncoder().encode(text)));
  return [...sig].map((b) => b.toString(16).padStart(2, '0')).join('');
}

/** Mã việc trả cho app = mã Tripo + chữ ký theo uid, nên khách này không xem được mô hình của khách khác. */
export const signJob = async (secret, uid, taskId) => `${taskId}.${await hmac(secret, `${uid}|${taskId}`)}`;

export async function openJob(secret, uid, job) {
  const m = /^([\w-]{6,100})\.([0-9a-f]{64})$/.exec(job || '');
  if (!m) return null;
  const want = await hmac(secret, `${uid}|${m[1]}`);
  let diff = 0;
  for (let i = 0; i < want.length; i++) diff |= want.charCodeAt(i) ^ m[2].charCodeAt(i);
  return diff === 0 ? m[1] : null;
}
