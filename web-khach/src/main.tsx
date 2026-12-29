import '@fontsource/be-vietnam-pro/400.css'
import '@fontsource/be-vietnam-pro/500.css'
import '@fontsource/be-vietnam-pro/600.css'
import '@fontsource-variable/phudu'
import './index.css'
import { lazy, StrictMode, Suspense } from 'react'
import { createRoot } from 'react-dom/client'

// Bản xem thử: ?kieu=a|b|c. Mỗi kiểu một gói riêng để đo đúng dung lượng của từng kiểu.
const q = new URLSearchParams(location.search).get('kieu')
const kieu = q === 'b' || q === 'c' ? q : 'a'
document.documentElement.dataset.kieu = kieu
const Trang = lazy(() => kieu === 'b' ? import('./kieu-b.tsx') : kieu === 'c' ? import('./kieu-c.tsx') : import('./kieu-a.tsx'))

createRoot(document.getElementById('root')!).render(<StrictMode><Suspense><Trang /></Suspense></StrictMode>)
