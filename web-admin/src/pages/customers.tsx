import { MoreHorizontal, Phone, Search } from 'lucide-react'
import { useMemo, useState } from 'react'
import { cn } from 'cn'
import { Link } from 'react-router'
import { Empty, PageHead, Pair, StatusText, Tabs, telLink } from '@/components/parts'
import { Form } from '@/components/steps'
import { Button } from '@/components/ui/button'
import { Dialog, DialogContent, DialogDescription, DialogTitle } from '@/components/ui/dialog'
import { DropdownMenu, DropdownMenuContent, DropdownMenuItem, DropdownMenuTrigger } from '@/components/ui/dropdown-menu'
import { Input } from '@/components/ui/input'
import * as F from '@shared/flow.ts'
import { plain } from '@shared/products.ts'
import { customerRows, type CustomerRow } from '@shared/shop.ts'
import { useStore } from '@/lib/store'

const ROLE = { ADMIN: 'Quản trị', STAFF: 'Nhân viên', CUSTOMER: 'Khách' }
const GROUPS: [string, (r: CustomerRow) => boolean][] = [['Tất cả', () => true], ['Đã mua', r => r.spent > 0], ['Cần lưu ý', r => r.cancelled >= 2 || r.u.blocked], ['Nhân viên', r => r.u.role !== 'CUSTOMER']]
const who = (r: CustomerRow) => r.u.name.trim() || 'Chưa có tên'

export function CustomersPage() {
  const { users, orders, contacts, me, now, manage } = useStore(), [q, setQ] = useState(''), [g, setG] = useState(0), [open, setOpen] = useState(''), [ask, setAsk] = useState<['block' | 'role', CustomerRow] | null>(null)
  const all = useMemo(() => customerRows(users ?? [], orders!), [users, orders])
  if (!users) return <Empty title="Đang tải khách hàng…" />
  const key = plain(q.trim()), num = q.replace(/\D/g, ''), rows = all.filter(r => GROUPS[g][1](r) && (!key || plain(r.u.name + ' ' + r.u.email).includes(key) || num.length >= 3 && r.u.phone.replace(/\D/g, '').includes(num))), one = all.find(r => r.u.uid === open)
  const menu = (r: CustomerRow) => r.u.uid !== me.uid && r.u.role !== 'ADMIN' && (
    <DropdownMenu><DropdownMenuTrigger asChild><Button variant="ghost" size="icon" aria-label={'Việc khác với ' + who(r)}><MoreHorizontal /></Button></DropdownMenuTrigger><DropdownMenuContent align="end" className="w-52">
      {!r.u.isGuest && <DropdownMenuItem onSelect={() => setAsk(['role', r])}>{r.u.role === 'STAFF' ? 'Thôi làm nhân viên' : 'Đặt làm nhân viên'}</DropdownMenuItem>}
      <DropdownMenuItem className={r.u.blocked ? '' : 'text-destructive'} onSelect={() => setAsk(['block', r])}>{r.u.blocked ? 'Bỏ chặn' : 'Chặn đặt hàng'}</DropdownMenuItem></DropdownMenuContent></DropdownMenu>)
  const tag = (r: CustomerRow) => r.u.blocked ? <span className="text-destructive">Đã chặn</span> : <span className={r.u.role === 'CUSTOMER' ? 'text-muted-foreground' : 'font-medium'}>{r.u.isGuest ? 'Khách vãng lai' : ROLE[r.u.role]}</span>
  return <>
    <PageHead title="Khách hàng" />
    <div className="flex shrink-0 flex-wrap items-center gap-x-4 gap-y-2 border-b px-4 pb-2 lg:px-6"><Tabs label="Nhóm khách" value={g} onPick={setG} items={GROUPS.map(([t, f], i) => [i, t, all.filter(f).length])} />
      <label className="relative ml-auto w-full sm:w-64"><span className="sr-only">Tìm khách</span><Search className="pointer-events-none absolute top-1/2 left-2 size-4 -translate-y-1/2 text-muted-foreground" /><Input type="search" value={q} onChange={e => setQ(e.target.value)} placeholder="Tên, số điện thoại, email" className="pl-8" /></label></div>
    <div className="min-h-0 flex-1 overflow-auto">{!rows.length ? <Empty title={all.length ? 'Không có khách nào khớp' : 'Chưa có khách nào'}>{!!all.length && <Button variant="secondary" onClick={() => { setQ(''); setG(0) }}>Xem tất cả</Button>}</Empty> : <>
      <table className="hidden w-full table-fixed lg:table"><colgroup><col /><col className="w-36" /><col className="w-24" /><col className="w-36" /><col className="w-24" /><col className="w-36" /><col className="w-32" /><col className="w-16" /></colgroup>
        <thead className="sticky top-0 bg-background text-left text-muted-foreground shadow-[inset_0_-1px_var(--border)]"><tr className="h-8 *:px-2 *:font-medium *:first:pl-6"><th scope="col">Tên</th><th scope="col">Điện thoại</th><th scope="col" className="text-right">Số đơn</th><th scope="col" className="text-right">Đã mua</th><th scope="col" className="text-right">Hủy</th><th scope="col"><span className="pl-4">Đơn gần nhất</span></th><th scope="col">Vai trò</th><th scope="col"><span className="sr-only">Việc khác</span></th></tr></thead>
        <tbody>{rows.map(r => <tr key={r.u.uid} onClick={e => { if (!(e.target as Element).closest('a,button,[role=menuitem]')) setOpen(r.u.uid) }} className="h-11 cursor-pointer border-b *:truncate *:px-2 *:first:pl-6 hover:bg-panel">
          <td><button className="font-medium hover:underline" onClick={() => setOpen(r.u.uid)}>{who(r)}</button>{r.u.email && <span className="text-muted-foreground"> {r.u.email}</span>}</td><td>{r.u.phone || <span className="text-muted-foreground">chưa có</span>}</td><td className="text-right">{r.orders.length}</td><td className="text-right">{r.spent ? F.vnd(r.spent) : ''}</td>
          <td className={cn('text-right', r.cancelled >= 2 && 'text-destructive')}>{r.cancelled || ''}</td><td><span className="pl-4">{r.last ? F.dayLabel(r.last, now) : ''}</span></td><td>{tag(r)}</td><td className="text-right">{menu(r)}</td></tr>)}</tbody></table>
      <ul className="lg:hidden">{rows.map(r => <li key={r.u.uid} className="flex items-center border-b pr-2"><button onClick={() => setOpen(r.u.uid)} className="min-w-0 flex-1 px-4 py-2 text-left"><span className="block truncate font-medium">{who(r)}</span><span className="block truncate text-muted-foreground">{[r.u.phone, r.orders.length ? `${r.orders.length} đơn` : 'chưa đặt đơn nào', r.spent ? 'đã mua ' + F.vnd(r.spent) : '', r.cancelled ? `hủy ${r.cancelled}` : ''].filter(Boolean).join(', ')}</span></button><span className="px-2">{tag(r)}</span>{menu(r)}</li>)}</ul></>}
    </div>
    {one && <Dialog open onOpenChange={v => { if (!v) setOpen('') }}><DialogContent className="sm:max-w-lg"><div className="px-6 pt-5 pr-12 pb-3"><DialogTitle>{who(one)}</DialogTitle><DialogDescription className="mt-1">{[one.u.phone, one.u.email].filter(Boolean).join(', ') || 'Chưa để lại cách liên hệ'}</DialogDescription></div>
      <div className="min-h-0 overflow-y-auto px-6 pb-5">
        <div className="flex gap-2 pb-3">{one.u.phone && <Button asChild variant="secondary"><a href={telLink(one.u.phone)}><Phone />Gọi</a></Button>}{contacts!.some(c => c.uid === one.u.uid) && <Button asChild variant="secondary"><Link to={'/lien-he/' + one.u.uid}>Mở cuộc nhắn</Link></Button>}</div>
        <dl><Pair k="Đã mua">{F.vnd(one.spent)}</Pair><Pair k="Số đơn">{one.orders.length}{!!one.cancelled && `, hủy ${one.cancelled}`}</Pair>{!!one.u.createdAt && <Pair k="Tham gia từ">{F.dmy(one.u.createdAt)}</Pair>}<Pair k="Cho tiệm nhắc dịp">{one.u.remindOk ? 'Đồng ý' : 'Chưa đồng ý'}</Pair></dl>
        {one.orders.length ? <ul className="mt-3 border-t">{one.orders.slice(0, 20).map(o => <li key={o.id} className="border-b"><Link to={'/don/' + o.id} className="flex items-center gap-3 py-2 hover:bg-panel"><span className="min-w-0 flex-1"><span className="block truncate font-medium">{F.summary(o)}</span><span className="text-muted-foreground">{o.id}, {F.dmy(o.createdAt)}</span></span><span className="w-32"><StatusText o={o} now={now} /></span><span className="w-20 text-right">{o.total ? F.vnd(o.total) : ''}</span></Link></li>)}</ul> : <p className="mt-3 text-muted-foreground">Chưa đặt đơn nào trong 300 đơn gần đây.</p>}
      </div></DialogContent></Dialog>}
    {ask?.[0] === 'block' && <Form title={ask[1].u.blocked ? `Bỏ chặn ${who(ask[1])}?` : `Chặn ${who(ask[1])} đặt hàng?`} hint={ask[1].u.blocked ? 'Khách đặt đơn và nhắn tiệm lại được ngay.' : 'Khách vẫn xem được thực đơn nhưng không đặt đơn mới và không nhắn vào mục Liên hệ được. Đơn đang có vẫn làm tiếp.'} ok={ask[1].u.blocked ? 'Bỏ chặn' : 'Chặn đặt hàng'} danger={!ask[1].u.blocked} close={() => setAsk(null)} run={() => manage(b => b.setBlocked(ask[1].u.uid, !ask[1].u.blocked), ask[1].u.blocked ? 'Đã bỏ chặn' : 'Đã chặn đặt hàng')} />}
    {ask?.[0] === 'role' && <Form title={ask[1].u.role === 'STAFF' ? `Thôi để ${who(ask[1])} làm nhân viên?` : `Đặt ${who(ask[1])} làm nhân viên?`} hint={ask[1].u.role === 'STAFF' ? 'Người này trở lại là khách, không còn xem được đơn của người khác.' : 'Nhân viên xem mọi đơn, số điện thoại và địa chỉ của khách, trả lời khách và ghi nhận tiền. Không hoàn tiền, không sửa thực đơn và cài đặt.'} ok={ask[1].u.role === 'STAFF' ? 'Thôi làm nhân viên' : 'Đặt làm nhân viên'} close={() => setAsk(null)} run={() => manage(b => b.setRole(ask[1].u.uid, ask[1].u.role === 'STAFF' ? 'CUSTOMER' : 'STAFF'), 'Đã đổi vai trò')} />}
  </>
}
