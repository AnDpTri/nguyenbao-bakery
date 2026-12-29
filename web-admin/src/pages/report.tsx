import { useMemo, useState, type ReactNode } from 'react'
import { cn } from 'cn'
import { Link } from 'react-router'
import { Empty, PageHead, Pair, Section, Tabs } from '@/components/parts'
import * as F from '@shared/flow.ts'
import { insight, sales } from '@shared/shop.ts'
import { useStore } from '@/lib/store'

const Row = ({ to, name, sub, value, tone }: { to?: string; name: string; sub?: string; value: ReactNode; tone?: string }) => {
  const body = <><span className="min-w-0 flex-1"><span className="block truncate font-medium">{name}</span>{sub && <span className="block text-muted-foreground">{sub}</span>}</span><span className={cn('shrink-0 text-right', tone)}>{value}</span></>
  return <li className="border-b last:border-b-0">{to ? <Link to={to} className="flex items-center gap-4 py-2 hover:bg-panel">{body}</Link> : <div className="flex items-center gap-4 py-2">{body}</div>}</li>
}
const short = (n: number) => n >= 1_000_000 ? (n / 1_000_000).toLocaleString('vi-VN', { maximumFractionDigits: 1 }) + 'tr' : Math.round(n / 1000) + 'k'

/** Báo cáo trả lời: bán được bao nhiêu, đang mất khách vì đâu, món nào nên sửa. Số nào không đủ dữ liệu thì nói thẳng là chưa đủ. */
export function ReportPage() {
  const { orders, products, privates, now } = useStore(), [range, setRange] = useState(1), today = F.dayOf(now)
  const days = useMemo(() => F.period(range, now), [range, today]), len = days[1] - days[0] + 1
  const s = useMemo(() => sales(orders!, days), [orders, days]), before = useMemo(() => sales(orders!, [days[0] - len, days[0] - 1]), [orders, days, len])
  const i = useMemo(() => products && insight(orders!, products, privates, now), [orders, products, privates, today])
  if (!i) return <Empty title="Đang tính số liệu…" />
  const max = Math.max(1, ...s.byDay.map(d => d.net)), wide = len <= 7, net = s.byDay.reduce((a, d) => a + d.net, 0)
  const nums: [string, string, string][] = [['Đơn giao xong', String(s.done.length), `kỳ trước ${before.done.length}`], ['Giá trị đơn đó', F.vnd(s.doneValue), `kỳ trước ${F.vnd(before.doneValue)}`], ['Trung bình mỗi đơn', s.done.length ? F.vnd(Math.trunc(s.doneValue / s.done.length)) : 'Chưa có đơn', ''], ['Đơn hủy', `${s.cancelled.length} trong ${s.placed.length} đơn đặt`, `kỳ trước ${before.cancelled.length} trong ${before.placed.length}`]]
  return <>
    <PageHead title="Báo cáo"><Tabs label="Kỳ báo cáo" items={F.PERIODS.map((t, n) => [n, t])} value={range} onPick={setRange} /></PageHead>
    <div className="min-h-0 flex-1 overflow-auto border-t">
      <dl className="grid grid-cols-2 gap-x-8 gap-y-4 px-4 py-4 lg:grid-cols-4 lg:px-6">{nums.map(([k, v, w]) => <div key={k}><dt className="text-muted-foreground">{k}</dt><dd className="text-xl font-semibold">{v}</dd>{w && <dd className="text-xs text-muted-foreground">{w}</dd>}</div>)}</dl>
      {len > 1 && <section aria-label="Tiền thực nhận từng ngày" className="border-t px-4 py-4 lg:px-6"><h2 className="text-base font-semibold">Tiền thực nhận từng ngày</h2><p className="text-muted-foreground">Cả kỳ {F.vnd(net)}. Tính theo lúc tiệm ghi nhận tiền, đã trừ khoản hoàn.</p>
        {net === 0 && s.byDay.every(d => !d.net) ? <p className="py-6 text-muted-foreground">Chưa có khoản thu nào trong kỳ này.</p> : <div className="mt-4 flex h-40 items-end gap-1 border-b">{s.byDay.map(d => <div key={d.day} title={`${F.dm(F.dayStart(d.day))}: ${F.vnd(d.net)}`} className="flex h-full min-w-0 flex-1 flex-col items-center justify-end">{wide && d.net > 0 && <span className="text-xs">{short(d.net)}</span>}<div className={cn('w-full max-w-16 rounded-t-sm', d.day === today ? 'bg-primary' : 'bg-muted-foreground/45')} style={{ height: `${Math.max(d.net > 0 ? 2 : 0, d.net / max * 80)}%` }} /></div>)}</div>}
        <div className="flex justify-between gap-1 pt-1 text-xs text-muted-foreground" aria-hidden>{s.byDay.every(d => !d.net) ? null : wide ? s.byDay.map(d => <span key={d.day} className="flex-1 text-center">{F.shortDay(F.dayStart(d.day))}</span>) : <><span>{F.dm(F.dayStart(days[0]))}</span><span>{F.dm(F.dayStart(days[1]))}</span></>}</div></section>}
      <div className="grid border-t lg:grid-cols-2 lg:px-2">
        <Section title="Bán chạy trong kỳ" className="border-t-0">{s.top.length ? <ul>{s.top.map(t => <Row key={t.name} name={t.name} sub={`${t.quantity} cái`} value={F.vnd(t.value)} />)}</ul> : <p className="text-muted-foreground">Chưa có đơn giao xong trong kỳ này.</p>}</Section>
        <Section title="Chốt đơn" hint="30 ngày qua" className="lg:border-t-0"><dl><Pair k="Phiếu chốt được khách đồng ý">{i.quotesSent ? `${i.quotesWon} trong ${i.quotesSent}` : 'Chưa gửi phiếu nào'}</Pair><Pair k="Khách thường chờ tiệm trả lời">{i.replyTime === null ? 'Chưa đủ 5 đơn để tính' : F.span(i.replyTime)}</Pair></dl></Section>
        <Section title="Đơn đã mất và lý do" hint="30 ngày qua">{i.lost.length ? <ul>{i.lost.slice(0, 6).map(l => <Row key={l.by + l.reason} name={l.reason} sub={l.by + ' hủy'} value={`${l.count} đơn${l.value ? ', ' + F.vnd(l.value) : ''}`} />)}</ul> : <p className="text-muted-foreground">Không mất đơn nào.</p>}</Section>
        <Section title="Voucher kéo về đơn" hint="30 ngày qua">{i.vouchers.length ? <ul>{i.vouchers.slice(0, 5).map(v => <Row key={v.title} name={v.title} sub={`${v.orders} đơn giao xong`} value={F.vnd(v.value)} />)}</ul> : <p className="text-muted-foreground">Chưa có đơn giao xong nào dùng voucher.</p>}</Section>
        <Section title="Món lãi mỏng" hint="dưới 30% giá bán">{i.thin.length ? <ul>{i.thin.slice(0, 5).map(t => <Row key={t.p.id} to={'/san-pham/' + t.p.id} name={t.p.name} sub={`Giá bán ${F.vnd(t.p.price)}`} value={t.margin + '%'} tone="text-warning" />)}</ul> : <p className="text-muted-foreground">Không có món nào.</p>}{!!i.noCost && <p className="mt-2 text-muted-foreground">{i.noCost} món đang bán chưa có giá vốn nên chưa biết lãi bao nhiêu.</p>}</Section>
        <Section title="Đang bán nhưng 30 ngày chưa ai mua">{i.unsold.length ? <ul>{i.unsold.slice(0, 5).map(p => <Row key={p.id} to={'/san-pham/' + p.id} name={p.name} value="Xem món" tone="text-muted-foreground" />)}</ul> : <p className="text-muted-foreground">Không có món nào.</p>}{i.unsold.length > 5 && <p className="mt-2 text-muted-foreground">và {i.unsold.length - 5} món nữa.</p>}</Section>
      </div>
      <p className="border-t px-4 py-4 text-muted-foreground lg:px-6">Chỉ tính đơn đặt qua app, tối đa 300 đơn gần nhất.</p>
    </div>
  </>
}
