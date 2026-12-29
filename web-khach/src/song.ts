/* 3D trực tiếp. File này và three.js chỉ được tải khi khách chạm vào bánh. */
import { CAKES, LOOKS, spin, type CakeId, type LookId } from '@bo3d/canh.ts'
import { Studio } from '@bo3d/studio.ts'
import { loadModel } from '@bo3d/tai.ts'

const KHO = import.meta.env.VITE_KHO_HINH ?? ''
const url = (c: CakeId, ban: 'lo' | 'hi') => `${KHO}/mo-hinh/${c}_${ban}.glb`
/** Số lần chiếu lúc dừng tay, bằng với ảnh dựng sẵn để hai bên giống nhau. */
const DEP = 60

export class Song {
  private s: Studio
  private hen = 0
  private n = 6
  private goc = 0
  private phong = 1
  private an = false
  private bo = false
  private canvas: HTMLCanvasElement
  private cake: CakeId
  constructor(canvas: HTMLCanvasElement, cake: CakeId, look: LookId, onMat: () => void) {
    this.canvas = canvas; this.cake = cake
    this.s = new Studio(canvas); this.s.light(LOOKS[look](1))
    canvas.addEventListener('webglcontextlost', e => { e.preventDefault(); if (!this.bo) onMat() })
  }

  async mo(goc: number, phong: number) {
    const m = await loadModel(url(this.cake, 'lo')); if (this.bo) return
    this.s.put(m, CAKES[this.cake]); this.size(); this.goc = goc; this.phong = phong
    this.ve(DEP); const t = performance.now(); this.ve(12); this.do(performance.now() - t, 12); this.ve(DEP)
    void this.nangCap(performance.now() - t)
  }

  /** Máy khoẻ thì đổi lên bản gốc đủ chi tiết, lúc khách không kéo. */
  private async nangCap(ms: number) {
    const mem = (navigator as { deviceMemory?: number }).deviceMemory ?? 4
    if (ms > 900 || mem < 8 || matchMedia('(pointer: coarse)').matches) return
    try { const m = await loadModel(url(this.cake, 'hi')); if (this.bo) return; this.s.put(m, CAKES[this.cake]); this.dung() } catch { /* giữ bản nhẹ */ }
  }

  size() {
    const r = this.canvas.getBoundingClientRect(), d = Math.min(devicePixelRatio || 1, 2), w = Math.round(r.width * d), h = Math.round(r.height * d)
    if (w > 0 && h > 0) this.s.resize(Math.min(w, 1728), Math.min(h, 1440))
  }
  private ve(n: number) { const v = spin(this.cake, this.goc); this.s.aim({ ...v, zoom: v.zoom * this.phong }); this.s.frame(n) }
  /** Giữ mỗi khung quanh 24 ms lúc đang kéo. */
  private do(ms: number, n: number) { this.n = Math.max(3, Math.min(14, Math.round(n * 24 / Math.max(ms, 1)))) }

  quay(goc: number, phong: number) {
    this.goc = goc; this.phong = phong; if (this.an) return
    clearTimeout(this.hen); const t = performance.now(); this.ve(this.n); this.s.wait(); this.do(performance.now() - t, this.n)
    this.dung()
  }
  /** Dừng tay: chiếu thêm một lần cho đẹp rồi ngừng vẽ hẳn. */
  private dung() { clearTimeout(this.hen); this.hen = window.setTimeout(() => { if (!this.an && !this.bo) this.ve(DEP) }, 140) }
  nghi(an: boolean) { if (this.an === an) return; this.an = an; if (an) clearTimeout(this.hen); else this.dung() }
  dong() { this.bo = true; clearTimeout(this.hen); this.s.dispose() }
}
