/* Các tình huống xấu và bàn phím: node cong-cu/kiem-xau.mjs (chạy sau npm run build) */
import { spawn } from 'node:child_process'
import { mkdtempSync, rmSync } from 'node:fs'
import { tmpdir } from 'node:os'
import { join } from 'node:path'
const wait = ms => new Promise(r => setTimeout(r, ms)), U = 'http://localhost:5181/?kieu='
const web = spawn(process.execPath, ['node_modules/vite/bin/vite.js', 'preview', '--port', '5181', '--strictPort'], { stdio: 'ignore' })
const mo = (cong, them) => { const prof = mkdtempSync(join(tmpdir(), 'xau-')); const p = spawn('C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe', ['--headless=new', '--remote-debugging-port=' + cong, '--no-first-run', '--user-data-dir=' + prof, ...them, 'about:blank'], { stdio: 'ignore' }); return { p, prof, cong } }
async function tab(cong, w = 1366, h = 768) {
  let t; for (let i = 0; i < 60 && !t; i++) { try { t = await (await fetch(`http://127.0.0.1:${cong}/json/new?about:blank`, { method: 'PUT' })).json() } catch { await wait(250) } }
  const ws = new WebSocket(t.webSocketDebuggerUrl), cho = new Map(), url = []; let n = 0; await new Promise(r => ws.onopen = r)
  ws.onmessage = e => { const m = JSON.parse(e.data); if (m.id) { cho.get(m.id)(m.result ?? m.error); cho.delete(m.id) } else if (m.method === 'Network.requestWillBeSent') url.push(m.params.request.url) }
  const send = (method, params = {}) => new Promise(ok => { cho.set(++n, ok); ws.send(JSON.stringify({ id: n, method, params })) })
  const js = async x => (await send('Runtime.evaluate', { expression: x, awaitPromise: true, returnByValue: true })).result?.value
  await send('Page.enable'); await send('Network.enable'); await send('Network.setCacheDisabled', { cacheDisabled: true }); await send('Emulation.setDeviceMetricsOverride', { width: w, height: h, deviceScaleFactor: 1, mobile: false })
  const di = async (k, ms = 2500) => { await send('Page.navigate', { url: U + k }); await wait(ms) }
  const phim = async (key, code) => { for (const type of ['keyDown', 'keyUp']) await send('Input.dispatchKeyEvent', { type, key, code: key, windowsVirtualKeyCode: code, ...type === 'keyDown' && key === 'Enter' ? { text: '\r' } : {} }) }
  return { send, js, di, phim, url, mang: (offline, kb = -1, tre = 0) => send('Network.emulateNetworkConditions', { offline, latency: tre, downloadThroughput: kb, uploadThroughput: kb }) }
}
const tang = `document.querySelector('.xoay')?.dataset.tang`, toi = { a: '1', b: `(scrollTo(0,innerHeight*1.59),1)`, c: `(document.querySelector('#xoay').scrollIntoView(),1)` }
const bam = `document.querySelector('.nut-tron-chu').click()`, chu = `document.querySelector('.xoay-nut').textContent`
const kq = { push: (...x) => x.forEach(y => console.log(y.join(' · '))) }, e1 = mo(9334, []), e2 = mo(9335, ['--disable-3d-apis'])
try {
  await wait(1500)
  for (const k of process.argv[2] ? [process.argv[2]] : ['a', 'b', 'c']) {
    const t = await tab(9334); await t.di(k); await t.js(toi[k]); await wait(800)
    const truoc = t.url.filter(u => /glb|\/song-/.test(u)).length
    await t.mang(false, 1.6e6 / 8, 150); const t0 = Date.now(); await t.js(bam); let kh = 0, so = 0
    for (let i = 0; i < 200 && !so; i++) { const x = await t.js(tang); if (!kh && (x === 'khung' || x === 'song')) kh = Date.now() - t0; if (x === 'song') so = Date.now() - t0; await wait(100) }
    kq.push([k, 'trước khi chạm có tải 3D', truoc], [k, 'chạm tới lúc xoay được (ms, mạng chậm)', kh], [k, 'chạm tới 3D trực tiếp (ms, mạng chậm)', so])
    await t.mang(false); await wait(5000); const ve = await t.js(`new Promise(r=>{let n=0;const g=WebGL2RenderingContext.prototype,o=g.drawElements;g.drawElements=function(...a){n++;return o.apply(this,a)};setTimeout(()=>{g.drawElements=o;r(n)},1500)})`)
    kq.push([k, 'đứng yên 1,5 giây có vẽ lại (số lệnh vẽ)', ve])
    const m = await tab(9334); await m.di(k); await m.js(toi[k]); await wait(800); await m.mang(true); await m.js(bam); await wait(1500)
    kq.push([k, 'mất mạng rồi bấm xoay', await m.js(tang) + ' | ' + await m.js(chu), 'ảnh còn: ' + await m.js(`!!document.querySelector('.xoay img').naturalWidth`)])
    const r = await tab(9334); await r.send('Emulation.setEmulatedMedia', { features: [{ name: 'prefers-reduced-motion', value: 'reduce' }] }); await r.di(k)
    kq.push([k, 'giảm chuyển động', 'canvas cuộn: ' + await r.js(`document.querySelectorAll('canvas.phim').length`), 'khung cuộn đã tải: ' + new Set(r.url.filter(u => /\/(a|b)-\w+\/(?!00)/.test(u))).size, 'có nút xoay: ' + await r.js(`!!document.querySelector('.nut-tron-chu')`), 'ảnh: ' + await r.js(`[...document.querySelectorAll('.a-san img,.b-san img,.xoay img')].some(i=>i.naturalWidth>200)`)])
    const p = await tab(9334); await p.di(k); const qua = []; let mo1 = false
    for (let i = 0; i < 25 && !mo1; i++) { await p.phim('Tab', 9); const x = await p.js(`(()=>{const e=document.activeElement,s=getComputedStyle(e);return (e.textContent||e.ariaLabel||'').trim().slice(0,24)+(s.outlineStyle!=='none'?'':' KHÔNG VIỀN')})()`); qua.push(x); if (x.startsWith('Liên hệ')) { await p.phim('Enter', 13); await wait(200); mo1 = await p.js(`!!document.querySelector('dialog[open]')`) } }
    kq.push([k, 'bàn phím tới Liên hệ', mo1 ? `mở được sau ${qua.length} lần Tab` : 'KHÔNG', qua.filter(x => x.includes('KHÔNG')).join() || 'mọi ô đều có viền'])
    const g = await tab(9335); await g.di(k); await g.js(toi[k]); await wait(800); await g.js(bam); await wait(2500)
    kq.push([k, 'máy không có WebGL', await g.js(tang) + ' | ' + await g.js(chu), 'tải glb: ' + g.url.filter(u => /glb/.test(u)).length])
  }
} finally { for (const e of [e1, e2]) e.p.kill(); web.kill(); await wait(600); for (const e of [e1, e2]) try { rmSync(e.prof, { recursive: true, force: true }) } catch { /* Edge còn giữ */ } }
