import { createContext, useContext, useEffect, useMemo, useState, type ReactNode } from 'react'
import { toast } from 'sonner'
import * as F from '../../../web-shared/flow.ts'
import type { Edit } from '../../../web-shared/products.ts'
import { DEFAULTS } from '../../../web-shared/shop.ts'
import type { SlipFacts, TalkLine } from '../../../web-shared/slip.ts'
import type { Action, Actor, Campaign, Category, Contact, Customer, Order, Product, ProductPrivate, Review, Role, ShopSettings } from '../../../web-shared/types.ts'

export type Me = Actor & { email: string }
export type Data = { orders: Order[] | null; contacts: Contact[] | null; products: Product[] | null; privates: Record<string, ProductPrivate>; categories: Category[]; shop: ShopSettings; users: Customer[] | null; campaigns: Campaign[] | null; reviews: Review[] | null; error: string }
/** Hai nguồn dữ liệu: Firestore (bản thật) và bộ mẫu trong bộ nhớ (chạy thử trên máy). */
export interface Backend {
  demo: boolean
  /** null: chưa đăng nhập; chuỗi: đăng nhập được nhưng không vào được, kèm lý do */
  onMe(cb: (me: Me | null | string) => void): () => void
  signIn(email: string, password: string): Promise<void>
  resetPassword(email: string): Promise<void>
  signOut(): Promise<void>
  watch(me: Me, cb: (patch: Partial<Data>) => void): () => void
  act(id: string, a: Action, by: Actor): Promise<void>
  say(uid: string, text: string, by: Actor, order?: string): Promise<void>
  /** Lập đơn từ cuộc nhắn kèm phiếu chốt đầu tiên, trả về mã đơn */
  openFromContact(c: Contact, cake: Product | undefined, delivery: Order['delivery'], quote: Action, by: Actor): Promise<string>
  /** AI đọc cuộc trao đổi để điền sẵn phiếu chốt; null là chưa đọc được, tiệm tự điền */
  readTalk(talk: TalkLine[], cake: string): Promise<SlipFacts | null>
  closeContact(uid: string): Promise<void>
  saveProducts(edits: Edit[], by: Actor, reason: string): Promise<void>
  deleteDraft(id: string): Promise<void>
  /** Chỉ ghi các mục đã sửa, để không đè lên mục máy khác vừa lưu */
  saveSettings(s: Partial<ShopSettings>): Promise<void>
  saveCategories(list: Category[]): Promise<void>
  deleteCategory(id: string): Promise<void>
  saveCampaign(c: Campaign): Promise<void>
  deleteCampaign(code: string): Promise<void>
  hideReview(orderId: string, hidden: boolean): Promise<void>
  setBlocked(uid: string, blocked: boolean): Promise<void>
  setRole(uid: string, role: Role): Promise<void>
}

type Store = Data & {
  me: Me; now: number; demo: boolean
  /** Làm một việc, tự báo kết quả. Trả về true khi đã ghi xong */
  act(id: string, a: Action, done: string): Promise<boolean>
  say(uid: string, text: string): Promise<boolean>
  openFromContact(c: Contact, cake: Product | undefined, delivery: Order['delivery'], quote: Action): Promise<boolean>
  readTalk: Backend['readTalk']
  closeContact(uid: string): Promise<boolean>
  saveProducts(edits: Edit[], reason: string, done: string): Promise<boolean>
  deleteDraft(id: string, done: string): Promise<boolean>
  /** Việc ở trang Cửa hàng và Khách hàng: chỉ quản trị */
  manage(job: (b: Backend) => Promise<void>, done: string): Promise<boolean>
  signOut(): void
}
const Ctx = createContext<Store | null>(null)
export const useStore = () => useContext(Ctx)!

const EMPTY: Data = { orders: null, contacts: null, products: null, privates: {}, categories: [], shop: DEFAULTS, users: null, campaigns: null, reviews: null, error: '' }

export function StoreProvider({ backend, me, children }: { backend: Backend; me: Me; children: ReactNode }) {
  const [data, setData] = useState(EMPTY)
  const [now, setNow] = useState(Date.now)
  useEffect(() => backend.watch(me, p => { setData(d => ({ ...d, ...p })); setNow(Date.now()) }), [backend, me])
  useEffect(() => { const t = setInterval(() => setNow(Date.now()), 30_000); return () => clearInterval(t) }, [])
  const store = useMemo<Store>(() => {
    const run = async (job: Promise<void>, done: string) => {
      try { await job; if (done) toast.success(done); return true } catch (e) { toast.error(e instanceof F.Refuse ? e.message : reason(e)); return false }
    }
    return {
      ...data, me, now, demo: backend.demo,
      act: (id, a, done) => run(backend.act(id, a, me), done),
      say: (uid, text) => run(backend.say(uid, text, me), ''),
      openFromContact: (c, cake, delivery, quote) => run(backend.openFromContact(c, cake, delivery, quote, me).then(id => backend.say(c.uid, 'Tiệm gửi bạn phiếu chốt. Bạn xem từng khoản, đúng rồi thì bấm đồng ý nhé.', me, id)), 'Đã gửi phiếu chốt cho khách'),
      readTalk: (talk, cake) => backend.readTalk(talk, cake).catch(() => null),
      closeContact: uid => run(backend.closeContact(uid), 'Đã khép. Khách nhắn lại thì tự mở'),
      saveProducts: (edits, reason, done) => run(backend.saveProducts(edits, me, reason), done),
      deleteDraft: (id, done) => run(backend.deleteDraft(id), done),
      manage: (job, done) => run(job(backend), done),
      signOut: () => void backend.signOut(),
    }
  }, [data, me, now, backend])
  return <Ctx value={store}>{children}</Ctx>
}

/** Đổi lỗi của Firebase thành câu người của tiệm hiểu và biết phải làm gì. */
export function reason(e: unknown) {
  const code = (e as { code?: string })?.code ?? ''
  if (/invalid-credential|wrong-password|user-not-found|invalid-email/.test(code)) return 'Email hoặc mật khẩu chưa đúng.'
  if (/too-many-requests/.test(code)) return 'Thử sai nhiều lần quá. Đợi vài phút rồi thử lại.'
  if (/network|unavailable/.test(code)) return 'Mất mạng nên chưa lưu được. Kiểm tra mạng rồi làm lại.'
  if (/permission-denied/.test(code)) return 'Máy chủ không cho làm bước này. Tải lại trang, nếu vẫn vậy thì kiểm tra quyền của tài khoản.'
  return (e as Error)?.message || 'Chưa làm được. Thử lại giúp nhé.'
}
