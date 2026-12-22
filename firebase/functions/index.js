/**
 * Nguyên Bảo Bakery · Cloud Functions
 * Dựng mô hình 3D từ ảnh bánh (giống quy trình LayerZ: ảnh AI → Tripo → nén GLB).
 *
 * startCake3D({ imageBase64 })  → { taskId }
 * cake3DStatus({ taskId })      → { status: running|success|failed, progress, path?, message? }
 *
 * Khoá Tripo nằm trong Secret Manager (TRIPO_API_KEY), không bao giờ có trong APK.
 */
const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { defineSecret } = require("firebase-functions/params");
const { setGlobalOptions } = require("firebase-functions/v2");
const admin = require("firebase-admin");

admin.initializeApp();
setGlobalOptions({ region: "asia-southeast1", maxInstances: 5 });

const TRIPO_API_KEY = defineSecret("TRIPO_API_KEY");
const TRIPO = "https://openapi.tripo3d.ai/v3";
// Bản mô hình Tripo: v3.1-20260211 (mặc định, ~0,30 USD, nhanh) hoặc v3.5-20261108 (~0,40 USD). Đổi trong functions/.env
const MODEL_VERSION = process.env.TRIPO_MODEL || "v3.1-20260211";
// Hạn mức mỗi khách/ngày. Đang phát triển: tắt (0 = không giới hạn).
// Khi phát hành thật: đặt biến môi trường DAILY_LIMIT=5 trong functions/.env rồi deploy lại.
const DAILY_LIMIT = Number(process.env.DAILY_LIMIT || 0);
const MAX_IMAGE_BYTES = 4 * 1024 * 1024;

const db = () => admin.firestore();

async function tripo(path, init = {}) {
  const res = await fetch(TRIPO + path, {
    ...init,
    headers: { Authorization: `Bearer ${TRIPO_API_KEY.value()}`, ...(init.headers || {}) },
  });
  const body = await res.json().catch(() => ({}));
  if (!res.ok || body.code !== 0) {
    const code = body.code;
    if (code === 2010) throw new HttpsError("resource-exhausted", "Tài khoản dựng 3D của tiệm đã hết tiền.");
    if (res.status === 429) throw new HttpsError("resource-exhausted", "Đang có nhiều yêu cầu dựng 3D, bạn thử lại sau ít phút.");
    console.error("Tripo lỗi", res.status, JSON.stringify(body));
    throw new HttpsError("unavailable", "Không gọi được dịch vụ dựng 3D.");
  }
  return body.data;
}

async function isAdmin(uid) {
  const u = await db().doc(`users/${uid}`).get();
  return u.exists && u.get("role") === "ADMIN";
}

/** Giữ một lượt trong hạn mức ngày; trả lỗi nếu đã hết. */
async function takeQuota(uid) {
  if (!DAILY_LIMIT || await isAdmin(uid)) return;
  const day = new Date(Date.now() + 7 * 3600e3).toISOString().slice(0, 10); // theo giờ Việt Nam
  const ref = db().doc(`model_quota/${uid}_${day}`);
  await db().runTransaction(async (tx) => {
    const n = (await tx.get(ref)).get("count") || 0;
    if (n >= DAILY_LIMIT) throw new HttpsError("resource-exhausted", `Mỗi ngày bạn dựng được tối đa ${DAILY_LIMIT} mô hình 3D.`);
    tx.set(ref, { uid, day, count: n + 1 }, { merge: true });
  });
}

exports.startCake3D = onCall(
  { secrets: [TRIPO_API_KEY], enforceAppCheck: true, timeoutSeconds: 60, memory: "512MiB" },
  async (req) => {
    const uid = req.auth?.uid;
    if (!uid) throw new HttpsError("unauthenticated", "Bạn cần đăng nhập để dựng mô hình 3D.");
    const b64 = req.data?.imageBase64;
    if (typeof b64 !== "string" || b64.length < 1000) throw new HttpsError("invalid-argument", "Thiếu ảnh bánh.");
    const bytes = Buffer.from(b64, "base64");
    if (bytes.length > MAX_IMAGE_BYTES) throw new HttpsError("invalid-argument", "Ảnh quá lớn (tối đa 4 MB).");

    await takeQuota(uid);

    // 1) tải ảnh lên Tripo
    const form = new FormData();
    form.append("file", new Blob([bytes], { type: "image/jpeg" }), "cake.jpg");
    const { file_token } = await tripo("/files", { method: "POST", body: form });

    // 2) tạo việc ảnh → 3D (có màu và chất liệu PBR, căn hướng theo ảnh)
    const task = await tripo("/generation/image-to-model", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        input: file_token, model: MODEL_VERSION,
        texture: true, pbr: true, texture_quality: process.env.TRIPO_TEXTURE || "standard", orientation: "align_image",
      }),
    });
    await db().doc(`model_jobs/${task.task_id}`).set({
      uid, status: "running", createdAt: admin.firestore.FieldValue.serverTimestamp(),
    });
    return { taskId: task.task_id };
  }
);

/**
 * Nén GLB cho điện thoại (giống gltfpack mà LayerZ dùng):
 * - giảm lưới còn khoảng MAX_TRIANGLES tam giác (Tripo trả về ~1,5 triệu, điện thoại chỉ cần ~150 nghìn)
 * - ảnh bề mặt WebP tối đa 1024px
 * - nén lưới bằng meshopt
 */
const MAX_TRIANGLES = Number(process.env.MAX_TRIANGLES || 150000);
/**
 * Các mức chi tiết cho app tự chọn theo FPS: mở mức nhẹ trước cho nhanh, máy đủ khoẻ thì leo lên tới bản gốc.
 * hi = 0 nghĩa là GIỮ NGUYÊN lưới và ảnh bề mặt gốc của Tripo (chỉ đóng gói lại, không bỏ chi tiết).
 */
const LODS = { lo: 150000, md: 500000, hi: 0 };

function countTriangles(doc) {
  let n = 0;
  for (const mesh of doc.getRoot().listMeshes())
    for (const prim of mesh.listPrimitives()) {
      const idx = prim.getIndices();
      n += (idx ? idx.getCount() : prim.getAttribute("POSITION").getCount()) / 3;
    }
  return n;
}

async function optimizeGlb(input, maxTriangles = MAX_TRIANGLES) {
  const original = !maxTriangles; // bản gốc: không giảm lưới, không thu nhỏ ảnh
  const { NodeIO } = require("@gltf-transform/core");
  const { ALL_EXTENSIONS } = require("@gltf-transform/extensions");
  const { dedup, prune, weld, simplify, resample, textureCompress, meshopt } = require("@gltf-transform/functions");
  const { MeshoptEncoder, MeshoptDecoder, MeshoptSimplifier } = require("meshoptimizer");
  const sharp = require("sharp");
  await Promise.all([MeshoptEncoder.ready, MeshoptDecoder.ready, MeshoptSimplifier.ready]);
  const io = new NodeIO().registerExtensions(ALL_EXTENSIONS).registerDependencies({
    "meshopt.encoder": MeshoptEncoder, "meshopt.decoder": MeshoptDecoder,
  });
  const doc = await io.readBinary(new Uint8Array(input));
  await doc.transform(dedup(), prune(), weld());
  const tris = countTriangles(doc);
  if (!original && tris > maxTriangles) {
    await doc.transform(simplify({ simplifier: MeshoptSimplifier, ratio: maxTriangles / tris, error: 0.002 }));
  }
  // Bản gốc giữ nguyên từng byte ảnh bề mặt (không mã hoá lại); bản nhẹ thu ảnh về 1024px WebP
  const steps = [resample(), prune()];
  if (!original) steps.push(textureCompress({ encoder: sharp, targetFormat: "webp", resize: [1024, 1024], quality: 85 }));
  steps.push(meshopt({ encoder: MeshoptEncoder, level: original ? "high" : "medium" }));
  await doc.transform(...steps);
  return Buffer.from(await io.writeBinary(doc));
}

exports.cake3DStatus = onCall(
  { secrets: [TRIPO_API_KEY], enforceAppCheck: true, timeoutSeconds: 300, memory: "1GiB" },
  async (req) => {
    const uid = req.auth?.uid;
    if (!uid) throw new HttpsError("unauthenticated", "Bạn cần đăng nhập.");
    const taskId = String(req.data?.taskId || "");
    if (!/^[\w-]{6,80}$/.test(taskId)) throw new HttpsError("invalid-argument", "Mã việc không hợp lệ.");
    const jobRef = db().doc(`model_jobs/${taskId}`);
    const job = await jobRef.get();
    if (!job.exists || job.get("uid") !== uid) throw new HttpsError("not-found", "Không tìm thấy mô hình này.");
    if (job.get("status") === "done") return { status: "success", progress: 100, path: job.get("path"), paths: job.get("paths") || null };
    if (job.get("status") === "failed") return { status: "failed", message: job.get("message") };

    const t = await tripo(`/tasks/${taskId}`);
    if (t.status === "failed" || t.status === "cancelled" || t.status === "banned" || t.status === "expired") {
      const message = "Không dựng được mô hình từ ảnh này. Bạn thử tạo ảnh khác.";
      await jobRef.update({ status: "failed", message, tripoError: t.error_message || t.status });
      return { status: "failed", message };
    }
    if (t.status !== "success") return { status: "running", progress: t.progress ?? 0 };

    // Chỉ một lượt gọi được xử lý file; các lượt khác báo đang hoàn tất.
    const claimed = await db().runTransaction(async (tx) => {
      const s = (await tx.get(jobRef)).get("status");
      if (s !== "running") return false;
      tx.update(jobRef, { status: "processing" });
      return true;
    });
    if (!claimed) return { status: "running", progress: 99 };

    try {
      const raw = Buffer.from(await (await fetch(t.output.model_url)).arrayBuffer());
      const bucket = admin.storage().bucket();
      const paths = {};
      let bytes = 0;
      for (const [level, triangles] of Object.entries(LODS)) {
        let glb = raw;
        try { glb = await optimizeGlb(raw, triangles); } catch (e) { console.warn("Nén GLB lỗi, dùng file gốc", level, e); }
        const path = `models/${uid}/${taskId}_${level}.glb`;
        await bucket.file(path).save(glb, { contentType: "model/gltf-binary", resumable: false });
        paths[level] = path; bytes += glb.length;
        if (glb === raw) break; // nén lỗi thì một file gốc là đủ
      }
      await jobRef.update({
        status: "done", path: paths.md || paths.lo, paths, rawBytes: raw.length, bytes,
        cost: t.cost_amount || null, doneAt: admin.firestore.FieldValue.serverTimestamp(),
      });
      return { status: "success", progress: 100, path: paths.md || paths.lo, paths };
    } catch (e) {
      await jobRef.update({ status: "running" }); // cho lượt sau thử lại
      throw e;
    }
  }
);
