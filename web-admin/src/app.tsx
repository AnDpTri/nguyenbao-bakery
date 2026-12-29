import { useEffect, useState } from 'react'
import { Route, Routes } from 'react-router'
import { Shell } from '@/components/shell'
import { Empty } from '@/components/parts'
import { StoreProvider, type Backend, type Me } from '@/lib/store'
import { ContactsPage } from '@/pages/contacts'
import { CustomersPage } from '@/pages/customers'
import { LedgerPage } from '@/pages/ledger'
import { LoginPage } from '@/pages/login'
import { OrderPage } from '@/pages/order'
import { OrdersPage } from '@/pages/orders'
import { ProductPage } from '@/pages/product'
import { ProductsPage } from '@/pages/products'
import { ReportPage } from '@/pages/report'
import { ShopPage } from '@/pages/shop'
import { TodayPage } from '@/pages/today'

/** Trên Hosting, cấu hình Firebase lấy từ địa chỉ có sẵn của Hosting nên không phải để khoá trong mã nguồn. Trên máy thì chạy bộ mẫu. */
async function connect(): Promise<Backend> {
  if (import.meta.env.VITE_EMULATOR) return (await import('@/lib/live')).liveBackend({ projectId: 'demo-nguyenbao', apiKey: 'demo' }, true)
  if (import.meta.env.DEV) return (await import('@/lib/demo')).demoBackend()
  // Mở bằng <trang>/quan-tri/?demo: vào thẳng, không cần đăng nhập. Khách thử Chi Lan nối thật với app, còn lại là bộ mẫu. Mất mạng thì vẫn xem được bộ mẫu.
  if (new URLSearchParams(location.search).has('demo')) {
    const desk = fetch('/__/firebase/init.json').then(async r => (await import('@/lib/live')).demoDesk(await r.json())).catch(e => { console.warn('Chưa nối được khách thử', e); return null })
    return (await import('@/lib/demo')).demoBackend(await Promise.race([desk, new Promise<null>(ok => setTimeout(ok, 8000, null))]))
  }
  const r = await fetch('/__/firebase/init.json')
  if (!r.ok) throw new Error()
  return (await import('@/lib/live')).liveBackend(await r.json())
}

export function App() {
  const [backend, setBackend] = useState<Backend | null>(null)
  const [me, setMe] = useState<Me | null | string | undefined>(undefined)
  const [broken, setBroken] = useState(false)
  useEffect(() => { connect().then(setBackend, () => setBroken(true)) }, [])
  useEffect(() => backend?.onMe(setMe), [backend])
  if (broken) return <Empty title="Chưa nối được với dữ liệu của tiệm">Trang chưa đọc được cấu hình Firebase. Kiểm tra mạng rồi tải lại trang.</Empty>
  if (!backend || me === undefined) return <Empty title="Đang mở…" />
  if (me === null || typeof me === 'string') return <LoginPage backend={backend} denied={me ?? ''} />
  return (
    <StoreProvider backend={backend} me={me} key={me.uid}>
      <Routes>
        <Route element={<Shell />}>
          <Route index element={<TodayPage />} />
          <Route path="don" element={<OrdersPage />} />
          <Route path="don/:id" element={<OrderPage />} />
          <Route path="lien-he/:uid?" element={<ContactsPage />} />
          {me.isAdmin && <><Route path="san-pham" element={<ProductsPage />} /><Route path="san-pham/:id" element={<ProductPage />} /><Route path="bao-cao" element={<ReportPage />} /><Route path="khach-hang" element={<CustomersPage />} /><Route path="cua-hang/:muc?" element={<ShopPage />} /></>}
          <Route path="so-thu-chi" element={<LedgerPage />} />
          <Route path="*" element={<Empty title="Không có trang này" />} />
        </Route>
      </Routes>
    </StoreProvider>
  )
}
