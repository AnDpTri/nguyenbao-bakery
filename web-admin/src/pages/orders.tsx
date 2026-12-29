import { ChevronLeft, ChevronRight, Search } from 'lucide-react'
import { useMemo, useState } from 'react'
import { cn } from 'cn'
import { Link, useNavigate, useSearchParams } from 'react-router'
import { OrderPic } from '@/components/cake'
import { Empty, PageHead, StatusText, Tabs } from '@/components/parts'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import * as F from '@shared/flow.ts'
import { useStore } from '@/lib/store'
import type { Filter } from '@shared/types.ts'

const SIZE = 25
const NEWEST: Filter[] = ['DONE', 'CANCELLED', 'ALL']

export function OrdersPage() {
  const { orders, now, me } = useStore(), all = orders!, go = useNavigate()
  const [params, setParams] = useSearchParams(), asked = params.get('nhom') as Filter
  const tab: Filter = asked in F.FILTER ? asked : 'TODO'
  const [q, setQ] = useState(''), [page, setPage] = useState(0)
  const searching = !!q.trim()
  const shown = useMemo(() => {
    const l = all.filter(o => searching ? F.searchOrder(o, q) : F.match(tab, o, now))
    return searching || NEWEST.includes(tab) ? l : l.toSorted((a, b) => a.receiveAt - b.receiveAt)
  }, [all, q, searching, tab, now])
  const count = (f: Filter) => all.filter(o => F.match(f, o, now)).length
  const pick = (f: Filter) => { setQ(''); setPage(0); setParams(f === 'TODO' ? {} : { nhom: f }) }
  const last = Math.max(0, Math.ceil(shown.length / SIZE) - 1), at = Math.min(page, last), rows = shown.slice(at * SIZE, at * SIZE + SIZE)
  // Mở từ trang Hôm nay với nhóm hẹp (ví dụ Cần đối chiếu tiền) thì nhóm đó đứng đầu
  const tabs = F.TABS.includes(tab) ? F.TABS : [tab, ...F.TABS]

  return <>
    <PageHead title="Đơn hàng" />
    <div className="flex shrink-0 flex-wrap items-center justify-between gap-x-4 gap-y-2 border-b px-4 pb-2 lg:px-6">
      <Tabs label="Lọc đơn" items={tabs.map(f => [f, F.FILTER[f], count(f)])} value={searching ? '' as Filter : tab} onPick={pick} />
      <label className="relative w-full sm:w-72"><span className="sr-only">Tìm đơn</span><Search className="pointer-events-none absolute top-1/2 left-2 size-4 -translate-y-1/2 text-muted-foreground" />
        <Input value={q} onChange={e => { setQ(e.target.value); setPage(0) }} type="search" placeholder="Mã đơn, tên hoặc số điện thoại" className="pl-8" /></label>
    </div>
    {!rows.length ? (
      !all.length ? <Empty title="Tiệm chưa có đơn nào">Khách đặt trong app là hiện ở đây ngay.</Empty>
        : searching ? <Empty title={`Không có đơn nào khớp “${q.trim()}”`}><Button variant="secondary" onClick={() => setQ('')}>Xoá ô tìm</Button></Empty>
          : <Empty title={tab === 'TODO' ? 'Không còn đơn nào cần xử lý' : `Mục “${F.FILTER[tab]}” đang trống`}><Button variant="secondary" onClick={() => pick('ALL')}>Xem tất cả đơn</Button></Empty>
    ) : <>
      <div className="min-h-0 flex-1 overflow-auto">
        <table className="hidden w-full table-fixed xl:table">
          <colgroup><col className="w-38" /><col className="w-40" /><col /><col className="w-40" /><col className="w-28" /><col className="w-64" /></colgroup>
          <thead className="sticky top-0 z-1 bg-background text-left text-muted-foreground shadow-[inset_0_-1px_var(--border)]">
            <tr className="h-8 *:px-2 *:font-medium *:first:pl-6 *:last:pr-6"><th scope="col">Hẹn</th><th scope="col">Khách</th><th scope="col">Bánh</th><th scope="col">Trạng thái</th><th scope="col" className="text-right">Tổng</th><th scope="col"><span className="pl-4">Việc tiếp theo</span></th></tr>
          </thead>
          <tbody>
            {rows.map(o => {
              const t = F.turn(o, now), late = F.match('LATE', o, now), main = t.side === 'shop' ? F.mainStep(o, me.isAdmin) : null, cake = F.summary(o)
              return (
                <tr key={o.id} onClick={e => { if (!(e.target as Element).closest('a,button') && !getSelection()?.toString()) go('/don/' + o.id) }} className="h-12 cursor-pointer border-b hover:bg-panel *:truncate *:px-2 *:first:pl-6 *:last:pr-6">
                  <td className={cn(late && 'font-medium text-destructive')}>{F.when(o.receiveAt, now)}</td>
                  <td><Link to={'/don/' + o.id} className="font-medium hover:underline">{o.customerName}</Link></td>
                  <td title={cake}><span className="flex items-center gap-3"><OrderPic o={o} className="size-9" /><span className="truncate">{cake}</span></span></td>
                  <td><StatusText o={o} now={now} /></td>
                  <td className="text-right">{o.total > 0 ? F.vnd(o.total) : <span className="text-muted-foreground" title={o.custom?.budget ? 'Khách dự tính ' + o.custom.budget : undefined}>chưa báo giá</span>}</td>
                  <td title={t.text}>{main ? <Button variant="secondary" size="sm" className="ml-4 h-6" onClick={() => go('/don/' + o.id, { state: { ask: main[1] } })}>{main[0]}</Button> : <span className="pl-4 text-muted-foreground">{t.side ? t.text : o.cancelReason}</span>}</td>
                </tr>
              )
            })}
          </tbody>
        </table>
        <ul className="xl:hidden">
          {rows.map(o => {
            const t = F.turn(o, now)
            return (
              <li key={o.id} className="border-b"><Link to={'/don/' + o.id} className="flex gap-3 px-4 py-3 lg:px-6"><OrderPic o={o} className="size-14" /><span className="flex min-w-0 flex-1 flex-col gap-0.5">
                <span className="flex justify-between gap-4"><span className="truncate font-medium">{o.customerName}</span><span className={cn('shrink-0', F.match('LATE', o, now) && 'font-medium text-destructive')}>{F.when(o.receiveAt, now)}</span></span>
                <span className="truncate">{F.summary(o)}</span>
                <span className="flex justify-between gap-4 text-muted-foreground"><StatusText o={o} now={now} />{o.total > 0 && <span className="shrink-0">{F.vnd(o.total)}</span>}</span>
                {t.side === 'shop' && <span className="font-medium">{t.text}</span>}
              </span></Link></li>
            )
          })}
        </ul>
      </div>
      <footer className="flex h-10 shrink-0 items-center justify-between border-t px-4 text-muted-foreground lg:px-6">
        <span>{at * SIZE + 1}–{at * SIZE + rows.length} trong {shown.length} đơn{all.length >= 300 && ', lấy từ 300 đơn mới nhất'}</span>
        {last > 0 && <span className="flex gap-1"><Button variant="ghost" size="icon-sm" aria-label="Trang trước" disabled={!at} onClick={() => setPage(at - 1)}><ChevronLeft /></Button><Button variant="ghost" size="icon-sm" aria-label="Trang sau" disabled={at === last} onClick={() => setPage(at + 1)}><ChevronRight /></Button></span>}
      </footer>
    </>}
  </>
}
