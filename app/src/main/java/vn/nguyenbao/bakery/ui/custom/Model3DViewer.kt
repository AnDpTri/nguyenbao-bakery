package vn.nguyenbao.bakery.ui.custom

import android.annotation.SuppressLint
import android.graphics.Color
import android.view.MotionEvent
import android.view.ViewGroup
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.webkit.WebViewAssetLoader
import java.io.File
import vn.nguyenbao.bakery.ui.season.SeasonFx

/**
 * Trình xem mô hình 3D thật (file GLB do dịch vụ ảnh→3D như Tripo trả về).
 *
 * Hiệu năng:
 * - Thư viện <model-viewer> và bộ giải nén meshopt nằm sẵn trong app (assets/viewer), không tải CDN mỗi lần mở.
 * - Nhận nhiều mức chi tiết (ít → nhiều tam giác), mức cuối là bản gốc giữ nguyên lưới và ảnh bề mặt.
 *   Đo FPS liên tục (5 giây một lần) trong lúc xem: hai lần liền còn dư sức (≥ 45 FPS) thì tăng một mức,
 *   tới bản gốc; giật (< 24 FPS) thì giảm một mức. Mức vừa bị hạ được thử lại sau 30 giây.
 *   Mức hợp với máy được nhớ lại (localStorage) để lần sau mở thẳng mức đó.
 * - WebView tạm dừng khi app chạy nền và được huỷ khi rời màn hình.
 *
 * @param levels các file .glb trong thư mục files của app, xếp từ ít đến nhiều tam giác
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun Model3DViewerUrls(srcs: List<String>, modifier: Modifier = Modifier, background: String = "#FFFDF9") {
    val key = srcs.joinToString("|")
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val holder = remember { arrayOfNulls<WebView>(1) }
    // Đang xem 3D thì tạm dừng tuyết và banner chuyển động để GPU dành cho mô hình
    DisposableEffect(Unit) {
        SeasonFx.pauseCount++
        onDispose { SeasonFx.pauseCount-- }
    }
    DisposableEffect(lifecycle) {
        val obs = LifecycleEventObserver { _, e ->
            when (e) {
                Lifecycle.Event.ON_PAUSE -> holder[0]?.onPause()
                Lifecycle.Event.ON_RESUME -> holder[0]?.onResume()
                else -> Unit
            }
        }
        lifecycle.addObserver(obs)
        onDispose {
            lifecycle.removeObserver(obs)
            holder[0]?.apply { stopLoading(); destroy() }
            holder[0] = null
        }
    }
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            val loader = WebViewAssetLoader.Builder()
                .addPathHandler("/files/", WebViewAssetLoader.InternalStoragePathHandler(ctx, ctx.filesDir))
                .addPathHandler("/cache/", CacheModelsHandler(File(ctx.cacheDir, "models")))
                .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(ctx))
                .build()
            WebView(ctx).apply {
                // WebView phải có kích thước cụ thể, nếu không trang bên trong có chiều cao 0
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.allowFileAccess = false
                setBackgroundColor(Color.parseColor(background))
                webViewClient = object : WebViewClient() {
                    override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
                        loader.shouldInterceptRequest(request.url)
                }
                // Giữ trọn thao tác chạm cho mô hình: không để danh sách cuộn bên ngoài cướp cú vuốt giữa chừng
                setOnTouchListener { v, e ->
                    when (e.actionMasked) {
                        MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE ->
                            v.parent?.requestDisallowInterceptTouchEvent(true)
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                            v.parent?.requestDisallowInterceptTouchEvent(false)
                    }
                    false
                }
                tag = key
                holder[0] = this
                loadDataWithBaseURL(BASE, html(srcs, background), "text/html", "utf-8", null)
            }
        },
        update = { web ->
            if (web.tag != key) {
                web.tag = key
                web.loadDataWithBaseURL(BASE, html(srcs, background), "text/html", "utf-8", null)
            }
        },
    )
}

/** File mô hình trong máy (cache hoặc files của app), xếp từ nhẹ đến nặng. */
@Composable
fun Model3DViewer(levels: List<File>, modifier: Modifier = Modifier, background: String = "#FFFDF9") {
    val ctx = LocalContext.current
    Model3DViewerUrls(levels.map { f ->
        val (root, prefix) = if (f.canonicalPath.startsWith(ctx.cacheDir.canonicalPath)) ctx.cacheDir to "cache" else ctx.filesDir to "files"
        val rel = f.canonicalFile.relativeTo(root.canonicalFile).path.replace(File.separatorChar, '/')
        "${BASE}$prefix/$rel?v=${f.lastModified()}" // ?v= để luôn tải bản mới khi file được thay
    }, modifier, background)
}

/** Đường dẫn tới file mô hình đóng gói sẵn trong app (assets/models/...). */
fun assetModelUrl(name: String) = "${BASE}assets/models/$name"

/** Một file duy nhất (mô hình cũ, chưa có nhiều mức chi tiết). */
@Composable
fun Model3DViewer(modelFile: File, modifier: Modifier = Modifier, background: String = "#FFFDF9") =
    Model3DViewer(listOf(modelFile), modifier, background)

/** Nền trong: bánh đứng thẳng trên giao diện phía dưới, lời hướng dẫn do màn đó tự ghi */
const val CLEAR = "#00000000"

internal const val BASE = "https://appassets.androidplatform.net/"

/**
 * Đọc mô hình của khách trong cache/models (bộ đọc có sẵn của WebView không cho mở thư mục cache).
 * Chỉ trả file .glb nằm đúng trong thư mục đó, chặn đường dẫn ../ đi ra ngoài.
 */
private class CacheModelsHandler(private val dir: File) : WebViewAssetLoader.PathHandler {
    override fun handle(path: String): WebResourceResponse? {
        val rel = path.removePrefix("models/")
        val f = File(dir, rel).canonicalFile
        if (!f.path.startsWith(dir.canonicalPath + File.separator) || !f.isFile || !f.name.endsWith(".glb")) return null
        return WebResourceResponse("model/gltf-binary", null, f.inputStream())
    }
}

private fun html(urls: List<String>, bg: String): String {
    val srcs = urls.joinToString(",") { "'" + it.replace("'", "%27") + "'" }
    return """
        <!doctype html><html><head><meta name="viewport" content="width=device-width,initial-scale=1">
        <script>
          // Màn điện thoại có mật độ điểm ảnh rất cao (DPR 2,6–3,5): vẽ PBR ở đủ độ phân giải đó tốn GPU mà mắt
          // không phân biệt được. Giới hạn ở 2, model-viewer vẫn tự hạ thêm (tới 0,5) khi máy đuối.
          // Khi đã ở bản gốc mà máy vẫn dư sức, nới giới hạn lên đúng độ nét gốc của màn hình (window.__dprCap).
          window.__realDpr = window.devicePixelRatio || 1;
          window.__dprCap = 2;
          try { Object.defineProperty(window, 'devicePixelRatio', { get: () => Math.min(window.__realDpr, window.__dprCap), configurable: true }); } catch (e) {}
          self.ModelViewerElement = self.ModelViewerElement || {};
          self.ModelViewerElement.minimumRenderScale = 0.5;
          // File GLB nén bằng meshopt: bộ giải nén nằm sẵn trong app
          self.ModelViewerElement.meshoptDecoderLocation = '${BASE}assets/viewer/meshopt_decoder.js';
        </script>
        <script type="module" src="${BASE}assets/viewer/model-viewer.min.js"></script>
        <style>
          html,body{margin:0;height:100%;background:$bg;font-family:sans-serif;overflow:hidden}
          model-viewer{position:fixed;inset:0;width:100vw;height:100vh;display:block;--poster-color:transparent;--progress-bar-color:${if (bg == CLEAR) "transparent" else "#B8925A"}}
          .hint{position:fixed;bottom:2px;width:100%;text-align:center;color:#75655A;font-size:12px;pointer-events:none}
        </style></head><body>
        <model-viewer alt="Mô hình 3D chiếc bánh" camera-controls auto-rotate auto-rotate-delay="800"
          rotation-per-second="18deg" shadow-intensity="0.8" shadow-softness="1" tone-mapping="neutral" exposure="1.12"
          environment-image="neutral" camera-orbit="30deg 70deg auto" interaction-prompt="none" touch-action="none">
        </model-viewer>
        ${if (bg == CLEAR) "" else "<div class=\"hint\">Kéo để xoay · chụm hai ngón để phóng to</div>"}
        <script>
          const LEVELS = [$srcs];
          // Tự tăng/giảm chi tiết theo hiệu năng, đo liên tục trong lúc xem.
          // Mức cao nhất là bản gốc không bỏ chi tiết.
          const UP_FPS = 45, FAST_FPS = 90, DOWN_FPS = 24, SAMPLE_MS = 1200, EVERY_MS = 3000, RETRY_MS = 30000;
          const mv = document.querySelector('model-viewer');
          // Mức đã hợp với máy ở lần trước (0 = nhẹ nhất) để mở thẳng mức đó
          let level = Math.min(Number(localStorage.getItem('mv-lod') ?? 0) || 0, LEVELS.length - 1);
          let goodRuns = 0, badRuns = 0, ready = false, busy = false, t0Load = 0;
          // Lúc đang chạm/vuốt thì số đo FPS không phản ánh sức máy: bỏ qua lần đo đó
          let touching = false, touchedAt = 0;
          addEventListener('pointerdown', () => { touching = true; touchedAt = performance.now(); }, true);
          addEventListener('pointerup', () => { touching = false; touchedAt = performance.now(); }, true);
          addEventListener('pointercancel', () => { touching = false; touchedAt = performance.now(); }, true);
          const heavyUntil = {}; // mức vừa bị hạ: chờ một lúc mới thử lại

          function setLevel(i) {
            if (i === level && mv.src) return;
            level = i; ready = false; goodRuns = 0; badRuns = 0;
            const orbit = mv.loaded && mv.getCameraOrbit ? mv.getCameraOrbit().toString() : null;
            t0Load = performance.now();
            mv.src = LEVELS[i];
            if (orbit) mv.cameraOrbit = orbit; // đổi mức mà không nhảy góc nhìn
            localStorage.setItem('mv-lod', i);
          }

          // Đo FPS bằng requestAnimationFrame trong lúc mô hình đang quay
          function sample() {
            if (busy || !ready || document.hidden) return;
            busy = true;
            let frames = 0; const t0 = performance.now();
            function tick(now) {
              frames++;
              if (now - t0 < SAMPLE_MS) return requestAnimationFrame(tick);
              busy = false;
              if (touching || touchedAt > t0 - 500) return; // có chạm trong lúc đo: bỏ
              const fps = frames * 1000 / (now - t0);
              console.log('MV lod=' + level + '/' + (LEVELS.length - 1) + ' fps=' + fps.toFixed(0));
              if (fps < DOWN_FPS && level > 0) {
                // Phải tụt hai lần liền mới hạ, tránh hạ nhầm vì một lần giật thoáng qua
                if (++badRuns >= 2) {
                  if (window.__dprCap > 2) { window.__dprCap = 2; dispatchEvent(new Event('resize')); badRuns = 0; console.log('MV dpr -> 2'); }
                  else { heavyUntil[level] = Date.now() + RETRY_MS; setLevel(level - 1); }
                }
              } else if (fps >= UP_FPS && level < LEVELS.length - 1) {
                // Dư sức nhiều (≥ 90 FPS) thì lên luôn, không thì chờ hai lần đo tốt liền
                if ((fps >= FAST_FPS || ++goodRuns >= 2) && !(heavyUntil[level + 1] > Date.now())) setLevel(level + 1);
              } else if (fps >= UP_FPS && level === LEVELS.length - 1 && window.__dprCap < window.__realDpr) {
                // Đã ở bản gốc mà còn dư: vẽ ở đúng độ nét gốc của màn hình
                if (fps >= FAST_FPS || ++goodRuns >= 2) {
                  window.__dprCap = window.__realDpr; goodRuns = 0;
                  dispatchEvent(new Event('resize'));
                  console.log('MV dpr -> ' + window.__realDpr);
                }
              } else {
                goodRuns = 0;
              }
              if (fps >= DOWN_FPS) badRuns = 0;
            }
            requestAnimationFrame(tick);
          }

          mv.addEventListener('load', () => {
            console.log('MV loaded lod=' + level + ' in ' + Math.round(performance.now() - t0Load) + 'ms');
            setTimeout(() => { ready = true; sample(); }, 600); // đợi một chút cho ổn định rồi đo ngay
          });
          mv.addEventListener('render-scale', e => console.log('MV render-scale ' + JSON.stringify(e.detail)));
          // Tự xoay 2 vòng (40 giây) rồi dừng để máy không vẽ liên tục; khách chạm vào là xoay tay như thường
          setTimeout(() => mv.removeAttribute('auto-rotate'), 40000);
          setInterval(sample, EVERY_MS);
          mv.addEventListener('error', e => {
            console.log('MV error ' + JSON.stringify(e.detail));
            if (level > 0) { heavyUntil[level] = Date.now() + RETRY_MS * 10; setLevel(level - 1); } // mức nặng lỗi (thiếu bộ nhớ) thì lùi lại
          });
          // Đo FPS nền (chưa có mô hình) để biết chỗ nghẽn là mô hình hay WebView
          (function(){ let n=0; const t0=performance.now(); function f(now){ n++; if(now-t0<1500) requestAnimationFrame(f); else console.log('MV base fps=' + (n*1000/(now-t0)).toFixed(0)); } requestAnimationFrame(f); })();
          // Bản gốc để trên Hosting: kiểm tra có file chưa, chưa có thì bỏ mức đó thay vì tải hỏng rồi lùi lại
          const last = LEVELS[LEVELS.length - 1];
          if (LEVELS.length > 1 && last.startsWith('http') && !last.startsWith('${BASE}')) {
            fetch(last, { method: 'HEAD' }).then(r => { if (!r.ok) LEVELS.pop(); }).catch(() => LEVELS.pop());
          }
          if (level > LEVELS.length - 1) level = LEVELS.length - 1;
          setLevel(level);
        </script>
        </body></html>
    """.trimIndent()
}
