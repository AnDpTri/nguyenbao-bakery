import { useEffect, useRef, useState, type RefObject } from 'react'
import { tietKiem, useItChuyenDong, useTrangXong } from './may.ts'

export type Bo = { thu: string; so: number; rong: number; cao: number }
const khung = (b: Bo, i: number) => `/banh/${b.thu}/${String(i).padStart(2, '0')}.webp`

/** Thứ tự nạp: thưa trước dày sau, nên cuộn sớm vẫn thấy bánh chuyển động, chỉ là bước to hơn. */
function thuTu(n: number) {
  const out: number[] = [], co = new Set<number>()
  for (const buoc of [12, 6, 3, 1]) for (let i = 0; i < n; i += buoc) if (!co.has(i)) { co.add(i); out.push(i) }
  return out
}

/** Tiến độ cuộn 0..1 của một đoạn cao hơn màn hình. Chỉ nghe cuộn, không chặn hay đổi tốc độ cuộn của trình duyệt. */
export function useTienDo(ref: RefObject<HTMLElement | null>, onT: (t: number) => void, bat: boolean) {
  const cb = useRef(onT); cb.current = onT
  useEffect(() => {
    if (!bat) return
    let hen = 0, cu = -1
    const tinh = () => {
      hen = 0; const el = ref.current; if (!el) return
      const r = el.getBoundingClientRect(), t = Math.min(1, Math.max(0, -r.top / Math.max(1, r.height - innerHeight)))
      if (t !== cu) { cu = t; cb.current(t) }
    }
    const goi = () => { hen ||= requestAnimationFrame(tinh) }
    tinh(); addEventListener('scroll', goi, { passive: true }); addEventListener('resize', goi)
    return () => { cancelAnimationFrame(hen); removeEventListener('scroll', goi); removeEventListener('resize', goi) }
  }, [bat, ref])
}

/**
 * Bánh chạy theo cuộn trang. Khung đầu là thẻ img có ngay; các khung sau nạp khi trang đã hiện rồi vẽ lên canvas chồng khít.
 * Hỏng khung nào thì giữ khung gần nhất, không bao giờ để trống.
 */
export function PhimCuon({ bo, vung, bat, dau = 0, alt, onT }: { bo: Bo; vung: RefObject<HTMLElement | null>; bat: boolean; dau?: number; alt: string; onT?: (t: number) => void }) {
  const canvas = useRef<HTMLCanvasElement>(null), xong = useTrangXong(), it = useItChuyenDong(), chay = bat && !it
  const hinh = useRef<(HTMLImageElement | undefined)[]>([]), dang = useRef(-1), t = useRef(0)
  const [ve, setVe] = useState(false)

  const paint = () => {
    const c = canvas.current; if (!c) return
    const i = Math.round(t.current * (bo.so - 1))
    let k = -1
    for (let d = 0; d < bo.so && k < 0; d++) k = hinh.current[i - d] ? i - d : hinh.current[i + d] ? i + d : -1
    if (k < 0 || k === dang.current) return
    dang.current = k; const g = c.getContext('2d')!; g.clearRect(0, 0, bo.rong, bo.cao); g.drawImage(hinh.current[k]!, 0, 0)
    setVe(true)
  }
  useTienDo(vung, x => { t.current = x; onT?.(x); paint() }, chay)

  useEffect(() => { hinh.current = []; dang.current = -1; setVe(false) }, [bo.thu])
  useEffect(() => {
    if (!chay || !xong || tietKiem()) return
    let song = true; const cho = thuTu(bo.so)
    const nap = async () => {
      for (let i = cho.shift(); song && i !== undefined; i = cho.shift()) {
        const im = new Image(); im.src = khung(bo, i)
        try { await im.decode(); if (song) { hinh.current[i] = im; paint() } } catch { /* mất mạng: giữ khung đã có */ }
      }
    }
    for (let k = 0; k < 4; k++) void nap()
    return () => { song = false }
  }, [chay, xong, bo.thu])

  return <>
    <img className="phim" src={khung(bo, it ? bo.so - 1 && dau : dau)} width={bo.rong} height={bo.cao} alt={alt} fetchPriority="high" style={{ visibility: ve && chay ? 'hidden' : undefined }} />
    {chay && <canvas className="phim" ref={canvas} width={bo.rong} height={bo.cao} aria-hidden style={{ visibility: ve ? undefined : 'hidden' }} />}
  </>
}
