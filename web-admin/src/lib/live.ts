import { getApp, initializeApp, type FirebaseOptions } from 'firebase/app'
import { connectAuthEmulator, getAuth, onAuthStateChanged, signInAnonymously, sendPasswordResetEmail, signInWithEmailAndPassword, signOut } from 'firebase/auth'
import { arrayUnion, collection, connectFirestoreEmulator, deleteDoc, doc, getDoc, getDocsFromServer, getFirestore, limit, onSnapshot, orderBy, query, runTransaction, setDoc, updateDoc, where, writeBatch, type FirestoreError } from 'firebase/firestore'
import * as F from '../../../web-shared/flow.ts'
import * as P from '../../../web-shared/products.ts'
import * as Shop from '../../../web-shared/shop.ts'
import { toFacts } from '../../../web-shared/slip.ts'
import type { Backend } from './store.tsx'

/** Bản thật: cùng Firestore và cùng luật bảo vệ với app. Trang web không có quyền gì hơn tài khoản đang đăng nhập. */
export function liveBackend(config: FirebaseOptions, emulator = false, name?: string): Backend {
  const app = initializeApp(config, name), auth = getAuth(app), db = getFirestore(app)
  auth.languageCode = 'vi'
  if (emulator) { connectAuthEmulator(auth, 'http://127.0.0.1:9099', { disableWarnings: true }); connectFirestoreEmulator(db, '127.0.0.1', 8080) }
  const orderRef = (id: string) => doc(db, 'orders', id), contactRef = (uid: string) => doc(db, 'contacts', uid)
  // Báo tức thì cho máy của khách (cloudflare/src/notify.js). Không báo được thì thôi, app vẫn tự kiểm tra.
  const ring = (what: { order: string } | { contact: string }) => { if (!emulator) void auth.currentUser?.getIdToken().then(t => fetch('https://nguyenbao-model3d.nguyenbao-model3d.workers.dev/notify', { method: 'POST', headers: { Authorization: 'Bearer ' + t, 'Content-Type': 'application/json' }, body: JSON.stringify(what) })).catch(() => {}) }
  const act: Backend['act'] = (id, a, by) => runTransaction(db, async tx => {
    const s = await tx.get(orderRef(id))
    if (!s.exists()) throw new F.Refuse(`Không tìm thấy đơn ${id}`)
    const before = F.toOrder(id, s.data())
    tx.update(orderRef(id), F.changedFields(before, F.apply(before, a, by, Date.now())) as {})
  }).then(() => ring({ order: id }))
  return {
    demo: false,
    onMe: cb => onAuthStateChanged(auth, async u => {
      if (!u) return cb(null)
      try {
        const p = (await getDoc(doc(db, 'users', u.uid))).data()
        if (p?.role !== 'ADMIN' && p?.role !== 'STAFF') return cb('Tài khoản này là tài khoản khách. Trang này chỉ dành cho người của tiệm.')
        cb({ uid: u.uid, name: p.name || 'Tiệm', email: u.email ?? '', isAdmin: p.role === 'ADMIN' })
      } catch { cb('Chưa đọc được quyền của tài khoản. Kiểm tra mạng rồi thử lại.') }
    }),
    signIn: async (email, password) => { await signInWithEmailAndPassword(auth, email.trim(), password) },
    resetPassword: email => sendPasswordResetEmail(auth, email.trim()),
    signOut: () => signOut(auth),
    watch: (me, cb) => {
      const fail = (e: FirestoreError) => cb({ error: e.code === 'permission-denied' ? 'Tài khoản này không còn quyền xem dữ liệu của tiệm.' : 'Mất kết nối tới máy chủ. Tải lại trang để thử lại.' })
      const stops = [
        onSnapshot(query(collection(db, 'orders'), orderBy('createdAt', 'desc'), limit(300)), s => cb({ orders: s.docs.map(d => F.toOrder(d.id, d.data())), error: '' }), fail),
        onSnapshot(query(collection(db, 'contacts'), orderBy('updatedAt', 'desc'), limit(100)), s => cb({ contacts: s.docs.map(d => F.toContact(d.id, d.data())) }), fail),
        onSnapshot(collection(db, 'products'), s => cb({ products: s.docs.map(d => P.toProduct(d.id, d.data())) }), fail),
        onSnapshot(collection(db, 'categories'), s => cb({ categories: s.docs.map(d => P.toCategory(d.id, d.data())).sort((a, b) => a.order - b.order) }), fail),
        // Giá vốn và lịch sử sửa: luật chỉ cho quản trị đọc
        ...me.isAdmin ? [onSnapshot(collection(db, 'productPrivate'), s => cb({ privates: Object.fromEntries(s.docs.map(d => [d.id, P.toPrivate(d.data())])) }), fail),
          onSnapshot(query(collection(db, 'users'), limit(500)), s => cb({ users: s.docs.map(d => Shop.toCustomer(d.id, d.data())) }), fail),
          onSnapshot(collection(db, 'campaigns'), s => cb({ campaigns: s.docs.map(d => Shop.toCampaign(d.id, d.data())) }), fail),
          onSnapshot(query(collection(db, 'reviews'), limit(300)), s => cb({ reviews: s.docs.map(d => Shop.toReview(d.id, d.data())).sort((a, b) => b.createdAt - a.createdAt) }), fail)] : [],
        onSnapshot(doc(db, 'settings', 'shop'), s => cb({ shop: Shop.toSettings(s.data()) }), fail),
      ]
      return () => stops.forEach(f => f())
    },
    // Đọc đơn, áp luật rồi chỉ ghi phần đã đổi trong cùng transaction, giống app: hai người bấm cùng lúc cũng không đè nhau
    act,
    openFromContact: async (c, cake, delivery, quote, by) => {
      // Thử phiếu trước khi tạo đơn, để phiếu sai không để lại đơn trống
      F.apply(F.orderFromContact('DH', c, cake, delivery, by, Date.now()), quote, by, Date.now())
      const counter = doc(db, 'counters', 'orders')
      const id = await runTransaction(db, async tx => {
        const n = (await tx.get(counter)).data()?.nextOrder
        if (typeof n !== 'number') throw new F.Refuse('Chưa có bộ đếm mã đơn. Mở app đặt thử một đơn trước đã.')
        const o = F.orderFromContact('DH' + n, c, cake, delivery, by, Date.now()), { id: _, custom: __, deal: ___, ...d } = o
        tx.update(counter, { nextOrder: n + 1 }); tx.set(orderRef(o.id), { ...d, proposal: {}, paid: false, depositPaid: false })
        return o.id
      })
      await act(id, quote, by)
      return id
    },
    say: (uid, text, by, order) => runTransaction(db, async tx => {
      const s = await tx.get(contactRef(uid)), next = F.sendContact(s.exists() ? F.toContact(uid, s.data()) : null, by, text, Date.now(), order)
      tx.update(contactRef(uid), { open: true, messages: next.messages, updatedAt: next.messages.at(-1)!.at })
    }).then(() => ring({ contact: uid })),
    saveProducts: async (edits, by, reason) => {
      const now = Date.now()
      // Mỗi món 2 lần ghi, một lô Firestore tối đa 500 lần ghi
      for (let i = 0; i < edits.length; i += 200) {
        const batch = writeBatch(db)
        for (const e of edits.slice(i, i + 200)) {
          const log = P.changes(e, by.name || 'Quản trị', now, reason)
          batch.set(doc(db, 'products', e.after.id), P.productDoc({ ...e.after, updatedAt: now }))
          batch.set(doc(db, 'productPrivate', e.after.id), { cost: e.costAfter, note: e.noteAfter, ...log.length ? { history: arrayUnion(...log) } : {} }, { merge: true })
        }
        await batch.commit()
      }
    },
    deleteDraft: async id => { const batch = writeBatch(db); batch.delete(doc(db, 'products', id)); batch.delete(doc(db, 'productPrivate', id)); await batch.commit() },
    saveSettings: s => setDoc(doc(db, 'settings', 'shop'), Shop.tidySettings(s), { merge: true }),
    saveCategories: async list => { const batch = writeBatch(db); list.forEach(({ id, ...c }) => batch.set(doc(db, 'categories', id), c)); await batch.commit() },
    deleteCategory: async id => {
      // Hỏi thẳng máy chủ, không tin số đếm đang hiện trên màn hình
      if (!(await getDocsFromServer(query(collection(db, 'products'), where('categoryId', '==', id), limit(1)))).empty) throw new F.Refuse('Danh mục còn sản phẩm, chuyển các món đó sang danh mục khác trước.')
      await deleteDoc(doc(db, 'categories', id))
    },
    saveCampaign: c => setDoc(doc(db, 'campaigns', c.code), Shop.campaignDoc(c), { merge: true }),
    deleteCampaign: code => deleteDoc(doc(db, 'campaigns', code)),
    hideReview: (id, hidden) => updateDoc(doc(db, 'reviews', id), { hidden }),
    setBlocked: (uid, blocked) => updateDoc(doc(db, 'users', uid), { blocked }),
    setRole: (uid, role) => updateDoc(doc(db, 'users', uid), { role }),
    readTalk: async (talk, cake) => {
      if (emulator || !talk.length) return null
      const token = await auth.currentUser?.getIdToken(), stop = AbortSignal.timeout(25_000)
      const r = await fetch('https://nguyenbao-model3d.nguyenbao-model3d.workers.dev/slip', { method: 'POST', signal: stop, headers: { Authorization: 'Bearer ' + token, 'Content-Type': 'application/json' }, body: JSON.stringify({ talk, cake, now: Date.now() }) })
      return r.ok ? toFacts((await r.json()).facts) : null
    },
    closeContact: uid => updateDoc(contactRef(uid), { open: false }),
  }
}

/** Khách thử dùng chung với app thật. Luật Firestore chỉ cho tài khoản dùng thử đụng vào đúng khách này (hàm desk trong firestore.rules). */
export const DEMO_CUSTOMER = 'H5MO6ClrVcg4FbieSwoF4cc1wkm1'

/** Nút dùng thử: vào thẳng bằng tài khoản ẩn danh, không mật khẩu. Tách phiên riêng để không đẩy tài khoản quản trị thật ra ngoài. */
export async function demoDesk(config: FirebaseOptions, emulator = false) {
  const real = liveBackend(config, emulator, 'demo'), auth = getAuth(getApp('demo')), db = getFirestore(getApp('demo'))
  await auth.authStateReady()
  const uid = (auth.currentUser ?? (await signInAnonymously(auth)).user).uid
  return {
    uid, real,
    watch: (cb: (part: { orders?: ReturnType<typeof F.toOrder>[]; contacts?: ReturnType<typeof F.toContact>[] }) => void) => {
      const fail = (e: FirestoreError) => console.warn('Chưa đọc được khách thử', e.code)
      const stops = [
        onSnapshot(query(collection(db, 'orders'), where('userId', '==', DEMO_CUSTOMER), limit(60)), s => cb({ orders: s.docs.map(d => F.toOrder(d.id, d.data())) }), fail),
        onSnapshot(doc(db, 'contacts', DEMO_CUSTOMER), s => cb({ contacts: s.exists() ? [F.toContact(s.id, s.data())] : [] }), fail),
      ]
      return () => stops.forEach(f => f())
    },
  }
}
