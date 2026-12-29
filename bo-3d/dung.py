"""Dựng ảnh bánh. Ví dụ: python bo-3d/dung.py bow a-ngang a-doc   |   python bo-3d/dung.py --do bow
Mở trang dung.html bằng Edge ẩn, giữ khung thô ở bo-3d/.tho/ rồi nén WebP vào web-khach/public/banh/. Chỉ nén lại: python bo-3d/dung.py --nen bow a-ngang."""
import http.server, json, os, shutil, subprocess, sys, tempfile, threading, time, urllib.parse, urllib.request
import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__)); WEB = os.path.join(HERE, '..', 'web-khach'); OUT = os.path.join(WEB, 'public', 'banh')
EDGE = next(p for p in (r'C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe', r'C:\Program Files\Microsoft\Edge\Application\msedge.exe') if os.path.exists(p))
RAW = os.path.join(HERE, '.tho')
# Chất lượng (màu, độ trong). Độ trong phải 100: thấp hơn thì bóng đổ bị bậc.
Q = {'b-den': (66, 100), 'a-ngang': (70, 100), 'a-doc': (56, 80)}; Q0 = (76, 100)
done, result, total = threading.Event(), {}, {}

class Save(http.server.BaseHTTPRequestHandler):
    def do_OPTIONS(self): self.reply()
    def reply(self):
        self.send_response(200); self.send_header('Access-Control-Allow-Origin', '*'); self.send_header('Access-Control-Allow-Headers', '*'); self.send_header('Content-Length', '0'); self.end_headers()
    def log_message(self, *a): pass
    def do_POST(self):
        body = self.rfile.read(int(self.headers['Content-Length'])); u = urllib.parse.urlparse(self.path)
        if u.path == '/xong': result['v'] = json.loads(body); self.reply(); done.set(); return
        cake, job, i = u.path.strip('/').split('/'); q = urllib.parse.parse_qs(u.query)
        im = Image.frombytes('RGBA', (int(q['w'][0]), int(q['h'][0])), body).transpose(Image.Transpose.FLIP_TOP_BOTTOM)
        d = os.path.join(RAW, cake, job); os.makedirs(d, exist_ok=True); im.save(os.path.join(d, f'{int(i):02d}.png'), compress_level=1); self.reply()

def box(x, r):
    for ax in (0, 1):
        c = np.cumsum(np.pad(x, [(r + 1, r) if i == ax else (0, 0) for i in (0, 1)], mode='edge'), axis=ax, dtype=np.float64); n = c.shape[ax]
        x = ((np.take(c, range(2 * r + 1, n), ax) - np.take(c, range(0, n - 2 * r - 1), ax)) / (2 * r + 1)).astype(np.float32)
    return x

def soften(im):
    """Phần bóng rất nhạt ở xa hay bị gợn: làm nhoè riêng phần đó, giữ nguyên bánh và bóng đậm sát chân bánh."""
    p = np.asarray(im).astype(np.float32); al = p[..., 3]; shade = (p[..., :3].sum(2) < 4) & (al < 250); m = shade.astype(np.float32)
    blur = lambda x: box(box(x, im.height // 40), im.height // 40)
    soft = blur(al * m) / np.maximum(blur(m), .05); k = np.clip((46 - al) / 30, 0, 1) * m
    out = al * (1 - k) + soft * k; out = np.where(out < 1.2, 0, out)
    return Image.fromarray(np.clip(out + .5, 0, 255).astype(np.uint8))

def pack(cake, job):
    src, d = os.path.join(RAW, cake, job), os.path.join(OUT, cake, job); shutil.rmtree(d, ignore_errors=True); os.makedirs(d); n = b = 0; q, a = Q.get(job, Q0)
    for x in sorted(os.listdir(src)):
        im = Image.open(os.path.join(src, x)); r, g, bl, al = im.split()
        im.putalpha(soften(im))
        f = os.path.join(d, x.replace('png', 'webp')); im.save(f, quality=q, alpha_quality=a, method=4); n += 1; b += os.path.getsize(f)
    if job.startswith('xoay-'):
        im = Image.open(os.path.join(src, '00.png')); im.resize((192, 160), Image.Resampling.LANCZOS).save(os.path.join(OUT, cake, job.replace('xoay-', 'nho-') + '.webp'), quality=80)
    total[job] = [n, b]

def up():
    try: urllib.request.urlopen('http://localhost:5180/dung.html', timeout=2); return True
    except OSError: return False

def main():
    args = sys.argv[1:]; measure = '--do' in args; only = '--nen' in args; args = [a for a in args if not a.startswith('--')]; cake, jobs = args[0], args[1:]
    if only:
        for j in jobs: pack(cake, j)
        return print({k: f'{n} khung, {b // 1024} KB' for k, (n, b) in total.items()})
    import socket
    if socket.socket().connect_ex(('127.0.0.1', 8941)) == 0: sys.exit('Đang có một lượt dựng khác chạy')
    srv = http.server.ThreadingHTTPServer(('127.0.0.1', 8941), Save); threading.Thread(target=srv.serve_forever, daemon=True).start()
    vite = None if up() else subprocess.Popen(['node', 'node_modules/vite/bin/vite.js'], cwd=WEB, stdout=subprocess.DEVNULL)
    while not up():
        if vite and vite.poll() is not None: sys.exit('Vite không chạy được')
        time.sleep(.3)
    for j in jobs: shutil.rmtree(os.path.join(RAW, cake, j), ignore_errors=True)
    prof = tempfile.mkdtemp(); t0 = time.time()
    url = f'http://localhost:5180/dung.html?banh={cake}&' + ('do=1' if measure else 'viec=' + ','.join(jobs))
    edge = subprocess.Popen([EDGE, '--headless=new', '--enable-gpu', '--use-angle=d3d11', '--no-first-run', f'--user-data-dir={prof}', '--window-size=800,600', url], stderr=subprocess.DEVNULL)
    ok = done.wait(540); edge.terminate(); edge.wait()
    if vite: vite.terminate()
    time.sleep(.5); shutil.rmtree(prof, ignore_errors=True)
    if result.get('v') == 'ok':
        for j in jobs: pack(cake, j)
    print(json.dumps(result.get('v', 'quá giờ'), ensure_ascii=False)); print(f'{time.time() - t0:.0f}s', {k: f'{n} khung, {b // 1024} KB' for k, (n, b) in total.items()})
    sys.exit(0 if ok and result.get('v') == 'ok' or measure else 1)
main()
