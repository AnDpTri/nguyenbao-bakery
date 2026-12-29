import { ChevronDown, Plus, Search } from 'lucide-react'
import { useMemo, useState } from 'react'
import { cn } from 'cn'
import { Link, useNavigate } from 'react-router'
import { CakeImage } from '@/components/cake'
import { Empty, PageHead, Tabs } from '@/components/parts'
import { Field, Form, Pick, Text, Warn } from '@/components/steps'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { vnd } from '@shared/flow.ts'
import * as P from '@shared/products.ts'
import { draftOf, MADE_HERE } from '@/lib/shop-photos'
import { useStore } from '@/lib/store'
import type { Category, Product, ProductPrivate, ProductStatus } from '@shared/types.ts'

export type Item = { p: Product; info: ProductPrivate; sold: number; margin: number | null; miss: string[] }
const SORTS: Record<string, [string, (a: Item, b: Item) => number]> = {
  name: ['Tên A–Z', (a, b) => a.p.name.localeCompare(b.p.name, 'vi')], sold: ['Bán nhiều trước', (a, b) => b.sold - a.sold], slow: ['Bán ít trước', (a, b) => a.sold - b.sold],
  margin: ['Lãi mỏng trước', (a, b) => (a.margin ?? 999) - (b.margin ?? 999)], price: ['Giá cao trước', (a, b) => b.p.price - a.p.price], new: ['Mới sửa trước', (a, b) => Math.max(b.p.updatedAt, b.p.createdAt) - Math.max(a.p.updatedAt, a.p.createdAt)] }
type Bulk = 'status' | 'price' | 'move'
export const Select = (p: React.ComponentProps<'select'>) => <span className="relative inline-flex"><select {...p} className={cn('h-8 w-full appearance-none rounded-md bg-input pr-8 pl-2 contrast-more:border pointer-coarse:h-11', p.className)} /><ChevronDown className="pointer-events-none absolute top-1/2 right-2 size-4 -translate-y-1/2 text-muted-foreground" /></span>

export function ProductsPage() {
  const { products, privates, categories, orders, now, saveProducts } = useStore(), go = useNavigate()
  const [q, setQ] = useState(''), [tab, setTab] = useState<ProductStatus | 'ALL'>('ALL'), [cat, setCat] = useState(''), [sort, setSort] = useState('name'), [picked, setPicked] = useState<Set<string>>(new Set()), [bulk, setBulk] = useState<[Bulk, Item[]] | null>(null), [adding, setAdding] = useState(false)
  const all = useMemo(() => { const n = P.sold(orders!, 30, now); return (products ?? []).map((p): Item => { const info = privates[p.id] ?? P.NO_PRIVATE; return { p, info, sold: n[p.id] ?? 0, margin: P.needsTalk(p) ? null : P.margin(p.price, info.cost), miss: P.blockers(p) } }) }, [products, privates, orders, now])
  if (!products) return <Empty title="Đang tải thực đơn…" />
  const key = P.plain(q.trim()), rows = all.filter(r => (tab === 'ALL' || r.p.status === tab) && (!cat || r.p.categoryId === cat) && P.plain(r.p.name + ' ' + r.p.sku).includes(key)).sort(SORTS[sort][1])
  const chosen = all.filter(r => picked.has(r.p.id)), every = rows.length > 0 && rows.every(r => picked.has(r.p.id)), label = (id: string) => categories.find(c => c.id === id)?.label ?? 'Chưa có danh mục'
  // Bánh của tiệm chưa có trong thực đơn: thêm một lượt, giá liên hệ
  const absent = MADE_HERE.filter(c => !products.some(p => p.id === 'tiem-' + c[0])), home = categories.find(c => c.id === 'kem') ?? categories[0]
  const toggle = (id: string) => setPicked(s => { const n = new Set(s); if (!n.delete(id)) n.add(id); return n })
  const box = 'size-4 accent-primary align-middle'
  return <>
    <PageHead title="Sản phẩm">{!!absent.length && home && <Button variant="secondary" onClick={() => setAdding(true)}>Thêm {absent.length} bánh tiệm đã làm</Button>}<Button asChild><Link to="/san-pham/moi"><Plus />Thêm món</Link></Button></PageHead>
    <div className="flex shrink-0 flex-wrap items-center gap-x-4 gap-y-2 border-b px-4 pb-2 lg:px-6">
      <Tabs label="Trạng thái" value={tab} onPick={setTab} items={[['ALL', 'Tất cả', all.length], ...(['SELLING', 'SOLD_OUT', 'DRAFT', 'STOPPED'] as const).map(s => [s, P.P_STATUS[s][0], all.filter(r => r.p.status === s).length] as [ProductStatus, string, number])]} />
      <div className="flex flex-1 flex-wrap justify-end gap-2">
        <Select aria-label="Danh mục" value={cat} onChange={e => setCat(e.target.value)}><option value="">Mọi danh mục</option>{categories.map(c => <option key={c.id} value={c.id}>{c.label}{c.hidden && ' (đang ẩn)'}</option>)}</Select>
        <Select aria-label="Sắp xếp" value={sort} onChange={e => setSort(e.target.value)}>{Object.entries(SORTS).map(([k, [t]]) => <option key={k} value={k}>{t}</option>)}</Select>
        <label className="relative w-full sm:w-56"><span className="sr-only">Tìm món</span><Search className="pointer-events-none absolute top-1/2 left-2 size-4 -translate-y-1/2 text-muted-foreground" /><Input type="search" value={q} onChange={e => setQ(e.target.value)} placeholder="Tên hoặc mã hàng" className="pl-8" /></label>
      </div>
    </div>
    {!!chosen.length && <div className="flex shrink-0 flex-wrap items-center gap-2 border-b bg-panel px-4 py-2 lg:px-6"><span className="mr-2 font-medium">Đang chọn {chosen.length} món</span>
      {([['status', 'Đổi trạng thái'], ['price', 'Đổi giá'], ['move', 'Chuyển danh mục']] as [Bulk, string][]).map(([k, t]) => <Button key={k} variant="secondary" className="bg-selected" onClick={() => setBulk([k, chosen])}>{t}</Button>)}<Button variant="ghost" onClick={() => setPicked(new Set())}>Bỏ chọn</Button></div>}
    <div className="min-h-0 flex-1 overflow-auto">
      {!rows.length ? all.length ? <Empty title="Không có món nào khớp bộ lọc"><Button variant="secondary" onClick={() => { setQ(''); setCat(''); setTab('ALL') }}>Xoá bộ lọc</Button></Empty> : <Empty title="Thực đơn chưa có món nào" /> : <>
        <table className="hidden w-full table-fixed xl:table">
          <colgroup><col className="w-14" /><col className="w-12" /><col /><col className="w-36" /><col className="w-32" /><col className="w-28" /><col className="w-20" /><col className="w-28" /><col className="w-44" /></colgroup>
          <thead className="sticky top-0 z-1 bg-background text-left text-muted-foreground shadow-[inset_0_-1px_var(--border)]"><tr className="h-8 *:px-2 *:font-medium *:first:pl-6 *:last:pr-6">
            <th scope="col"><input type="checkbox" className={box} aria-label="Chọn mọi món đang hiện" checked={every} onChange={() => setPicked(every ? new Set() : new Set(rows.map(r => r.p.id)))} /></th><th scope="col"><span className="sr-only">Ảnh</span></th><th scope="col">Món</th><th scope="col">Danh mục</th>
            <th scope="col" className="text-right">Giá bán</th><th scope="col" className="text-right">Giá vốn</th><th scope="col" className="text-right">Lãi gộp</th><th scope="col" className="text-right">Bán 30 ngày</th><th scope="col"><span className="pl-4">Trạng thái</span></th></tr></thead>
          <tbody>{rows.map(r => (
            <tr key={r.p.id} onClick={e => { if (!(e.target as Element).closest('a,button,input')) go('/san-pham/' + r.p.id) }} className={cn('h-11 cursor-pointer border-b *:truncate *:px-2 *:first:pl-6 *:last:pr-6', picked.has(r.p.id) ? 'bg-selected' : 'hover:bg-panel')}>
              <td><input type="checkbox" className={box} aria-label={'Chọn ' + r.p.name} checked={picked.has(r.p.id)} onChange={() => toggle(r.p.id)} /></td>
              <td><CakeImage p={r.p} className="size-8 rounded-sm object-cover" /></td>
              <td><Link to={'/san-pham/' + r.p.id} className="font-medium hover:underline">{r.p.name || 'Chưa đặt tên'}</Link>{r.p.sku && <span className="text-muted-foreground"> {r.p.sku}</span>}{!!r.miss.length && <span className="text-warning"> Thiếu {r.miss.join(', ').toLowerCase()}</span>}</td>
              <td>{label(r.p.categoryId)}</td><td className="text-right">{P.needsTalk(r.p) ? P.ASK_PRICE : vnd(r.p.price)}</td>
              <td className="text-right">{P.needsTalk(r.p) ? '' : r.info.cost ? vnd(r.info.cost) : <span className="text-muted-foreground">chưa có</span>}</td><td className={cn('text-right', r.margin !== null && r.margin < P.THIN_MARGIN && 'text-warning')}>{r.margin === null ? '' : r.margin + '%'}</td><td className="text-right">{r.sold}</td>
              <td><span className="pl-4"><Button variant="ghost" size="sm" className="h-6" aria-label={`${P.P_STATUS[r.p.status][0]}, đổi trạng thái ${r.p.name}`} onClick={() => setBulk(['status', [r]])}><Dot s={r.p.status} />{P.P_STATUS[r.p.status][0]}<ChevronDown className="text-muted-foreground" /></Button></span></td>
            </tr>))}</tbody>
        </table>
        <ul className="xl:hidden">{rows.map(r => <li key={r.p.id} className="border-b"><Link to={'/san-pham/' + r.p.id} className="flex items-center gap-3 px-4 py-2 lg:px-6"><CakeImage p={r.p} className="size-12 rounded-md object-cover" /><span className="min-w-0 flex-1"><span className="block truncate font-medium">{r.p.name}</span><span className="block truncate text-muted-foreground">{label(r.p.categoryId)}, bán {r.sold} trong 30 ngày</span></span><span className="text-right"><span className="block">{P.needsTalk(r.p) ? P.ASK_PRICE : vnd(r.p.price)}</span><span className="flex items-center justify-end gap-1.5 text-muted-foreground"><Dot s={r.p.status} />{P.P_STATUS[r.p.status][0]}</span></span></Link></li>)}</ul>
      </>}
    </div>
    {adding && home && <Form title={`Thêm ${absent.length} bánh tiệm đã làm?`} hint={`Thêm vào danh mục “${home.label}” với ảnh, tên, mô tả và giá “Liên hệ”. Khách thấy ngay trong app và nhắn tiệm để hỏi; món nào không muốn bày thì chuyển sang Ngừng bán.`} ok={`Thêm ${absent.length} bánh`} close={() => setAdding(false)}
      run={async () => { const ok = await saveProducts(absent.map(c => ({ before: null, after: draftOf(c, home.id, Date.now()), costBefore: 0, costAfter: 0, noteBefore: '', noteAfter: '' })), 'Nạp từ ảnh bánh của tiệm', `Đã thêm ${absent.length} bánh vào thực đơn`); return ok }} />}
    {bulk && <BulkForm key={bulk[0]} kind={bulk[0]} rows={bulk[1]} categories={categories} close={() => setBulk(null)} done={() => setPicked(new Set())} />}
  </>
}

export const Dot = ({ s }: { s: ProductStatus }) => <span aria-hidden className={cn('size-2 shrink-0 rounded-full', { SELLING: 'bg-success', SOLD_OUT: 'bg-warning', DRAFT: 'ring-1 ring-muted-foreground', STOPPED: 'bg-muted-foreground' }[s])} />

/** Đổi trạng thái, giá hoặc danh mục cho một hay nhiều món: xem trước kết quả, ghi lý do vào lịch sử. */
function BulkForm({ kind, rows, categories, close, done }: { kind: Bulk; rows: Item[]; categories: Category[]; close: () => void; done: () => void }) {
  const { saveProducts } = useStore(), one = rows.length === 1 ? rows[0].p : null
  const [to, setTo] = useState<ProductStatus>(one?.status ?? 'SOLD_OUT'), [down, setDown] = useState(0), [pct, setPct] = useState('5'), [cat, setCat] = useState(categories[0]?.id ?? ''), [why, setWhy] = useState('')
  const n = Math.min(90, Number(pct) || 0) * (down ? -1 : 1)
  // null: món còn thiếu thông tin nên chưa mở bán được
  const next = (r: Item): Product | null => kind === 'price' ? { ...r.p, price: P.needsTalk(r.p) ? r.p.price : P.percent(r.p.price, n) } : kind === 'move' ? { ...r.p, categoryId: cat } : (to === 'SELLING' || to === 'SOLD_OUT') && r.miss.length ? null : { ...r.p, status: to }
  const plan = rows.map(r => [r, next(r)] as const), blocked = plan.filter(x => !x[1]).map(x => x[0]), field = { price: 'price', move: 'categoryId', status: 'status' }[kind] as keyof Product
  const changed = plan.filter((x): x is readonly [Item, Product] => !!x[1] && x[1][field] !== x[0].p[field] && (kind !== 'price' || n !== 0))
  const run = async () => { const ok = await saveProducts(changed.map(([r, after]) => ({ before: r.p, after, costBefore: r.info.cost, costAfter: r.info.cost, noteBefore: r.info.note, noteAfter: r.info.note })), why.trim(), `Đã sửa ${changed.length} món` + (blocked.length ? `, bỏ qua ${blocked.length} món` : '')); if (ok) done(); return ok }
  return (
    <Form title={{ status: 'Đổi trạng thái', price: 'Đổi giá bán', move: 'Chuyển danh mục' }[kind]} hint={one?.name ?? `${rows.length} món đang chọn`} ok={changed.length ? `Áp dụng ${changed.length} món` : 'Chưa có thay đổi'} ready={!!changed.length} close={close} run={run}>
      {kind === 'status' && <div><Pick label="Trạng thái mới" value={to} set={setTo} items={(['SELLING', 'SOLD_OUT', 'DRAFT', 'STOPPED'] as const).map(s => [s, P.P_STATUS[s][0]])} /><p className="mt-1 text-muted-foreground">{P.P_STATUS[to][1]}.</p></div>}
      {kind === 'move' && <Field label="Danh mục mới">{id => <Select id={id} value={cat} onChange={e => setCat(e.target.value)}>{categories.map(c => <option key={c.id} value={c.id}>{c.label}</option>)}</Select>}</Field>}
      {kind === 'price' && <><Pick label="Đổi thế nào" value={down} set={setDown} items={[[0, 'Tăng'], [1, 'Giảm']]} /><Field label="Phần trăm" note="Làm tròn đến nghìn đồng. Đơn đã đặt giữ giá cũ, bánh kem giá liên hệ nên không đổi.">{id => <Input id={id} inputMode="numeric" value={pct} onChange={e => setPct(e.target.value.replace(/\D/g, '').slice(0, 2))} className="w-24" />}</Field>
        <ul className="max-h-48 overflow-y-auto">{changed.map(([r, p]) => { const loss = r.info.cost > 0 && p.price <= r.info.cost; return <li key={p.id} className="flex justify-between gap-4 py-0.5"><span className="truncate">{p.name}</span><span className={cn('shrink-0', loss && 'text-destructive')}>{vnd(r.p.price)} → {vnd(p.price)}{loss && ', lỗ'}</span></li> })}</ul></>}
      {!!blocked.length && <Warn>Bỏ qua {blocked.length} món còn thiếu thông tin: {blocked.slice(0, 3).map(r => r.p.name).join(', ')}.</Warn>}
      <Text label="Lý do" optional value={why} set={setWhy} maxLength={120} placeholder="Ví dụ: hết xoài, giá bơ tăng" note="Lưu vào lịch sử của món." />
    </Form>
  )
}
