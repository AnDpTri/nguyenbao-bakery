/*
 * Luật món bánh cho bản web, dùng chung cho trang quản trị và web khách. Chép đúng từ app: ProductAdmin.kt, FirestoreMapping.kt, AdminProductsViewModel.kt, ProductEditViewModel.kt.
 * Sửa bên app thì sửa ở đây, rồi chạy `npm test` để đối chiếu.
 */
import { dayOf, vnd } from './flow.ts'
import type { Category, Doc, Order, Product, ProductChange, ProductPrivate, ProductStatus } from './types.ts'

export const P_STATUS: Record<ProductStatus, [string, string]> = { DRAFT: ['Bản nháp', 'Đang soạn, khách chưa thấy'], SELLING: ['Đang bán', 'Khách xem và đặt được'],
  SOLD_OUT: ['Tạm hết', 'Khách vẫn thấy nhưng chưa đặt được'], STOPPED: ['Ngừng bán', 'Ẩn khỏi thực đơn, giữ lại lịch sử'] }
export const ALLERGENS = ['Gluten (bột mì)', 'Trứng', 'Sữa', 'Đậu phộng', 'Các loại hạt', 'Đậu nành', 'Vừng', 'Hải sản']
export const THIN_MARGIN = 30

const S = (v: unknown) => typeof v === 'string' ? v : ''
const N = (v: unknown) => typeof v === 'number' ? Math.trunc(v) : 0
export function toProduct(id: string, x: Doc): Product {
  return { id, name: S(x.name), categoryId: S(x.categoryId), price: N(x.price), sized: x.sized === true, unit: S(x.unit), description: S(x.description), bestSeller: x.bestSeller === true,
    imageKey: S(x.imageKey), imageUrl: S(x.imageUrl), status: Object.hasOwn(P_STATUS, S(x.status)) ? x.status as ProductStatus : x.available !== false ? 'SELLING' : 'STOPPED',
    ingredients: S(x.ingredients), createdAt: N(x.createdAt), sku: S(x.sku), allergens: Array.isArray(x.allergens) ? x.allergens.filter(a => typeof a === 'string') : [], allergensChecked: x.allergensChecked === true,
    storage: S(x.storage), leadHours: N(x.leadHours), dailyLimit: N(x.dailyLimit), updatedAt: N(x.updatedAt) }
}
export const productDoc = ({ id: _, ...p }: Product): Doc => ({ ...p, available: p.status === 'SELLING' })
export const toPrivate = (x: Doc | undefined): ProductPrivate => ({ cost: N(x?.cost), note: S(x?.note), history: Array.isArray(x?.history) ? (x.history as Doc[]).map(h => ({ at: N(h.at), by: S(h.by), field: S(h.field), from: S(h.from), to: S(h.to), reason: S(h.reason) })) : [] })
export const toCategory = (id: string, x: Doc): Category => ({ id, label: S(x.label), order: N(x.order), hidden: x.hidden === true, description: S(x.description), imageKey: S(x.imageKey) })
export const NO_PRIVATE: ProductPrivate = { cost: 0, note: '', history: [] }

/** Bánh kem không niêm yết giá: khách thấy "Liên hệ", tiệm báo giá trong phiếu chốt */
export const needsTalk = (p: Pick<Product, 'sized' | 'categoryId'>) => p.sized || p.categoryId === 'kem'
export const ASK_PRICE = 'Liên hệ'

/** Việc phải xong mới được bán */
export function blockers(p: Product) {
  const out: string[] = []
  if (p.name.trim().length < 2) out.push('Tên món')
  if (!needsTalk(p) && p.price < 1000) out.push('Giá bán')
  if (!p.categoryId.trim()) out.push('Danh mục')
  if (p.description.trim().length < 20) out.push('Mô tả từ 20 ký tự')
  if (!p.imageKey.trim() && !p.imageUrl.trim()) out.push('Ảnh')
  if (!p.sized && !p.unit.trim()) out.push('Đơn vị bán')
  return out
}
export const visible = (p: Product) => p.status === 'SELLING' || p.status === 'SOLD_OUT'
/** Tỉ lệ lãi gộp trên giá bán (%), null khi chưa có giá vốn */
export const margin = (price: number, cost: number) => cost <= 0 || price <= 0 ? null : Math.trunc((price - cost) * 100 / price)
/** Đổi giá theo phần trăm, làm tròn đến nghìn đồng */
export const percent = (price: number, pct: number) => Math.max(1000, Math.trunc((Math.trunc(price * (100 + pct) / 100) + 500) / 1000) * 1000)

export type Edit = { before: Product | null; after: Product; costBefore: number; costAfter: number; noteBefore: string; noteAfter: string }
/** So hai bản của món, ra danh sách thay đổi để ghi vào lịch sử */
export function changes(e: Edit, by: string, at: number, reason: string): ProductChange[] {
  const a = e.before, b = e.after
  if (!a) return [{ at, by, field: 'Thêm món', from: '', to: b.name, reason }]
  const hours = (h: number) => h ? `${h} giờ` : 'Không cần', cap = (n: number) => n ? `${n} / ngày` : 'Không giới hạn', yes = (v: boolean) => v ? 'Có' : 'Không'
  const allergy = (p: Product) => p.allergens.join(', ').trim() ? p.allergens.join(', ') : p.allergensChecked ? 'Không có' : 'Chưa khai báo'
  const rows: [string, string, string][] = [['Trạng thái', P_STATUS[a.status][0], P_STATUS[b.status][0]], ['Giá bán', vnd(a.price), vnd(b.price)], ['Giá vốn', vnd(e.costBefore), vnd(e.costAfter)],
    ['Tên', a.name, b.name], ['Mã hàng', a.sku, b.sku], ['Danh mục', a.categoryId, b.categoryId], ['Cách bán', a.sized ? 'Theo cỡ' : a.unit, b.sized ? 'Theo cỡ' : b.unit],
    ['Mô tả', a.description, b.description], ['Thành phần', a.ingredients, b.ingredients], ['Dị ứng', allergy(a), allergy(b)], ['Bảo quản', a.storage, b.storage],
    ['Đặt trước', hours(a.leadHours), hours(b.leadHours)], ['Mỗi ngày', cap(a.dailyLimit), cap(b.dailyLimit)], ['Ảnh', a.imageUrl.trim() ? a.imageUrl : a.imageKey, b.imageUrl.trim() ? b.imageUrl : b.imageKey],
    ['Tiệm gợi ý', yes(a.bestSeller), yes(b.bestSeller)], ['Ghi chú nội bộ', e.noteBefore, e.noteAfter]]
  return rows.filter(r => r[1] !== r[2]).map(([field, from, to]) => ({ at, by, field, from: from.slice(0, 80), to: to.slice(0, 80), reason }))
}

/** Số đã bán của từng món từ đơn hoàn thành trong [days] ngày gần đây */
export function sold(orders: Order[], days: number, now: number) {
  const out: Record<string, number> = {}, today = dayOf(now)
  for (const o of orders) if (o.status === 'DONE' && o.completedAt > 0 && dayOf(o.completedAt) > today - days && dayOf(o.completedAt) <= today) for (const l of o.lines) out[l.productId] = (out[l.productId] ?? 0) + l.quantity
  return out
}
export const plain = (s: string) => s.toLowerCase().normalize('NFD').replace(/\p{Mn}+/gu, '').replaceAll('đ', 'd')
export const newId = (name: string, now: number) => (plain(name).replace(/[^a-z0-9]+/g, '-').replace(/^-+|-+$/g, '').slice(0, 24) || 'banh') + '-' + now % 100_000
/** Dọn khoảng trắng trước khi lưu, giống app */
export const tidy = (p: Product): Product => ({ ...p, price: needsTalk(p) ? 0 : p.price, name: p.name.trim(), sku: p.sku.trim().toUpperCase(), description: p.description.trim(), unit: p.sized ? '' : p.unit.trim(), ingredients: p.ingredients.trim(), storage: p.storage.trim() })
