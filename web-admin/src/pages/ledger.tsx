import { Download } from 'lucide-react'
import { useMemo, useState } from 'react'
import { cn } from 'cn'
import { Link } from 'react-router'
import { Empty, PageHead, Tabs } from '@/components/parts'
import { Button } from '@/components/ui/button'
import * as F from '@shared/flow.ts'
import { useStore } from '@/lib/store'
import type { Row } from '@shared/types.ts'

const kind = (r: Row) => r.type === 'REFUND_OUT' ? 'Hoàn tiền' : r.type === 'MONEY_FIX' ? 'Sửa ghi nhầm' : 'Thu tiền'
const KINDS: [string, (r: Row) => boolean][] = [['Tất cả', () => true], ['Tiền mặt', r => r.method === 'CASH'], ['Chuyển khoản', r => r.method === 'TRANSFER'], ['Hoàn tiền', r => r.type === 'REFUND_OUT']]

/** Ô bắt đầu bằng = + - @ bị Excel hiểu là công thức, nên thêm dấu nháy; số âm thật thì giữ nguyên. */
const cell = (v: string | number) => typeof v === 'number' ? String(v) : '"' + (/^[=+\-@\t\r]/.test(v) ? "'" + v : v).replaceAll('"', '""') + '"'
function save(name: string, rows: Row[]) {
  const lines = [['Thời gian', 'Mã đơn', 'Khách', 'Loại', 'Số tiền', 'Hình thức', 'Mã giao dịch', 'Người ghi', 'Ghi chú'],
    ...rows.toReversed().map(r => [`${F.dmy(r.at)} ${F.hm(r.at)}`, r.order.id, r.order.customerName, kind(r), r.amount, F.METHOD[r.method] ?? '', r.ref, r.by, r.note])]
  const url = URL.createObjectURL(new Blob(['\ufeff' + lines.map(l => l.map(cell).join(',')).join('\r\n')], { type: 'text/csv;charset=utf-8' }))
  Object.assign(document.createElement('a'), { href: url, download: name }).click(); setTimeout(() => URL.revokeObjectURL(url), 1000)
}

export function LedgerPage() {
  const { orders, now } = useStore(), [range, setRange] = useState(1), [k, setK] = useState(0), today = F.dayOf(now)
  const days = useMemo(() => F.period(range, now), [range, today])
  const r = useMemo(() => F.report(F.ledger(orders!), days), [orders, days]), rows = r.rows.filter(KINDS[k][1])
  const text = [...new Set(days)].map(d => F.dm(F.dayStart(d))).join(' – ')
  const sums: [string, number][] = [['Đã thu', r.moneyIn], ['Đã hoàn khách', -r.refunds || 0], ['Tiền mặt', r.cash], ['Chuyển khoản', r.transfer], ...(r.other ? [['Sửa ghi nhầm, đơn cũ', r.other] as [string, number]] : [])]
  return <>
    <PageHead title="Sổ thu chi" sub="Tính theo lúc tiệm ghi nhận tiền, không theo ngày giao bánh."><Button variant="secondary" disabled={!rows.length} onClick={() => save(`so-thu-chi-${text.replaceAll('/', '-').replaceAll(' ', '')}.csv`, rows)}><Download />Tải CSV</Button></PageHead>
    <div className="flex flex-wrap items-start gap-x-8 gap-y-3 px-4 pb-3 lg:px-6">
      <div><p className="text-muted-foreground">Thực nhận, {text}</p><p className="text-xl font-semibold">{F.vnd(r.net)}</p></div>
      {sums.map(([t, n]) => <div key={t}><p className="text-muted-foreground">{t}</p><p className="font-medium">{F.vnd(n)}</p></div>)}
    </div>
    <div className="flex shrink-0 flex-wrap gap-x-8 gap-y-1 border-b px-4 pb-2 lg:px-6"><Tabs label="Kỳ" items={F.PERIODS.map((t, i) => [i, t])} value={range} onPick={setRange} /><Tabs label="Loại" items={KINDS.map(([t], i) => [i, t])} value={k} onPick={setK} /></div>
    <div className="min-h-0 flex-1 overflow-auto">
      {!rows.length ? <Empty title={`Chưa có khoản nào trong ${text}`} /> : (
        <table className="w-full xl:table-fixed">
          <colgroup className="hidden xl:table-column-group"><col className="w-36" /><col className="w-32" /><col className="w-24" /><col className="w-44" /><col className="w-32" /><col className="w-36" /><col /><col className="w-36" /></colgroup>
          <thead className="sticky top-0 bg-background text-left text-muted-foreground shadow-[inset_0_-1px_var(--border)]"><tr className="h-8 *:px-2 *:font-medium *:first:pl-4 *:last:pr-4 lg:*:first:pl-6 lg:*:last:pr-6">
            <th scope="col">Lúc</th><th scope="col">Loại</th><th scope="col">Đơn</th><th scope="col" className="hidden xl:table-cell">Khách</th><th scope="col" className="hidden xl:table-cell">Hình thức</th><th scope="col" className="hidden xl:table-cell">Mã giao dịch</th><th scope="col" className="hidden xl:table-cell">Người ghi, ghi chú</th><th scope="col" className="text-right">Số tiền</th></tr></thead>
          <tbody>{rows.map((x, i) => (
            <tr key={i} className="h-9 border-b hover:bg-panel *:px-2 *:first:pl-4 *:last:pr-4 xl:*:truncate lg:*:first:pl-6 lg:*:last:pr-6">
              <td>{F.when(x.at, now)}</td><td>{kind(x)}</td><td><Link to={'/don/' + x.order.id} className="font-medium hover:underline">{x.order.id}</Link></td><td className="hidden xl:table-cell">{x.order.customerName}</td><td className="hidden xl:table-cell">{F.METHOD[x.method] ?? ''}</td><td className="hidden xl:table-cell">{x.ref}</td>
              <td className="hidden xl:table-cell" title={x.note}>{[x.by, x.note].filter(Boolean).join(', ')}</td><td className={cn('text-right font-medium whitespace-nowrap', x.amount < 0 && 'text-destructive')}>{F.vnd(x.amount)}</td>
            </tr>))}</tbody>
        </table>)}
    </div>
  </>
}
