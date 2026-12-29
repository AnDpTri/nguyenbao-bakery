import { AT, BOX, CAKES, FAR, SPIN_FRAMES, spin, type CakeId, type LookId, type View } from './canh.ts'

/** Một bộ hình cần dựng. `stops`: đường máy quay theo mốc. */
export type Job = { w: number; h: number; n: number; samples: number; look: LookId; loop?: boolean; light?: (t: number) => number; stops?: View[]; view?: (t: number, cake: CakeId) => View }

const PITCH = CAKES.bow.pitch
/** Máy tính: bánh bên phải, chữ bên trái. Điện thoại: chữ trên, bánh dưới. Ba mốc sau là ba chi tiết có thật: nơ, viền kem, cây nến. */
export const PATH_WIDE: View[] = [
  { yaw: 0, pitch: PITCH, dist: FAR, zoom: 1.32, at: AT, shift: [.21, 0] },
  { yaw: -22, pitch: 8, dist: 5, zoom: 1.5, at: [0, .66, 0], shift: [.2, 0] },
  { yaw: -48, pitch: 36, dist: 5, zoom: 1.35, at: [0, 1.12, 0], shift: [.2, .02] },
  { yaw: -70, pitch: 9, dist: 6, zoom: 1.35, at: [0, 1.3, 0], shift: [.2, 0] },
]
export const PATH_TALL: View[] = [
  { yaw: 0, pitch: PITCH, dist: FAR, zoom: .93, at: AT, shift: [0, -.15] },
  { yaw: -22, pitch: 8, dist: 5, zoom: .86, at: [0, .66, 0], shift: [0, -.16] },
  { yaw: -48, pitch: 36, dist: 5, zoom: .82, at: [0, 1.12, 0], shift: [0, -.15] },
  { yaw: -70, pitch: 9, dist: 6, zoom: .86, at: [0, 1.3, 0], shift: [0, -.15] },
]
const PX = 240, box = { w: BOX[0] * PX, h: BOX[1] * PX }
const turn = (look: LookId): Job => ({ ...box, n: SPIN_FRAMES, samples: 90, look, loop: true, view: (t, c) => spin(c, t * 360) })

export const JOBS: Record<string, Job> = {
  'a-ngang': { w: 1440, h: 810, n: 48, samples: 80, look: 'ngay', stops: PATH_WIDE },
  'a-doc': { w: 720, h: 1280, n: 40, samples: 80, look: 'ngay', stops: PATH_TALL },
  'b-den': { ...box, n: 30, samples: 90, look: 'dem', light: t => t, view: (_, c) => spin(c, 0) },
  'xoay-ngay': turn('ngay'), 'xoay-dem': turn('dem'),
}
