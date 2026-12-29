import { useCallback, useEffect, useRef, useState, type CSSProperties, type KeyboardEvent, type PointerEvent } from 'react'
import { BOX, SPIN_FRAMES, type CakeId, type LookId } from '@bo3d/canh.ts'
import type { Song } from './song.ts'
import { Icon } from './icon.tsx'
import { tietKiem } from './may.ts'

const khung = (c: CakeId, l: LookId, i: number) => `/banh/${c}/xoay-${l}/${String(i).padStart(2, '0')}.webp`
const RONG = BOX[0] * 240, CAO = BOX[1] * 240
/** Cả trang chỉ một bánh 3D sống tại một lúc. */
let dangMo: (() => void) | null = null

const coWebgl = () => { try { return !!document.createElement('canvas').getContext('webgl2') } catch { return false } }

/**
 * Xem bánh ba tầng: ảnh tĩnh, khung dựng sẵn, 3D trực tiếp. Tầng sau chồng khít tầng trước, lỗi thì tầng trước còn nguyên.
 * Chỉ bắt đầu tải khi khách chạm hoặc kéo ngang; vuốt dọc qua bánh vẫn là cuộn trang.
 */
export function BanhXoay({ cake, look, ten, uuTien, className, style, onMo }: { cake: CakeId; look: LookId; ten: string; uuTien?: boolean; className?: string; style?: CSSProperties; onMo?: (mo: boolean) => void }) {
  const [tang, setTang] = useState<'anh' | 'nap' | 'khung' | 'song'>('anh'), [cho3d, setCho3d] = useState(false), [loi, setLoi] = useState('')
  const vung = useRef<HTMLDivElement>(null), anh2d = useRef<HTMLCanvasElement>(null), gl = useRef<HTMLCanvasElement>(null)
  const song = useRef<Song | null>(null), hinh = useRef<(HTMLImageElement | undefined)[]>([]), mo = useRef(false)
  const goc = useRef(0), phong = useRef(1), troi = useRef(0), tay = useRef(new Map<number, { x: number; y: number }>()), vet = useRef({ x: 0, luc: 0, v: 0, keo: false, xa: 0 })

  const ve = useCallback(() => {
    if (song.current) return song.current.quay(goc.current, phong.current)
    const c = anh2d.current, i = ((Math.round(goc.current / 360 * SPIN_FRAMES) % SPIN_FRAMES) + SPIN_FRAMES) % SPIN_FRAMES
    let k = -1
    for (let d = 0; d <= SPIN_FRAMES / 2 && k < 0; d++) for (const j of [(i + d) % SPIN_FRAMES, (i - d + SPIN_FRAMES) % SPIN_FRAMES]) if (hinh.current[j]) { k = j; break }
    if (!c || k < 0) return
    const g = c.getContext('2d')!, z = phong.current; g.clearRect(0, 0, RONG, CAO)
    g.drawImage(hinh.current[k]!, RONG * (1 - z) / 2, CAO * (1 - z) / 2, RONG * z, CAO * z)
  }, [])

  const dong = useCallback(() => {
    cancelAnimationFrame(troi.current); song.current?.dong(); song.current = null; hinh.current = []; mo.current = false; goc.current = 0; phong.current = 1
    if (dangMo === dong) dangMo = null
    setTang('anh'); onMo?.(false)
  }, [onMo])
  useEffect(() => dong, [cake, look, dong])

  const batDau = useCallback(async () => {
    if (mo.current) return
    mo.current = true; dangMo?.(); dangMo = dong; setLoi(''); setTang('nap'); onMo?.(true); vung.current?.focus({ preventScroll: true })
    const nap = (i: number) => { const im = new Image(); im.src = khung(cake, look, i); return im.decode().then(() => { if (mo.current) { hinh.current[i] = im; ve() } }).catch(() => {}) }
    void nap(0).then(async () => {
      if (!mo.current) return
      setTang(t => t === 'nap' ? 'khung' : t); ve()
      const cho = Array.from({ length: SPIN_FRAMES - 1 }, (_, i) => i + 1).sort((a, b) => (a % 4 ? 1 : 0) - (b % 4 ? 1 : 0) || a - b)
      await Promise.all(Array.from({ length: 4 }, async () => { for (let i = cho.shift(); mo.current && i !== undefined; i = cho.shift()) await nap(i) }))
      // Không tải nổi khung nào là mất mạng: trả về ảnh đang có và nói rõ, không để khách kéo mà bánh đứng im
      if (mo.current && !song.current && hinh.current.filter(Boolean).length < 3) { dong(); setLoi('Mất mạng nên chưa xoay được. Bạn thử lại nhé.') }
    })
    if (tietKiem() || !coWebgl()) return
    setCho3d(true)
    // Hỏng ở bước nào (mất mạng, máy yếu, mất WebGL) thì khách vẫn xoay bằng khung dựng sẵn
    let s: Song | null = null
    try {
      const { Song } = await import('./song.ts')
      if (!mo.current || !gl.current) return
      s = new Song(gl.current, cake, look, () => { song.current?.dong(); song.current = null; setTang('khung'); ve() })
      await s.mo(goc.current, phong.current)
      if (!mo.current) return s.dong()
      song.current = s; s.quay(goc.current, phong.current); setTang('song')
    } catch { s?.dong() } finally { setCho3d(false) }
  }, [cake, look, dong, ve, onMo])

  // Rời khỏi màn thì ngừng vẽ, quay lại thì vẽ tiếp
  useEffect(() => {
    const io = new IntersectionObserver(([e]) => song.current?.nghi(!e.isIntersecting)); io.observe(vung.current!)
    const ro = new ResizeObserver(() => { if (song.current) { song.current.size(); ve() } }); ro.observe(vung.current!)
    return () => { io.disconnect(); ro.disconnect() }
  }, [ve])

  // Chỉ Ctrl + lăn mới phóng; lăn thường luôn là cuộn trang
  useEffect(() => {
    const el = vung.current!, lan = (e: WheelEvent) => { if (!mo.current || !e.ctrlKey) return; e.preventDefault(); zoom(phong.current * Math.exp(-e.deltaY / 400)) }
    el.addEventListener('wheel', lan, { passive: false }); return () => el.removeEventListener('wheel', lan)
  }, [])

  const zoom = (z: number) => { phong.current = Math.min(1.5, Math.max(1, z)); ve() }
  const xoay = (d: number) => { goc.current += d; ve() }
  const datLai = () => { cancelAnimationFrame(troi.current); goc.current = 0; phong.current = 1; ve() }

  const xuong = (e: PointerEvent) => { if (e.button) return; cancelAnimationFrame(troi.current); tay.current.set(e.pointerId, { x: e.clientX, y: e.clientY }); vet.current = { x: e.clientX, luc: e.timeStamp, v: 0, keo: false, xa: 0 } }
  const keo = (e: PointerEvent) => {
    const cu = tay.current.get(e.pointerId); if (!cu) return
    const moi = { x: e.clientX, y: e.clientY }
    if (tay.current.size === 2) {
      const kia = [...tay.current].find(([id]) => id !== e.pointerId)![1], xa = (p: typeof cu) => Math.hypot(p.x - kia.x, p.y - kia.y)
      tay.current.set(e.pointerId, moi); if (mo.current && xa(cu) > 0) zoom(phong.current * xa(moi) / xa(cu)); return
    }
    const dx = moi.x - cu.x, w = vung.current!.clientWidth, b = vet.current
    b.xa += Math.abs(dx); tay.current.set(e.pointerId, moi)
    if (!b.keo && b.xa > 6) { b.keo = true; vung.current!.setPointerCapture(e.pointerId); void batDau() }
    if (!b.keo) return
    const d = dx / w * 260, dt = Math.max(1, e.timeStamp - b.luc); b.v = .7 * b.v + .3 * d / dt; b.luc = e.timeStamp; xoay(d)
  }
  /** Thả tay: trôi thêm một đoạn ngắn rồi dừng tại chỗ. */
  const tha = (e: PointerEvent) => {
    tay.current.delete(e.pointerId); const b = vet.current
    if (e.type === 'pointerup' && !b.keo) return void batDau()
    if (!b.keo || matchMedia('(prefers-reduced-motion: reduce)').matches || e.timeStamp - b.luc > 80) return
    let v = Math.max(-.5, Math.min(.5, b.v)), t = performance.now()
    const buoc = (now: number) => { const dt = Math.min(40, now - t); t = now; v *= Math.exp(-dt / 130); if (Math.abs(v) < .008 || !mo.current) return; xoay(v * dt); troi.current = requestAnimationFrame(buoc) }
    troi.current = requestAnimationFrame(buoc)
  }
  const phim = (e: KeyboardEvent) => {
    if (e.target !== vung.current) return
    const viec: Record<string, () => void> = { ArrowLeft: () => xoay(-15), ArrowRight: () => xoay(15), '+': () => zoom(phong.current + .1), '=': () => zoom(phong.current + .1), '-': () => zoom(phong.current - .1), Escape: dong }
    if (!mo.current) { if (e.key === 'Enter' || e.key === ' ') { e.preventDefault(); void batDau() } return }
    if (viec[e.key]) { e.preventDefault(); viec[e.key]() }
  }

  const dangXem = tang !== 'anh'
  return <div className={'xoay ' + (className ?? '')} data-tang={tang} style={style}>
    <div ref={vung} className="xoay-vung" tabIndex={0} role="group" aria-label={`${ten}. ${dangXem ? 'Phím mũi tên để xoay, cộng trừ để phóng, Esc để đóng.' : 'Bấm Enter để xoay xem.'}`}
      onPointerDown={xuong} onPointerMove={keo} onPointerUp={tha} onPointerCancel={tha} onKeyDown={phim} onDragStart={e => e.preventDefault()}>
      <img src={khung(cake, look, 0)} width={RONG} height={CAO} alt={ten} fetchPriority={uuTien ? 'high' : 'auto'} loading={uuTien ? 'eager' : 'lazy'} />
      {dangXem && <><canvas ref={anh2d} className="xoay-khung" width={RONG} height={CAO} aria-hidden /><canvas ref={gl} className="xoay-song" aria-hidden /></>}
    </div>
    <div className="xoay-nut">
      {!dangXem ? <button className="nut-tron-chu" onClick={() => void batDau()}><Icon ten="xoay" /> {loi ? 'Thử lại' : 'Xoay bánh'}</button> : <>
        <button className="nut-tron" aria-label="Thu nhỏ" onClick={() => zoom(phong.current - .15)}><Icon ten="tru" /></button>
        <button className="nut-tron" aria-label="Phóng to" onClick={() => zoom(phong.current + .15)}><Icon ten="cong" /></button>
        <button className="nut-tron" aria-label="Đặt lại góc nhìn" onClick={datLai}><Icon ten="lai" /></button>
        <button className="nut-tron" aria-label="Đóng xoay bánh" onClick={dong}><Icon ten="dong" /></button>
        <span className="xoay-loi" role="status">{cho3d ? 'Kéo ngang để xoay, hình nét đang tải' : 'Kéo ngang để xoay'}</span></>}
      {loi && <span className="xoay-loi" role="alert">{loi}</span>}
    </div>
  </div>
}
