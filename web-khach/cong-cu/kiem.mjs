/*
 * Cổng kiểm trang chủ, chạy trên bản build:  npm run build && node cong-cu/kiem.mjs <thư mục ảnh>
 * Tự mở `vite preview` và Edge ẩn. Mạng giả lập: 1,6 Mb/giây, trễ 150 ms, máy chậm 4 lần (mức "Slow 4G" của Lighthouse), không bộ nhớ đệm.
 */
import { spawn } from 'node:child_process'
import { mkdirSync, mkdtempSync, rmSync, writeFileSync } from 'node:fs'
import { tmpdir } from 'node:os'
import { join } from 'node:path'

const out = process.argv[2] ?? 'anh-kiem', only = process.argv[3], URL0 = 'http://localhost:5181/'
mkdirSync(out, { recursive: true })
const wait = ms => new Promise(r => setTimeout(r, ms))
const web = spawn(process.execPath, ['node_modules/vite/bin/vite.js', 'preview', '--port', '5181', '--strictPort'], { stdio: 'ignore' })
const prof = mkdtempSync(join(tmpdir(), 'kiem-'))
const edge = spawn('C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe', ['--headless=new', '--remote-debugging-port=9333', '--no-first-run', '--hide-scrollbars', '--user-data-dir=' + prof, 'about:blank'], { stdio: 'ignore' })

async function tab() {
  for (let i = 0; i < 60; i++) { try { const t = await (await fetch('http://127.0.0.1:9333/json/new?about:blank', { method: 'PUT' })).json(); return connect(t) } catch { await wait(250) } }
  throw Error('Không mở được Edge')
}
function connect(t) {
  const ws = new WebSocket(t.webSocketDebuggerUrl), cho = new Map(), nghe = []; let n = 0
  ws.onmessage = e => { const m = JSON.parse(e.data); if (m.id) { const [ok, no] = cho.get(m.id); cho.delete(m.id); m.error ? no(Error(m.error.message)) : ok(m.result) } else nghe.forEach(f => f(m)) }
  const send = (method, params = {}) => new Promise((ok, no) => { cho.set(++n, [ok, no]); ws.send(JSON.stringify({ id: n, method, params })) })
  const js = async (expression) => { const r = await send('Runtime.evaluate', { expression, awaitPromise: true, returnByValue: true }); if (r.exceptionDetails) throw Error(r.exceptionDetails.exception?.description ?? 'lỗi js'); return r.result.value }
  return new Promise(ok => ws.onopen = () => ok({ send, js, nghe, dong: () => fetch('http://127.0.0.1:9333/json/close/' + t.id) }))
}
const LCP = `window.__lcp=0;new PerformanceObserver(l=>{for(const e of l.getEntries())window.__lcp=e.startTime}).observe({type:'largest-contentful-paint',buffered:true});window.__cls=0;new PerformanceObserver(l=>{for(const e of l.getEntries())if(!e.hadRecentInput)window.__cls+=e.value}).observe({type:'layout-shift',buffered:true})`
const SOI = `(()=>{const nho=[],cham=[];for(const e of document.querySelectorAll('body *')){const r=e.getBoundingClientRect(),s=getComputedStyle(e);if(!r.width||s.visibility==='hidden'||e.closest('[inert],dialog:not([open]),.bo-qua'))continue
 if([...e.childNodes].some(n=>n.nodeType===3&&n.data.trim())&&parseFloat(s.fontSize)<12)nho.push(e.className+':'+s.fontSize)
 if(e.matches('a,button')&&(r.height<44||r.width<44))cham.push((e.textContent||e.ariaLabel).trim().slice(0,20)+' '+Math.round(r.width)+'x'+Math.round(r.height))}
 const tran=[...document.querySelectorAll('body *')].filter(e=>e.getBoundingClientRect().right>innerWidth+1&&!e.closest('.chon-dip,.a-san,.xoay')).slice(0,4).map(e=>e.tagName+'.'+e.className)
 return {rong:document.documentElement.scrollWidth,man:innerWidth,tran,nho,cham,co:[...new Set([...document.querySelectorAll('h1,h2,h3,p,button,a,dt,dd,q,span,b,li')].filter(e=>e.getBoundingClientRect().width).map(e=>getComputedStyle(e).fontSize))].length}})()`

const kq = {}
try {
  for (let i = 0; i < 60; i++) { try { await fetch(URL0); break } catch { await wait(200) } }
  for (const kieu of only ? [only] : ['a', 'b', 'c']) for (const [w, h] of [[360, 740], [768, 1024], [1366, 768]]) {
    const t = await tab(), req = new Map(); let dung = null
    t.nghe.push(m => {
      if (m.method === 'Network.requestWillBeSent') req.set(m.params.requestId, { url: m.params.request.url, b: 0, luc: m.params.timestamp })
      if (m.method === 'Network.loadingFinished' && req.has(m.params.requestId)) req.get(m.params.requestId).b = m.params.encodedDataLength
      if (m.method === 'Runtime.exceptionThrown') (kq.loi ??= []).push(kieu + w + ': ' + m.params.exceptionDetails.exception?.description?.slice(0, 160))
      if (m.method === 'Page.loadEventFired') dung = m.params.timestamp
    })
    await t.send('Page.enable'); await t.send('Runtime.enable'); await t.send('Network.enable'); await t.send('Network.setCacheDisabled', { cacheDisabled: true })
    await t.send('Emulation.setDeviceMetricsOverride', { width: w, height: h, deviceScaleFactor: w < 900 ? 2 : 1, mobile: w < 900 })
    await t.send('Network.emulateNetworkConditions', { offline: false, latency: 150, downloadThroughput: 1.6e6 / 8, uploadThroughput: 750e3 / 8 }); await t.send('Emulation.setCPUThrottlingRate', { rate: 4 })
    await t.send('Page.addScriptToEvaluateOnNewDocument', { source: LCP }); await t.send('Page.navigate', { url: URL0 + '?kieu=' + kieu })
    for (let i = 0; i < 80 && !dung; i++) await wait(150)
    // Trang dựng bằng JavaScript nên ảnh chính tới sau sự kiện load: chờ LCP đứng yên 2 giây
    for (let cu = -1, yen = 0, i = 0; i < 60 && yen < 8; i++) { await wait(250); const x = await t.js('window.__lcp'); yen = x > 0 && x === cu ? yen + 1 : 0; cu = x }
    const dau = [...req.values()].filter(r => !/\/banh\/bow\/(a|b)-.*\/(?!00)\d+\.webp/.test(r.url)), lcp = Math.round(await t.js('window.__lcp')), cls = +(await t.js('window.__cls')).toFixed(3)
    const kb = Math.round(dau.reduce((s, r) => s + r.b, 0) / 1024)
    await t.send('Network.emulateNetworkConditions', { offline: false, latency: 0, downloadThroughput: -1, uploadThroughput: -1 }); await t.send('Emulation.setCPUThrottlingRate', { rate: 1 })
    const chup = async (ten, full) => { const c = full ? await t.js('({x:0,y:0,width:innerWidth,height:document.documentElement.scrollHeight,scale:' + (w > 900 ? .6 : 1) + '})') : undefined
      writeFileSync(join(out, `${kieu}-${w}-${ten}.png`), Buffer.from((await t.send('Page.captureScreenshot', { format: 'png', captureBeyondViewport: full, ...c && { clip: c } })).data, 'base64')) }
    await wait(1500); await chup('man-dau')
    const soi = await t.js(SOI), cao = await t.js('document.documentElement.scrollHeight')
    for (let y = 0; y < cao; y += h * .7) { await t.js(`scrollTo(0,${y})`); await wait(130) }
    if (kieu !== 'c') for (const [ten, k] of kieu === 'a' ? [['cuon-1', .667], ['cuon-2', 1.333], ['cuon-3', 1.99]] : [['cuon-1', .7], ['cuon-2', 1.59]]) { await t.js(`scrollTo(0,innerHeight*${k})`); await wait(700); await chup(ten) }
    // Đoạn cuộn theo bánh cao nhiều màn hình, thu lại một màn để ảnh cả trang không có khoảng trống
    await t.js("scrollTo(0,0);document.head.insertAdjacentHTML('beforeend','<style>.a-mo,.b-mo{height:'+innerHeight+'px!important}</style>')"); await wait(400); await chup('ca-trang', true)
    const urls = [...req.values()]
    kq[`${kieu}-${w}`] = { manDauKB: kb, lcp, cls, phimKB: Math.round(urls.filter(r => /\/banh\/bow\/(a|b)-/.test(r.url)).reduce((s, r) => s + r.b, 0) / 1024), glbHay3js: urls.filter(r => /\.glb|\/song-/.test(r.url)).length, ...soi }
    await t.dong()
  }
} finally { edge.kill(); web.kill(); await wait(600); try { rmSync(prof, { recursive: true, force: true }) } catch { /* Edge còn giữ file */ } }
writeFileSync(join(out, 'so-do.json'), JSON.stringify(kq, null, 1))
for (const [k, v] of Object.entries(kq)) console.log(k, JSON.stringify(v))
