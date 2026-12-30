import * as F from '../../../web-shared/flow.ts'
import * as P from '../../../web-shared/products.ts'
import { photoUrl } from './shop-photos.ts'
import * as Shop from '../../../web-shared/shop.ts'
import type { Backend, Data, Me } from './store.tsx'

/** Ảnh mẫu khách gửi trong vài đơn đặt riêng, để thấy đơn thật trông thế nào */
const SENT: Record<string, string> = { YC0157: '41', YC0153: '44', YC0155: '03' }

/** Tài khoản có sẵn của bản xem thử, chọn ở trang đăng nhập (?demo=quan-tri, ?demo=nhan-vien) */
const ACCOUNTS: Record<string, Me> = {
  'quan-tri': { uid: 'demo-admin', name: 'Chủ tiệm Nguyên Bảo', email: 'quantri@nguyenbao.demo', isAdmin: true },
  'nhan-vien': { uid: 'demo-staff', name: 'Nhân viên bán hàng', email: 'nhanvien@nguyenbao.demo', isAdmin: false },
}

type Desk = Awaited<ReturnType<typeof import('./live.ts').demoDesk>>

/** Bản xem thử: bộ mẫu giữ trong bộ nhớ, tải lại trang là về như đầu. Riêng khách thử Chi Lan ([desk]) là thật: nhắn và làm đơn hai chiều với app. Dời mốc giờ về hôm nay để đơn luôn có việc cần làm. */
export async function demoBackend(desk: Desk | null = null): Promise<Backend> {
  const raw = (await import('@/assets/demo.json')).default as any
  const shift = Date.now() - raw.now, days = (F.dayOf(Date.now()) - F.dayOf(raw.now)) * 86_400_000
  // Giờ hẹn dời tròn ngày để vẫn là 9:00, 16:00; các mốc khác dời đúng khoảng để "chờ 25 phút" vẫn là 25 phút
  const move = (v: any, k = ''): any => Array.isArray(v) ? v.map(x => move(x)) : v && typeof v === 'object' ? Object.fromEntries(Object.entries(v).map(([n, x]) => [n, move(x, n)]))
    : typeof v === 'number' && v > 1e12 ? v + (k === 'receiveAt' ? days : shift) : v
  let orders = raw.orders.map((o: any) => F.toOrder(o.id, move(o.data))).map((o: any) => o.custom && SENT[o.id] ? { ...o, custom: { ...o.custom, referenceImageUrl: photoUrl(SENT[o.id]) } } : o), contacts = raw.contacts.map((c: any) => F.toContact(c.id, move(c.data)))
  let products = raw.products.map((p: any) => P.toProduct(p.id, p.data)), privates = Object.fromEntries(raw.products.map((p: any) => [p.id, P.toPrivate({ cost: p.cost })])), categories = raw.categories.map((c: any) => P.toCategory(c.id, c.data))
  let shop = Shop.toSettings(raw.settings), users = raw.users.map((u: any) => Shop.toCustomer(u.id, u.data)), campaigns = raw.campaigns.map((c: any) => Shop.toCampaign(c.id, c.data)), reviews = raw.reviews.map((r: any) => Shop.toReview(r.id, move(r.data)))
  let tell: ((p: Partial<Data>) => void) | null = null
  // Đơn và cuộc nhắn thật của khách thử đứng chung danh sách với bộ mẫu, trùng mã thì lấy bản thật
  let realOrders: any[] = [], realContacts: any[] = []
  const withReal = () => ({ orders: [...realOrders, ...orders.filter((o: any) => !realOrders.some(r => r.id === o.id))].sort((a: any, b: any) => b.createdAt - a.createdAt), contacts: [...realContacts, ...contacts.filter((c: any) => !realContacts.some(r => r.uid === c.uid))] })
  return {
    demo: true,
    onMe: cb => { const who = ACCOUNTS[new URLSearchParams(location.search).get('demo') ?? ''] ?? ACCOUNTS['quan-tri']!; cb(desk ? { ...who, uid: desk.uid } : who); return () => {} },
    signIn: async () => {}, resetPassword: async () => {}, signOut: async () => location.assign(import.meta.env.BASE_URL),
    watch: (_, cb) => { tell = cb; cb({ ...withReal(), products, privates, categories, shop, users, campaigns, reviews }); const stop = desk?.watch(p => { realOrders = p.orders ?? realOrders; realContacts = p.contacts ?? realContacts; tell?.(withReal()) }); return () => { tell = null; stop?.() } },
    act: async (id, a, by) => {
      if (desk && realOrders.some(o => o.id === id)) return desk.real.act(id, a, by)
      orders = orders.map((o: any) => o.id === id ? F.apply(o, a, by, Date.now()) : o); tell?.(withReal())
    },
    openFromContact: async (c, cake, delivery, quote, by) => {
      if (desk && realContacts.some(k => k.uid === c.uid)) return desk.real.openFromContact(c, cake, delivery, quote, by)
      const now = Date.now(), id = 'DH' + (Math.max(...orders.map((o: any) => o.id.startsWith('DH') ? Number(o.id.slice(2)) || 0 : 0)) + 1)
      orders = [F.apply(F.orderFromContact(id, c, cake, delivery, by, now), quote, by, now), ...orders]; tell?.(withReal()); return id
    },
    readTalk: async (talk, cake) => desk ? desk.real.readTalk(talk, cake) : null,
    say: async (uid, text, by, order) => {
      if (desk && realContacts.some(k => k.uid === uid)) return desk.real.say(uid, text, by, order)
      contacts = contacts.map((c: any) => c.uid === uid ? F.sendContact(c, by, text, Date.now(), order) : c); tell?.(withReal())
    },
    saveProducts: async (edits, by, reason) => {
      const now = Date.now()
      for (const e of edits) {
        products = [...products.filter((p: any) => p.id !== e.after.id), { ...e.after, updatedAt: now }]
        privates = { ...privates, [e.after.id]: { cost: e.costAfter, note: e.noteAfter, history: [...(privates[e.after.id]?.history ?? []), ...P.changes(e, by.name, now, reason)] } }
      }
      tell?.({ products, privates })
    },
    deleteDraft: async id => { products = products.filter((p: any) => p.id !== id); tell?.({ products }) },
    saveSettings: async s => { shop = { ...shop, ...Shop.tidySettings(s) }; tell?.({ shop }) },
    saveCategories: async list => { categories = [...categories.filter((c: any) => !list.some(x => x.id === c.id)), ...list].sort((a: any, b: any) => a.order - b.order); tell?.({ categories }) },
    deleteCategory: async id => { if (products.some((p: any) => p.categoryId === id)) throw new F.Refuse('Danh mục còn sản phẩm, chuyển các món đó sang danh mục khác trước.'); categories = categories.filter((c: any) => c.id !== id); tell?.({ categories }) },
    saveCampaign: async c => { campaigns = [...campaigns.filter((x: any) => x.code !== c.code), c]; tell?.({ campaigns }) },
    deleteCampaign: async code => { campaigns = campaigns.filter((c: any) => c.code !== code); tell?.({ campaigns }) },
    hideReview: async (id, hidden) => { reviews = reviews.map((r: any) => r.orderId === id ? { ...r, hidden } : r); tell?.({ reviews }) },
    setBlocked: async (uid, blocked) => { users = users.map((u: any) => u.uid === uid ? { ...u, blocked } : u); tell?.({ users }) },
    setRole: async (uid, role) => { users = users.map((u: any) => u.uid === uid ? { ...u, role } : u); tell?.({ users }) },
    closeContact: async uid => {
      if (desk && realContacts.some(k => k.uid === uid)) return desk.real.closeContact(uid)
      contacts = contacts.map((c: any) => c.uid === uid ? { ...c, open: false } : c); tell?.(withReal())
    },
  }
}
