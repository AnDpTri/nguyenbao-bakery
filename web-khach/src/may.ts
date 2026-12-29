import { useEffect, useState, useSyncExternalStore } from 'react'

const media = (q: string) => (cb: () => void) => { const m = matchMedia(q); m.addEventListener('change', cb); return () => m.removeEventListener('change', cb) }
const useMedia = (q: string) => useSyncExternalStore(media(q), () => matchMedia(q).matches)

/** Máy tính ngang hay điện thoại, máy bảng dọc: hai bộ hình khác nhau. */
export const useNgang = () => useMedia('(min-width: 900px) and (min-aspect-ratio: 1/1)')
export const useItChuyenDong = () => useMedia('(prefers-reduced-motion: reduce)')
export const tietKiem = () => (navigator as { connection?: { saveData?: boolean } }).connection?.saveData === true

/** Đúng sau khi trang đã hiện xong, để hình nạp thêm không giành đường truyền với màn đầu. */
export function useTrangXong() {
  const [xong, set] = useState(false)
  useEffect(() => {
    const go = () => setTimeout(() => set(true), 300)
    if (document.readyState === 'complete') { const t = go(); return () => clearTimeout(t) }
    addEventListener('load', go, { once: true }); return () => removeEventListener('load', go)
  }, [])
  return xong
}
