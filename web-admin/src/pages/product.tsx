import { ImageUp, Images } from 'lucide-react'
import { useRef, useState, type FormEvent } from 'react'
import { cn } from 'cn'
import { Link, useNavigate, useParams } from 'react-router'
import { toast } from 'sonner'
import { BUILT_IN, CakeImage, shrink } from '@/components/cake'
import { Empty, Section } from '@/components/parts'
import { Field, Form, Money, Pick, Text } from '@/components/steps'
import { Button } from '@/components/ui/button'
import { Dialog, DialogContent, DialogDescription, DialogTitle } from '@/components/ui/dialog'
import { Input } from '@/components/ui/input'
import { vnd, when } from '@shared/flow.ts'
import * as P from '@shared/products.ts'
import { MADE_HERE, photoUrl } from '@/lib/shop-photos'
import { useStore } from '@/lib/store'
import type { Product, ProductPrivate } from '@shared/types.ts'
import { Dot, Select } from './products'

const BLANK: Product = { id: '', name: '', categoryId: '', price: 0, sized: true, unit: '', description: '', bestSeller: false, imageKey: 'bow', imageUrl: '', status: 'DRAFT', ingredients: '', createdAt: 0, sku: '', allergens: [], allergensChecked: false, storage: '', leadHours: 0, dailyLimit: 0, updatedAt: 0 }

export function ProductPage() {
  const { id } = useParams(), { products, privates, categories } = useStore()
  if (!products) return <Empty title="Đang tải thực đơn…" />
  const p = id === 'moi' ? { ...BLANK, categoryId: categories[0]?.id ?? '' } : products.find(x => x.id === id)
  if (!p) return <Empty title="Món này không còn trong thực đơn"><Link to="/san-pham" className="text-foreground underline">Về danh sách sản phẩm</Link></Empty>
  // Theo mã món: dữ liệu máy chủ đổi giữa chừng không xoá phần đang gõ
  return <Editor key={id} start={p} info={privates[p.id] ?? P.NO_PRIVATE} />
}

const shown = (v: string) => v.startsWith('data:image') ? 'ảnh tải lên' : v || 'trống'

function Editor({ start, info }: { start: Product; info: ProductPrivate }) {
  const { categories, saveProducts, deleteDraft, now } = useStore(), go = useNavigate(), isNew = !start.id, file = useRef<HTMLInputElement>(null)
  const [first] = useState({ p: start, info }), [p, setP] = useState(start), [cost, setCost] = useState(info.cost), [note, setNote] = useState(info.note), [why, setWhy] = useState(''), [busy, setBusy] = useState(false), [asking, setAsking] = useState(false), [album, setAlbum] = useState(false)
  const set = (x: Partial<Product>) => setP(o => ({ ...o, ...x })), miss = P.blockers(p), m = P.margin(p.price, cost), stuck = P.visible(p) && miss.length > 0
  const dirty = JSON.stringify([p, cost, note]) !== JSON.stringify([first.p, first.info.cost, first.info.note])
  const save = async (e: FormEvent) => {
    e.preventDefault(); if (busy || stuck || p.name.trim().length < 2) return
    setBusy(true)
    const t = Date.now(), after = { ...P.tidy(p), ...isNew ? { id: P.newId(p.name, t), createdAt: t } : {} }
    if (await saveProducts([{ before: isNew ? null : first.p, after, costBefore: first.info.cost, costAfter: cost, noteBefore: first.info.note, noteAfter: note.trim() }], why.trim(), `Đã lưu “${after.name}”, ${P.P_STATUS[after.status][0].toLowerCase()}`)) go('/san-pham')
    else setBusy(false)
  }
  const upload = async (f?: File) => { if (f) try { set({ imageUrl: await shrink(f) }) } catch (e) { toast.error((e as Error).message) } }
  const num = (label: string, k: 'leadHours' | 'dailyLimit', max: number, hint: string) => <Field label={label} note={hint}>{id => <Input id={id} inputMode="numeric" placeholder="0" value={p[k] || ''} onChange={e => set({ [k]: Math.min(max, Number(e.target.value.replace(/\D/g, '')) || 0) })} className="w-24" />}</Field>

  return (
    <form onSubmit={save} className="flex min-h-0 flex-1 flex-col">
      <header className="flex min-h-14 shrink-0 flex-wrap items-center gap-2 border-b px-4 py-2 lg:px-6">
        <h1 className="min-w-0 flex-1 truncate text-xl font-semibold"><Link to="/san-pham" className="font-normal text-muted-foreground hover:text-foreground hover:underline">Sản phẩm</Link><span className="px-2 font-normal text-muted-foreground">/</span>{isNew ? 'Món mới' : first.p.name}</h1>
        {(stuck || p.name.trim().length < 2) && dirty && <p className="text-warning">{stuck ? `Còn thiếu ${miss.join(', ').toLowerCase()}. Bổ sung hoặc lưu bản nháp.` : 'Nhập tên bánh.'}</p>}
        <Button type="submit" disabled={busy || !dirty || stuck || p.name.trim().length < 2}>{busy ? 'Đang lưu…' : p.status === 'DRAFT' ? 'Lưu bản nháp' : 'Lưu'}</Button>
      </header>
      <div className="flex min-h-0 flex-1 flex-col overflow-y-auto lg:flex-row lg:overflow-hidden">
        <div className="min-w-0 flex-1 *:lg:px-6 lg:overflow-y-auto">
          <Section title="Món"><div className="flex max-w-2xl flex-col gap-4">
            <Text label="Tên bánh" value={p.name} set={name => set({ name })} maxLength={40} autoFocus={isNew} />
            <div className="grid gap-4 sm:grid-cols-2"><Field label="Danh mục">{id => <Select id={id} value={p.categoryId} onChange={e => set({ categoryId: e.target.value })}>{!categories.some(c => c.id === p.categoryId) && <option value={p.categoryId}>Chưa chọn</option>}{categories.map(c => <option key={c.id} value={c.id}>{c.label}{c.hidden && ' (đang ẩn)'}</option>)}</Select>}</Field>
              <Text label="Mã hàng" optional value={p.sku} set={sku => set({ sku })} maxLength={20} placeholder="Ví dụ: BK-001" /></div>
            <Text label="Mô tả" area value={p.description} set={description => set({ description })} maxLength={300} note={`Từ 20 ký tự. Đang có ${p.description.trim().length}.`} />
            <label className="flex items-center gap-2"><input type="checkbox" className="size-4 accent-primary" checked={p.bestSeller} onChange={e => set({ bestSeller: e.target.checked })} />Gắn nhãn “Tiệm gợi ý”</label>
          </div></Section>
          <Section title="Giá và lãi" hint="Chỉ quản trị thấy giá vốn"><div className="flex max-w-2xl flex-col gap-4">
            <Pick label="Cách bán" value={p.sized ? 1 : 0} set={v => set({ sized: v === 1 })} items={[[1, 'Bánh kem, chọn cỡ'], [0, 'Theo đơn vị']]} />
            {P.needsTalk(p) ? <><p className="text-muted-foreground">Bánh kem không niêm yết giá: khách thấy “{P.ASK_PRICE}”, tiệm báo giá trong phiếu chốt sau khi trao đổi.</p>{!p.sized && <div className="max-w-60"><Text label="Đơn vị bán" value={p.unit} set={unit => set({ unit })} maxLength={20} placeholder="miếng, hộp 4 cái" /></div>}</> : <>
            <div className="grid gap-4 sm:grid-cols-3"><Money label="Giá mỗi đơn vị" value={p.price} set={price => set({ price })} /><Money label="Giá vốn mỗi đơn vị" value={cost} set={setCost} /><Text label="Đơn vị bán" value={p.unit} set={unit => set({ unit })} maxLength={20} placeholder="miếng, hộp 4 cái" /></div>
            <p className={cn(m !== null && m < P.THIN_MARGIN ? 'text-warning' : 'text-muted-foreground')}>{m === null ? 'Nhập tiền nguyên liệu và hộp để biết lãi.' : `Lãi gộp ${vnd(p.price - cost)}, bằng ${m}% giá bán.`}{!isNew && p.price !== first.p.price && ` Giá mới áp cho đơn đặt từ bây giờ, đơn cũ giữ ${vnd(first.p.price)}.`}</p></>}
          </div></Section>
          <Section title="Sức làm"><div className="flex flex-wrap gap-x-12 gap-y-4">{num('Khách phải đặt trước (giờ)', 'leadHours', 168, 'Để trống là không cần.')}{num('Làm được tối đa mỗi ngày', 'dailyLimit', 9999, 'Vượt mức vẫn gửi đơn được, tiệm được báo trước khi nhận.')}</div></Section>
          <details className="border-t px-4 py-4"><summary className="cursor-pointer text-base font-semibold">Thành phần, dị ứng, bảo quản <span className="font-normal text-muted-foreground">(tùy chọn)</span></summary><div className="mt-3 flex max-w-2xl flex-col gap-4">
            <Text label="Thành phần chính" area value={p.ingredients} set={ingredients => set({ ingredients })} maxLength={200} placeholder="Bột mì, trứng, sữa, bơ" />
            <fieldset><legend className="mb-1 font-medium">Có chất dễ gây dị ứng</legend><div className="flex flex-wrap gap-x-6 gap-y-2">{P.ALLERGENS.map(a => <label key={a} className="flex items-center gap-2"><input type="checkbox" className="size-4 accent-primary" checked={p.allergens.includes(a)} onChange={e => set({ allergens: e.target.checked ? [...p.allergens, a] : p.allergens.filter(x => x !== a), allergensChecked: true })} />{a}</label>)}
              <label className="flex items-center gap-2"><input type="checkbox" className="size-4 accent-primary" checked={p.allergensChecked && !p.allergens.length} onChange={e => set({ allergens: [], allergensChecked: e.target.checked })} />Không có chất nào</label></div></fieldset>
            <Text label="Bảo quản, hạn dùng" value={p.storage} set={storage => set({ storage })} maxLength={120} placeholder="Ngăn mát 2–6°C, dùng trong 2 ngày" />
          </div></details>
          <Section title="Nội bộ"><div className="flex max-w-2xl flex-col gap-4"><Text label="Ghi chú, khách không thấy" optional area value={note} set={setNote} maxLength={300} placeholder="Công thức, nơi lấy nguyên liệu" />{!isNew && <Text label="Lý do sửa lần này" optional value={why} set={setWhy} maxLength={120} placeholder="Ví dụ: giá bơ tăng" />}</div></Section>
        </div>
        <aside aria-label="Ảnh, trạng thái và lịch sử" className="shrink-0 border-t bg-panel lg:w-[350px] lg:overflow-y-auto lg:border-t-0 lg:border-l">
          <Section title="Trạng thái"><div className="flex flex-col"><Select aria-label="Trạng thái" className="bg-selected" value={p.status} onChange={e => set({ status: e.target.value as Product['status'] })}>{(['SELLING', 'SOLD_OUT', 'DRAFT', 'STOPPED'] as const).map(s => <option key={s} value={s}>{P.P_STATUS[s][0]}</option>)}</Select></div><p className="mt-2 flex items-center gap-2 text-muted-foreground"><Dot s={p.status} />{P.P_STATUS[p.status][1]}.</p></Section>
          <Section title="Ảnh"><CakeImage p={p} className="aspect-square w-full rounded-md object-cover" />
            <div className="mt-2 flex flex-wrap gap-2"><input ref={file} type="file" accept="image/*" hidden onChange={e => { void upload(e.target.files?.[0]); e.target.value = '' }} /><Button type="button" variant="secondary" className="bg-selected" onClick={() => file.current?.click()}><ImageUp />Tải ảnh lên</Button><Button type="button" variant="secondary" className="bg-selected" onClick={() => setAlbum(true)}><Images />Bánh tiệm đã làm</Button>{p.imageUrl && <Button type="button" variant="ghost" onClick={() => set({ imageUrl: '' })}>Dùng ảnh có sẵn</Button>}</div>
            {!p.imageUrl && <div role="group" aria-label="Ảnh có sẵn" className="mt-3 grid grid-cols-9 gap-1">{BUILT_IN.map(k => <button key={k} type="button" aria-label={'Ảnh ' + k} aria-pressed={p.imageKey === k} onClick={() => set({ imageKey: k })} className={cn('rounded-sm', p.imageKey === k ? 'ring-2 ring-ring' : 'opacity-60 hover:opacity-100')}><CakeImage p={{ imageKey: k, imageUrl: '' }} className="aspect-square w-full rounded-sm object-cover" /></button>)}</div>}</Section>
          {!!info.history.length && <Section title="Lịch sử sửa" hint={`${info.history.length} lần`}><ol className="flex flex-col gap-2">{info.history.toReversed().slice(0, 30).map((h, i) => <li key={i}><p className="break-words">{h.field}{(h.from || h.to) && `: ${shown(h.from)} → ${shown(h.to)}`}</p><p className="text-xs text-muted-foreground">{h.by}, {when(h.at, now)}{h.reason && '. ' + h.reason}</p></li>)}</ol></Section>}
          {!isNew && <div className="border-t px-4 py-4">{first.p.status === 'DRAFT' ? <Button type="button" variant="destructive" onClick={() => setAsking(true)}>Xóa bản nháp</Button> : <p className="text-muted-foreground">Món đã từng bán thì không xóa được, chuyển sang Ngừng bán để giữ lịch sử đơn.</p>}</div>}
        </aside>
      </div>
      {album && <Dialog open onOpenChange={setAlbum}><DialogContent className="sm:max-w-3xl"><div className="px-6 pt-5 pr-12 pb-4"><DialogTitle>Bánh tiệm đã làm</DialogTitle><DialogDescription className="mt-1">{MADE_HERE.length} ảnh từ trang Facebook của tiệm. Chọn một ảnh để dùng cho món này.</DialogDescription></div>
        <ul className="grid min-h-0 grid-cols-2 gap-4 overflow-y-auto px-6 pt-0.5 pb-6 sm:grid-cols-4">{MADE_HERE.map(([n, name, description]) => <li key={n}><button type="button" className="block w-full rounded-md text-left" onClick={() => { set({ imageUrl: photoUrl(n), ...p.name.trim() ? {} : { name }, ...p.description.trim() ? {} : { description } }); setAlbum(false) }}><img src={photoUrl(n)} alt="" loading="lazy" className={cn('aspect-square w-full rounded-md object-cover', p.imageUrl === photoUrl(n) && 'ring-2 ring-ring')} /><span className="mt-1 block">{name}</span></button></li>)}</ul></DialogContent></Dialog>}
      {asking && <Form danger title={`Xóa bản nháp “${first.p.name}”?`} hint="Bản nháp chưa từng bán nên xóa không ảnh hưởng đơn nào. Không khôi phục được." ok="Xóa bản nháp" close={() => setAsking(false)} run={async () => { const ok = await deleteDraft(first.p.id, `Đã xóa bản nháp “${first.p.name}”`); if (ok) go('/san-pham'); return ok }} />}
    </form>
  )
}
