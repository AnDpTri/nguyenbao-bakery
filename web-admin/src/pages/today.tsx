import { useMemo, useState } from 'react'
import { cn } from 'cn'
import { ChevronRight } from 'lucide-react'
import { Link } from 'react-router'
import { OrderPic } from '@/components/cake'
import { Empty, PageHead, StatusText, Tabs } from '@/components/parts'
import * as F from '@shared/flow.ts'
import { useStore } from '@/lib/store'
import type { Filter } from '@shared/types.ts'

/** Mở máy lên là trả lời hai câu: ai đang chờ tiệm, và hôm nay phải ra những bánh nào mấy giờ. */
export function TodayPage() {
  const { orders, contacts, now } = useStore(), all = orders!, today = F.dayOf(now)
  const [day, setDay] = useState(0)
  const waiting = useMemo(() => F.inbox(contacts!, all).filter(w => !w.orderId), [contacts, all])
  // Mỗi đơn chỉ đếm ở việc gấp nhất của nó, nên cộng các dòng lại đúng bằng số đơn cần xử lý
  const tasks = useMemo(() => {
    const left = new Set(all.filter(o => F.match('TODO', o, now)))
    return F.TASKS.map(f => { const l = [...left].filter(o => F.match(f, o, now)); l.forEach(o => left.delete(o)); return [f, l] as const }).filter(([, l]) => l.length)
  }, [all, now])
  const since = (l: typeof all) => Math.min(...l.map(o => o.log.findLast(e => e.by === 'customer')?.at ?? o.createdAt))
  const plan = (d: number) => all.filter(o => F.isActive(o) && F.dayOf(o.receiveAt) === today + d).toSorted((a, b) => a.receiveAt - b.receiveAt)
  const rows = plan(day), money = F.report(F.ledger(all), F.period(0, now))
  const link = 'flex min-h-9 items-center gap-4 border-b px-4 py-1.5 hover:bg-panel lg:px-6 pointer-coarse:min-h-11'

  return <>
    <PageHead title={`${F.weekday(now)}, ${F.dmy(now)}`} />
    <div className="min-h-0 flex-1 overflow-auto">
      <section aria-labelledby="cho">
        <h2 id="cho" className="border-b px-4 pb-2 text-base font-semibold lg:px-6">Đang chờ tiệm</h2>
        {!tasks.length && !waiting.length && <p className="border-b px-4 py-4 text-muted-foreground lg:px-6">Không còn ai chờ. Đơn hoặc tin nhắn mới sẽ hiện ở đây.</p>}
        {!!waiting.length && <Link to={'/lien-he/' + waiting[0].uid} className={link}><span className="w-44 shrink-0 font-medium">Khách hỏi chung</span><span className="hidden min-w-0 flex-1 truncate sm:block">{waiting.map(w => w.name).join(', ')}</span><Wait ms={now - waiting[0].since} /><b className="ml-auto w-14 text-right font-medium">{waiting.length} khách</b><ChevronRight className="size-4 text-muted-foreground" /></Link>}
        {tasks.map(([f, l]) => (
          <Link key={f} to={l.length === 1 ? '/don/' + l[0].id : '/don?nhom=' + f} className={link}>
            <span className={cn('w-44 shrink-0 font-medium', (f === 'LATE' || f === 'REFUND') && 'text-destructive')}>{F.FILTER[f as Filter]}</span>
            <span className="hidden min-w-0 flex-1 truncate sm:block">{l.map(o => o.customerName).join(', ')}</span><Wait ms={now - since(l)} /><b className="ml-auto w-14 text-right font-medium">{l.length} đơn</b><ChevronRight className="size-4 text-muted-foreground" />
          </Link>
        ))}
      </section>
      <section aria-labelledby="lich" className="pt-6">
        <div className="flex flex-wrap items-center gap-x-6 gap-y-1 border-b px-4 pb-1 lg:px-6"><h2 id="lich" className="text-base font-semibold">Lịch bánh</h2>
          <Tabs label="Chọn ngày" value={day} onPick={setDay} items={[0, 1, 2, 3, 4, 5, 6].map(d => [d, d === 0 ? 'Hôm nay' : d === 1 ? 'Ngày mai' : `${F.shortDay(F.dayStart(today + d))} ${F.dm(F.dayStart(today + d))}`, plan(d).length])} /></div>
        {!rows.length ? <Empty title={day ? 'Chưa có bánh nào hẹn ngày này' : 'Hôm nay không còn bánh nào phải giao'} /> : (
          <table className="w-full table-fixed">
            <colgroup><col className="w-20 lg:w-24" /><col /><col className="hidden w-48 md:table-column" /><col className="w-32 md:w-44" /></colgroup>
            <thead className="sr-only"><tr><th scope="col">Giờ</th><th scope="col">Bánh</th><th scope="col">Khách</th><th scope="col">Trạng thái</th></tr></thead>
            <tbody>{rows.map(o => {
              const late = F.match('LATE', o, now), words = [...new Set([o.deal?.cakeText, o.custom?.cakeText, ...o.lines.map(l => l.cakeText)].filter(Boolean))].join(', ')
              return (
                <tr key={o.id} className="border-b align-top hover:bg-panel *:px-2 *:py-2 *:first:pl-4 *:last:pr-4 lg:*:first:pl-6 lg:*:last:pr-6">
                  <td className={cn('text-base font-semibold', late && 'text-destructive')}>{F.hm(o.receiveAt)}</td>
                  <td><div className="flex gap-3"><OrderPic o={o} className="size-12" /><div className="min-w-0"><Link to={'/don/' + o.id} className="font-medium hover:underline">{F.summary(o)}</Link>
                    {(words || o.note) && <p className="text-muted-foreground">{[words && `Chữ “${words}”`, o.note].filter(Boolean).join('. ')}</p>}<p className="text-muted-foreground md:hidden">{o.customerName}</p></div></div></td>
                  <td className="hidden md:table-cell">{o.customerName}<p className="truncate text-muted-foreground" title={o.address}>{o.delivery === 'SHIP' ? 'Giao: ' + (o.address || 'chưa có địa chỉ') : 'Lấy tại tiệm'}</p></td>
                  <td><StatusText o={o} now={now} />{F.isAgreed(o) && F.due(o) > 0 && <p className="text-muted-foreground">Còn thu {F.vnd(F.due(o))}</p>}</td>
                </tr>
              )
            })}</tbody>
          </table>
        )}
      </section>
      <p className="px-4 py-4 text-muted-foreground lg:px-6">Hôm nay tiệm thực nhận <Link to="/so-thu-chi" className="font-medium text-foreground underline underline-offset-4">{F.vnd(money.net)}</Link>, gồm tiền mặt {F.vnd(money.cash)} và chuyển khoản {F.vnd(money.transfer)}.</p>
    </div>
  </>
}
const Wait = ({ ms }: { ms: number }) => <span className={cn('hidden w-32 shrink-0 sm:block', ms >= 3_600_000 ? 'text-destructive' : 'text-muted-foreground')}>chờ {F.span(ms)}</span>
