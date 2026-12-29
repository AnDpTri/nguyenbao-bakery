/* Trang dựng ảnh, chạy trên máy qua `python bo-3d/dung.py`. Tham số: ?do=1 đo bánh, ?thu=... xem thử một góc, ?viec=... dựng cả bộ. */
import * as T from 'three'
import { along, CAKES, LOOKS, type CakeId, type LookId, type View } from './canh.ts'
import { JOBS } from './viec.ts'
import { Studio } from './studio.ts'
import { loadModel } from './tai.ts'

const q = new URLSearchParams(location.search), canvas = document.getElementById('c') as HTMLCanvasElement
const cake = (q.get('banh') ?? 'bow') as CakeId, SAVE = 'http://127.0.0.1:8941/'
const say = (s: unknown) => fetch(SAVE + 'xong', { method: 'POST', body: JSON.stringify(s) }).catch(() => {})

/** Tìm mặt đế vuông: cắt bánh thành lát mỏng, lát nào rộng như đế thì thuộc về đế. */
function measure(o: T.Object3D) {
  const box = new T.Box3().setFromObject(o, true), size = box.getSize(new T.Vector3()), N = 200, v = new T.Vector3()
  const lo = [new Float32Array(N).fill(9), new Float32Array(N).fill(9)], hi = [new Float32Array(N).fill(-9), new Float32Array(N).fill(-9)]
  o.traverse(m => {
    if (!(m instanceof T.Mesh)) return
    const p = m.geometry.attributes.position
    for (let i = 0; i < p.count; i++) {
      v.fromBufferAttribute(p, i).applyMatrix4(m.matrixWorld); const k = Math.min(N - 1, Math.floor((v.y - box.min.y) / size.y * N))
      lo[0][k] = Math.min(lo[0][k], v.x); hi[0][k] = Math.max(hi[0][k], v.x); lo[1][k] = Math.min(lo[1][k], v.z); hi[1][k] = Math.max(hi[1][k], v.z)
    }
  })
  return { min: box.min.toArray(), max: box.max.toArray(), lat: Array.from({ length: 60 }, (_, k) => [k, +(box.min.y + k / N * size.y).toFixed(4), ...[lo[0][k], hi[0][k], lo[1][k], hi[1][k]].map(x => +x.toFixed(3))]) }
}

async function main() {
  const model = await loadModel(`/mo-hinh/${cake}_${q.get('ban') ?? 'goc'}.glb`); model.updateMatrixWorld(true)
  if (q.has('do')) return say(measure(model))
  const s = new Studio(canvas); s.put(model, CAKES[cake])
  if (q.has('thu')) {
    const v: View = JSON.parse(q.get('thu')!)
    s.light(LOOKS[(q.get('den') ?? 'ngay') as LookId](+(q.get('t') ?? 1))); s.resize(innerWidth, innerHeight); s.aim(v)
    const t0 = performance.now(); s.frame(+(q.get('n') ?? 64)); s.pixels(); document.title = `${Math.round(performance.now() - t0)}ms`
    return
  }
  for (const name of (q.get('viec') ?? '').split(',')) {
    const j = JOBS[name]; s.resize(j.w, j.h)
    for (let i = 0; i < j.n; i++) {
      const t = j.n > 1 ? i / (j.loop ? j.n : j.n - 1) : 0
      s.light(LOOKS[j.look](j.light ? j.light(t) : 1)); s.aim(j.view ? j.view(t, cake) : along(j.stops!, t)); s.frame(j.samples)
      await fetch(`${SAVE}${cake}/${name}/${i}?w=${j.w}&h=${j.h}`, { method: 'POST', body: s.pixels() })
    }
  }
  s.dispose(); await say('ok')
}
main().catch(e => { document.title = 'LỖI ' + e; void say({ loi: String(e?.stack ?? e) }) })
