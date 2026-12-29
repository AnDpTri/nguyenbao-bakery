/*
 * Cảnh chụp bánh: bánh đặt thế nào, đèn ra sao, máy quay đi đường nào.
 * Ảnh dựng sẵn và 3D trực tiếp trên web cùng đọc file này, nên đổi từ ảnh sang 3D không giật màu, không lệch góc.
 */
export type CakeId = 'bow' | 'bento' | 'mango'
export type Vec = [number, number, number]

/** Đặt bánh lên đĩa. `cut`: cao độ mặt đế vuông trong file gốc, phần từ đó xuống bị cắt. Số đo lấy bằng trang dung.html?do=1. */
/** `yaw`: mặt đẹp quay ra trước. `pitch`: góc nhìn đẹp nhất của bánh đó. */
export type Cake = { cut: number; mid: [number, number]; scale: number; yaw: number; pitch: number }
export const CAKES: Record<CakeId, Cake> = {
  bow: { cut: .0285, mid: [-.002, .008], scale: 2.75, yaw: -12, pitch: 15 },
  bento: { cut: .0075, mid: [0, .09], scale: 2.05, yaw: -14, pitch: 28 },
  mango: { cut: .0004, mid: [-.06, .04], scale: 1.7, yaw: 4, pitch: 20 },
}

export type Lamp = { from: Vec; soft: number; color: string; power: number; shadow: number; share: number }
/** `dome`: ánh sáng toả từ mọi phía. `glow`: chút sáng xuyên qua lớp kem, để kem không xám như thạch cao. */
export type Look = { lamps: Lamp[]; dome: { color: string; power: number; shadow: number }; env: number; glow: number; plate: string }

const DAY: Look = {
  lamps: [{ from: [-4.4, 4.6, 3.2], soft: 1.5, color: '#fff3e4', power: 2.3, shadow: .2, share: .36 }],
  dome: { color: '#ffffff', power: 4.2, shadow: .4 }, env: .45, glow: .3, plate: '#ffffff',
}
/** Đêm: đèn viền phía sau có từ đầu, đèn chính lên dần theo t = 0..1. */
export const night = (t: number): Look => ({
  lamps: [
    { from: [-4 + t * 1.6, 3.2 + t * 1.6, 1.4 + t * 2.4], soft: 1.1, color: '#ffd9ab', power: .02 + 4.6 * t ** 1.4, shadow: .34 * t, share: .4 },
    { from: [3.4, 3.4, -4.2], soft: .8, color: '#ffb27a', power: 2.6 - 1.1 * t, shadow: .06, share: .2 },
  ],
  dome: { color: '#ffd3c4', power: .05 + 1.95 * t, shadow: .5 }, env: .06 + .22 * t, glow: .015 + .16 * t, plate: '#f6e3d2',
})
export const LOOKS = { ngay: () => DAY, dem: night }
export type LookId = keyof typeof LOOKS

/** Góc máy. `at`: điểm nhìn. `zoom`: phóng bằng ống kính, không đổi phối cảnh. `shift`: dời bánh trong khung (phần của bề ngang, bề cao) để chừa chỗ cho chữ. */
export type View = { yaw: number; pitch: number; dist: number; zoom: number; at: Vec; shift: [number, number] }
export const FOV = 24

const ease = (t: number) => t * t * (3 - 2 * t)
/** Đi qua các mốc, dừng êm ở từng mốc để khách kịp đọc. */
export function along(stops: View[], t: number): View {
  const x = Math.min(.9999, Math.max(0, t)) * (stops.length - 1), i = Math.floor(x), k = ease(x - i), a = stops[i], b = stops[i + 1]
  const m = (p: number, q: number) => p + (q - p) * k
  return { yaw: m(a.yaw, b.yaw), pitch: m(a.pitch, b.pitch), dist: m(a.dist, b.dist), zoom: m(a.zoom, b.zoom),
    at: [m(a.at[0], b.at[0]), m(a.at[1], b.at[1]), m(a.at[2], b.at[2])], shift: [m(a.shift[0], b.shift[0]), m(a.shift[1], b.shift[1])] }
}

/**
 * Khung "xoay xem": 3,6 × 3,0 đơn vị quanh bánh (đĩa rộng 2,1). Mọi cảnh mở đầu đều nhìn từ cùng khoảng cách `FAR`,
 * nên khung xoay và 3D trực tiếp đặt chồng khít lên cảnh mở đầu.
 */
export const FAR = 10, BOX: [number, number] = [3.6, 3], AT: Vec = [0, .78, 0]
const HALF = Math.tan(FOV * Math.PI / 360)
/** Bao nhiêu điểm ảnh cho một đơn vị, khi khung cao `h`. */
export const unit = (h: number, v: Pick<View, 'dist' | 'zoom'>) => h * v.zoom / (2 * HALF * v.dist)
export const spin = (cake: CakeId, turn: number): View => ({ yaw: turn, pitch: CAKES[cake].pitch, dist: FAR, zoom: 2 * HALF * FAR / BOX[1], at: AT, shift: [0, 0] })
export const SPIN_FRAMES = 24
