import { ArrowDown, ArrowUp, Plus, Star } from 'lucide-react'
import { useEffect, useMemo, useState } from 'react'
import { cn } from 'cn'
import { Link, NavLink, useParams } from 'react-router'
import { Empty, PageHead, Section, Tabs } from '@/components/parts'
import { Field, Form, Money, Pick, Text } from '@/components/steps'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import * as F from '@shared/flow.ts'
import { newId, visible } from '@shared/products.ts'
import * as Shop from '@shared/shop.ts'
import { useStore } from '@/lib/store'
import type { Campaign, Category, ShopSettings } from '@shared/types.ts'
import { Select } from './products'

const PAGES = [['', 'Thông tin tiệm'], ['danh-muc', 'Danh mục'], ['voucher', 'Voucher'], ['danh-gia', 'Đánh giá']] as const

/** Trang Cửa hàng: bốn mục cài đặt ít khi đụng tới, gom một chỗ để thanh bên chỉ còn việc hằng ngày. */
export function ShopPage() {
  const { muc = '' } = useParams()
  return <>
    <PageHead title="Cửa hàng" />
    <nav aria-label="Mục cửa hàng" className="flex shrink-0 gap-0.5 overflow-x-auto border-b px-2 pb-2 lg:px-4">
      {PAGES.map(([k, t]) => <NavLink key={k} to={'/cua-hang' + (k && '/' + k)} end className={({ isActive }) => cn('flex h-8 shrink-0 items-center rounded-md px-2 whitespace-nowrap pointer-coarse:h-11', isActive ? 'bg-selected font-medium' : 'text-muted-foreground hover:bg-accent hover:text-foreground')}>{t}</NavLink>)}
    </nav>
    {muc === '' ? <Info /> : muc === 'danh-muc' ? <Categories /> : muc === 'voucher' ? <Vouchers /> : muc === 'danh-gia' ? <Reviews /> : <Empty title="Không có mục này" />}
  </>
}

/** Công tắc bật tắt, đọc được bằng bàn phím và trình đọc màn hình */
export function Switch({ on, set, label, disabled }: { on: boolean; set: (v: boolean) => void; label: string; disabled?: boolean }) {
  return <button type="button" role="switch" aria-checked={on} aria-label={label} disabled={disabled} onClick={() => set(!on)} className={cn('relative h-5 w-9 shrink-0 rounded-full transition-colors disabled:opacity-50 pointer-coarse:my-3', on ? 'bg-primary' : 'bg-muted-foreground/50')}>
    <span className={cn('absolute top-0.5 left-0.5 size-4 rounded-full bg-background transition-transform', on && 'translate-x-4')} /></button>
}

function Info() {
  const { shop, manage } = useStore(), [edit, setEdit] = useState<Partial<ShopSettings>>({}), [busy, setBusy] = useState(false)
  // Chỉ giữ phần đang sửa: máy khác lưu mục khác thì mục đó vẫn cập nhật
  const s = { ...shop, ...edit }, put = <K extends keyof ShopSettings>(k: K) => (v: ShopSettings[K]) => setEdit(e => ({ ...e, [k]: v }))
  const dirty = Object.entries(edit).some(([k, v]) => v !== shop[k as keyof ShopSettings]), problem = Shop.settingsProblem(s), missing = Shop.missingLegal(shop)
  useEffect(() => { if (!dirty) return; const stay = (e: BeforeUnloadEvent) => e.preventDefault(); addEventListener('beforeunload', stay); return () => removeEventListener('beforeunload', stay) }, [dirty])
  const save = async () => { setBusy(true); if (await manage(b => b.saveSettings(edit), 'Đã lưu, app của khách đổi theo ngay')) setEdit({}); setBusy(false) }
  return <>
    <div className="min-h-0 flex-1 overflow-auto"><div className="mx-auto max-w-3xl lg:mx-0 lg:px-2">
      <Section title="Nhận đơn">
        <div className="flex items-center justify-between gap-4 pb-3"><div><p className="font-medium">{s.acceptingOrders ? 'Tiệm đang nhận đơn' : 'Tiệm đang tạm nghỉ'}</p><p className="text-muted-foreground">{s.acceptingOrders ? 'Khách đặt bánh bình thường.' : 'Khách chỉ xem thực đơn, không đặt được.'}</p></div><Switch label="Nhận đơn" on={s.acceptingOrders} set={put('acceptingOrders')} /></div>
        <Text label="Thông báo cho khách" optional value={s.notice} set={put('notice')} maxLength={120} placeholder="Ví dụ: Tiệm nghỉ Tết từ 28/1 đến 3/2" note="Hiện ở giỏ hàng trong app." />
      </Section>
      <Section title="Liên hệ và giờ mở cửa"><div className="grid gap-4 sm:grid-cols-2">
        <Text label="Số điện thoại, Zalo" value={s.phone} set={put('phone')} maxLength={15} /><Text label="Giờ mở cửa" value={s.openHours} set={put('openHours')} maxLength={40} />
        <div className="sm:col-span-2"><Text label="Địa chỉ tiệm" value={s.address} set={put('address')} maxLength={120} /></div></div>
      </Section>
      <Section title="Giao hàng"><div className="grid gap-4 sm:grid-cols-2"><Money label="Phí giao nội thành" value={s.shippingFee} set={put('shippingFee')} /><Money label="Miễn phí giao cho đơn từ" value={s.freeShipFrom} set={put('freeShipFrom')} /></div></Section>
      <Section title="Tài khoản nhận cọc"><p className="mb-3 text-muted-foreground">Khách quét mã QR để chuyển cọc. Để trống số tài khoản thì app ẩn nút chuyển khoản.</p>
        <div className="grid gap-4 sm:grid-cols-3">
          <Field label="Ngân hàng">{id => <Select id={id} value={s.bankBin} onChange={e => setEdit(x => ({ ...x, bankBin: e.target.value, bankName: Shop.BANKS.find(b => b[1] === e.target.value)?.[0] ?? '' }))}>{!Shop.BANKS.some(b => b[1] === s.bankBin) && <option value={s.bankBin}>{s.bankName || 'Chọn ngân hàng'}</option>}{Shop.BANKS.map(([n, b]) => <option key={b} value={b}>{n}</option>)}</Select>}</Field>
          <Text label="Số tài khoản" value={s.bankAccount} set={v => put('bankAccount')(v.replace(/\D/g, ''))} maxLength={19} /><Text label="Tên chủ tài khoản" value={s.bankOwner} set={put('bankOwner')} maxLength={50} /></div>
      </Section>
      <Section title="Thông tin pháp lý" hint={missing.length ? `còn trống ${missing.length} mục` : undefined}><p className="mb-3 text-muted-foreground">Khách thấy đúng những gì bạn điền. Chỉ điền theo giấy tờ thật, chưa có thì để trống.</p>
        <div className="grid gap-4 sm:grid-cols-2"><Text label="Tên đăng ký kinh doanh" value={s.legalName} set={put('legalName')} maxLength={100} /><Text label="Người đại diện" value={s.ownerName} set={put('ownerName')} maxLength={60} />
          <Text label="Mã số hộ kinh doanh, thuế" value={s.businessNo} set={put('businessNo')} maxLength={30} /><Text label="Số giấy an toàn thực phẩm" value={s.foodCert} set={put('foodCert')} maxLength={60} /><Text label="Email liên hệ" value={s.email} set={put('email')} maxLength={80} /></div>
      </Section>
    </div></div>
    {dirty && <div className="flex shrink-0 items-center gap-2 border-t bg-background px-4 py-3 lg:px-6"><p className={cn('min-w-0 flex-1', problem ? 'text-warning' : 'text-muted-foreground')}>{problem || 'Có thay đổi chưa lưu.'}</p><Button variant="secondary" onClick={() => setEdit({})} disabled={busy}>Bỏ thay đổi</Button><Button onClick={save} disabled={!!problem || busy}>{busy ? 'Đang ghi…' : 'Lưu cài đặt'}</Button></div>}
  </>
}

const NEW: Category = { id: '', label: '', order: 0, hidden: false, description: '', imageKey: 'bow' }
function Categories() {
  const { categories, products, manage } = useStore(), [edit, setEdit] = useState<Category | null>(null), [drop, setDrop] = useState<Category | null>(null), [busy, setBusy] = useState(false)
  const count = (id: string) => (products ?? []).filter(p => p.categoryId === id)
  const move = async (i: number, to: number) => { setBusy(true); await manage(b => b.saveCategories(Shop.moveCategory(categories, i, to)), ''); setBusy(false) }
  const problem = edit ? Shop.categoryProblem(edit.label, edit.id, categories) : ''
  const save = () => { const label = edit!.label.trim(), max = Math.max(0, ...categories.map(c => c.order)); return manage(b => b.saveCategories([{ ...edit!, label, description: edit!.description.trim(), id: edit!.id || newId(label, Date.now()), order: edit!.id ? edit!.order : max + 1 }]), `Đã lưu danh mục “${label}”`) }
  return <div className="min-h-0 flex-1 overflow-auto">
    <div className="flex items-center justify-between gap-4 border-b px-4 py-2 lg:px-6"><p className="text-muted-foreground">Thứ tự ở đây là thứ tự khách thấy trong app.</p><Button onClick={() => setEdit(NEW)}><Plus />Thêm danh mục</Button></div>
    {!categories.length ? <Empty title="Chưa có danh mục nào" /> : <ul>{categories.map((c, i) => { const l = count(c.id), n = l.filter(visible).length; return (
      <li key={c.id} className="flex items-center gap-2 border-b px-4 py-2 lg:px-6">
        <div className="min-w-0 flex-1"><p className="font-medium">{c.label}{c.hidden && <span className="font-normal text-muted-foreground"> (đang ẩn với khách)</span>}</p><p className="truncate text-muted-foreground">{l.length ? `${l.length} món, khách thấy ${c.hidden ? 0 : n}` : 'Chưa có món nào'}{c.description && `. ${c.description}`}</p></div>
        <Button variant="ghost" size="icon" aria-label={`Đưa ${c.label} lên trên`} disabled={busy || i === 0} onClick={() => move(i, i - 1)}><ArrowUp /></Button><Button variant="ghost" size="icon" aria-label={`Đưa ${c.label} xuống dưới`} disabled={busy || i === categories.length - 1} onClick={() => move(i, i + 1)}><ArrowDown /></Button>
        <Button variant="secondary" onClick={() => setEdit(c)}>Sửa</Button>{!l.length && <Button variant="ghost" className="text-destructive" onClick={() => setDrop(c)}>Xoá</Button>}
      </li>) })}</ul>}
    {edit && <Form title={edit.id ? 'Sửa danh mục' : 'Thêm danh mục'} ok="Lưu" ready={!problem} why={edit.label ? problem : ''} close={() => setEdit(null)} run={save}>
      <Text label="Tên danh mục" value={edit.label} set={label => setEdit({ ...edit, label })} maxLength={30} autoFocus placeholder="Ví dụ: Bánh Trung thu" /><Text label="Mô tả ngắn" optional value={edit.description} set={description => setEdit({ ...edit, description })} maxLength={80} />
      <div className="flex items-center justify-between gap-4"><div><p className="font-medium">Khách thấy danh mục này</p><p className="text-muted-foreground">Tắt khi hết mùa, món bên trong vẫn giữ nguyên.</p></div><Switch label="Khách thấy danh mục" on={!edit.hidden} set={v => setEdit({ ...edit, hidden: !v })} /></div></Form>}
    {drop && <Form title={`Xoá danh mục “${drop.label}”?`} hint="Danh mục đang trống nên không món nào bị ảnh hưởng." ok="Xoá danh mục" danger close={() => setDrop(null)} run={() => manage(b => b.deleteCategory(drop.id), `Đã xoá danh mục “${drop.label}”`)} />}
  </div>
}

function Vouchers() {
  const { campaigns, orders, now, manage } = useStore(), [adding, setAdding] = useState(false), [drop, setDrop] = useState<Campaign | null>(null), [f, setF] = useState<Shop.NewCampaign>({ code: '', title: '', kind: 'AMOUNT', value: 0, maxOff: 0, minOrder: 0, days: 30 })
  if (!campaigns) return <Empty title="Đang tải voucher…" />
  const set = <K extends keyof Shop.NewCampaign>(k: K) => (v: Shop.NewCampaign[K]) => setF(x => ({ ...x, [k]: v })), problem = Shop.campaignProblem(f, campaigns.map(c => c.code)), shown = problem ? null : Shop.makeCampaign(f, now)
  const used = (c: Campaign) => orders!.filter(o => o.status !== 'CANCELLED' && o.note.includes('Voucher: ' + c.title)).length
  return <div className="min-h-0 flex-1 overflow-auto">
    <div className="flex items-center justify-between gap-4 border-b px-4 py-2 lg:px-6"><p className="text-muted-foreground">Khách nhập mã trong mục Ưu đãi của app để nhận vào ví, mỗi người một lần.</p><Button onClick={() => setAdding(true)}><Plus />Tạo mã</Button></div>
    {!campaigns.length ? <Empty title="Chưa có mã nào">Tạo mã rồi đăng lên Facebook hoặc Zalo của tiệm để kéo khách về app.</Empty> : <ul>{campaigns.toSorted((a, b) => Number(b.active && !Shop.expired(b, now)) - Number(a.active && !Shop.expired(a, now)) || a.code.localeCompare(b.code)).map(c => { const old = Shop.expired(c, now); return (
      <li key={c.code} className="flex items-center gap-4 border-b px-4 py-2 lg:px-6">
        <div className="min-w-0 flex-1"><p><span className="font-semibold">{c.code}</span> <span>{c.title}</span></p><p className="text-muted-foreground">{c.detail}. {old ? 'Hết hạn ' + F.dmy(c.expiresAt) : c.expiresAt ? 'Đến ' + F.dmy(c.expiresAt) : 'Không hết hạn'}. {used(c) ? `Đã dùng trong ${used(c)} đơn` : 'Chưa đơn nào dùng'}.</p></div>
        <span className="hidden w-20 text-right text-muted-foreground sm:block">{old ? 'Hết hạn' : c.active ? 'Đang chạy' : 'Tạm dừng'}</span><Switch label={`Chạy mã ${c.code}`} on={c.active && !old} disabled={old} set={v => void manage(b => b.saveCampaign({ ...c, active: v }), v ? `Mã ${c.code} đang chạy` : `Đã tạm dừng mã ${c.code}`)} />
        <Button variant="ghost" className="text-destructive" onClick={() => setDrop(c)}>Xoá</Button>
      </li>) })}</ul>}
    {adding && <Form title="Tạo mã giảm giá" ok="Tạo mã" ready={!!shown} why={f.code && f.title ? problem : ''} close={() => setAdding(false)} run={async () => { const ok = await manage(b => b.saveCampaign(shown!), `Đã tạo mã ${shown!.code}`); if (ok) setF({ ...f, code: '', title: '', value: 0 }); return ok }}>
      <Text label="Mã khách nhập" value={f.code} set={v => set('code')(v.toUpperCase().replace(/[^A-Z0-9]/g, ''))} maxLength={16} autoFocus placeholder="NAMMOI2027" /><Text label="Tên voucher" value={f.title} set={set('title')} maxLength={40} placeholder="Năm mới giảm 30.000đ" />
      <Pick label="Kiểu giảm" value={f.kind} set={k => setF(x => ({ ...x, kind: k, value: 0, maxOff: 0 }))} items={Object.entries(Shop.KIND) as [Shop.NewCampaign['kind'], string][]} />
      {f.kind === 'AMOUNT' && <Money label="Giảm bao nhiêu" value={f.value} set={set('value')} note="Tối đa 150.000đ." />}
      {f.kind === 'PERCENT' && <div className="grid grid-cols-2 gap-4"><Num label="Giảm bao nhiêu %" value={f.value} set={set('value')} note="1 đến 50." /><Money label="Giảm nhiều nhất" value={f.maxOff} set={set('maxOff')} note="Để trống là không chặn." /></div>}
      <div className="grid grid-cols-2 gap-4"><Money label="Đơn từ" value={f.minOrder} set={set('minOrder')} note="Để trống là mọi đơn." /><Num label="Dùng trong mấy ngày" value={f.days} set={set('days')} note="Để trống là không hết hạn." /></div>
      {shown && <p className="text-muted-foreground">Khách thấy: <span className="text-foreground">{shown.title}. {shown.detail}.</span></p>}</Form>}
    {drop && <Form title={`Xoá mã ${drop.code}?`} hint="Khách không nhập mã này được nữa. Ai đã nhận vào ví thì vẫn dùng được." ok="Xoá mã" danger close={() => setDrop(null)} run={() => manage(b => b.deleteCampaign(drop.code), `Đã xoá mã ${drop.code}`)} />}
  </div>
}
const Num = ({ label, value, set, note }: { label: string; value: number; set: (n: number) => void; note?: string }) => <Field label={label} note={note}>{id => <Input id={id} inputMode="numeric" placeholder="0" value={value || ''} onChange={e => set(Number(e.target.value.replace(/\D/g, '').slice(0, 3)))} className="text-right" />}</Field>

function Reviews() {
  const { reviews, products, manage } = useStore(), [k, setK] = useState(0)
  const seen = useMemo(() => (reviews ?? []).filter(r => !r.hidden), [reviews]), avg = seen.length ? seen.reduce((s, r) => s + r.stars, 0) / seen.length : 0
  if (!reviews) return <Empty title="Đang tải đánh giá…" />
  if (!reviews.length) return <Empty title="Chưa có đánh giá nào">Khách đánh giá được sau khi đơn hoàn thành, mỗi đơn một lần.</Empty>
  const rows = [reviews, reviews.filter(r => r.stars <= 3), reviews.filter(r => r.hidden)][k]
  return <div className="min-h-0 flex-1 overflow-auto">
    <div className="flex flex-wrap items-center gap-x-8 gap-y-2 border-b px-4 py-2 lg:px-6">{!!seen.length && <p><span className="text-base font-semibold">{avg.toFixed(1).replace('.', ',')}</span> <span className="text-muted-foreground">trên 5, từ {seen.length} đánh giá khách đang thấy</span></p>}
      <Tabs label="Lọc đánh giá" value={k} onPick={setK} items={[[0, 'Tất cả', reviews.length], [1, 'Từ 3 sao trở xuống', reviews.filter(r => r.stars <= 3).length], [2, 'Đã ẩn', reviews.filter(r => r.hidden).length]]} /></div>
    {!rows.length ? <Empty title="Nhóm này đang trống" /> : <ul>{rows.map(r => (
      <li key={r.orderId} className="flex items-start gap-4 border-b px-4 py-3 lg:px-6">
        <div className={cn('min-w-0 flex-1', r.hidden && 'text-muted-foreground')}><p className="flex flex-wrap items-center gap-x-3"><span className="flex" role="img" aria-label={`${r.stars} trên 5 sao`}>{[1, 2, 3, 4, 5].map(n => <Star key={n} className={cn('size-4', n <= r.stars ? 'fill-current' : 'text-muted-foreground')} />)}</span><span className="font-medium">{r.name}</span><Link to={'/don/' + r.orderId} className="text-muted-foreground underline">Đơn {r.orderId}</Link><span className="text-muted-foreground">{F.dmy(r.createdAt)}</span></p>
          {r.comment && <p className="mt-1">{r.comment}</p>}<p className="text-muted-foreground">{r.productIds.map(id => products?.find(p => p.id === id)?.name).filter(Boolean).join(', ')}</p></div>
        <Button variant="secondary" onClick={() => void manage(b => b.hideReview(r.orderId, !r.hidden), r.hidden ? 'Khách thấy lại đánh giá này' : 'Đã ẩn, khách không thấy nữa')}>{r.hidden ? 'Hiện lại' : 'Ẩn'}</Button>
      </li>))}</ul>}
  </div>
}
