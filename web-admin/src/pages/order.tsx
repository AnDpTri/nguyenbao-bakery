import { MapPin, MessageCircle, Phone, SendHorizontal } from 'lucide-react'
import { useEffect, useRef, useState } from 'react'
import { cn } from 'cn'
import { Link, useLocation, useNavigate, useParams } from 'react-router'
import { linePic, ZoomPic } from '@/components/cake'
import { Empty, enterSends, Pair, Section, StatusText, telLink, zaloLink } from '@/components/parts'
import { StepDialog } from '@/components/steps'
import { Button } from '@/components/ui/button'
import { Textarea } from '@/components/ui/textarea'
import * as F from '@shared/flow.ts'
import { useStore } from '@/lib/store'
import type { Ask, LogEntry, Order, Proposal } from '@shared/types.ts'

/** Lời đang soạn dở của từng đơn, để sang trang khác rồi quay lại không mất */
const drafts = new Map<string, string>()

export function OrderPage() {
  const { id = '' } = useParams(), { orders, products, now, me, act } = useStore(), o = orders!.find(x => x.id === id), loc = useLocation(), nav = useNavigate()
  // Bấm nút việc ngay trong danh sách thì mở luôn hộp thoại của việc đó
  const [ask, setAsk] = useState<Ask | null>(loc.state?.ask ?? null)
  const [text, setText] = useState(drafts.get(id) ?? ''), [busy, setBusy] = useState(false)
  const type = (v: string) => { setText(v); drafts.set(id, v) }
  // Sổ có dòng mới (mình vừa ghi hoặc khách vừa nhắn) thì cuộn tới dòng đó; mới mở trang thì giữ nguyên từ đầu
  const end = useRef<HTMLLIElement>(null), size = o?.log.length ?? 0, seen = useRef(size)
  useEffect(() => { if (size > seen.current) end.current?.scrollIntoView({ block: 'nearest' }); seen.current = size }, [size])
  if (!o) return <Empty title={`Không tìm thấy đơn ${id}`}>Đơn có thể đã quá cũ, trang chỉ tải 300 đơn mới nhất. <Link to="/don" className="text-foreground underline">Về danh sách đơn</Link></Empty>
  const send = async () => { if (!text.trim() || busy) return; setBusy(true); if (await act(id, { do: 'Message', text }, '')) type(''); setBusy(false) }
  const close = () => { setAsk(null); if (loc.state) nav('.', { replace: true, state: null }) }

  const t = F.turn(o, now), late = F.match('LATE', o, now), main = F.mainStep(o, me.isAdmin), others = F.otherSteps(o), over = o.status === 'WAITING' ? F.overLimit(o, products ?? [], orders!) : []
  const money = o.log.filter(e => ['MONEY_IN', 'MONEY_FIX', 'REFUND_OUT'].includes(e.type)), b = o.brief, c = o.custom
  const extra: [string, Ask][] = []
  if (F.isAgreed(o) && F.due(o) > 0 && !F.openTransfer(o) && main?.[1] !== 'MONEY') extra.push(['Ghi nhận tiền', 'MONEY'])
  if (o.status === 'CANCELLED') extra.push(['Tiền về muộn', 'MONEY'])
  if (me.isAdmin && o.received > o.refunded) extra.push(['Sửa ghi nhầm', 'FIX'])

  return <>
    <header className="flex min-h-14 shrink-0 flex-wrap items-center gap-x-4 gap-y-1 border-b px-4 py-2 lg:px-6">
      <h1 className="min-w-0 flex-1 truncate text-xl font-semibold"><Link to="/don" className="font-normal text-muted-foreground hover:text-foreground hover:underline">Đơn hàng</Link><span className="px-2 font-normal text-muted-foreground">/</span>{o.id} {o.customerName}</h1>
      <StatusText o={o} now={now} />
    </header>
    <div className="flex min-h-0 flex-1 flex-col overflow-y-auto lg:flex-row lg:overflow-hidden">
      <aside aria-label="Việc cần làm và thông tin đơn" className="shrink-0 border-b bg-panel lg:order-2 lg:w-[350px] lg:overflow-y-auto lg:border-b-0 lg:border-l">
        <section className="px-4 py-4">
          <p className="text-muted-foreground">{t.side === 'shop' ? 'Đến lượt tiệm' : t.side ? 'Đang chờ khách' : 'Đã kết thúc'}</p>
          <p className="text-base font-semibold">{t.text}</p>
          {late && <p className="mt-1 text-destructive">Đã quá giờ hẹn {F.when(o.receiveAt, now)}.</p>}
          {o.status === 'CANCELLED' && o.cancelReason && <p className="mt-1">{o.cancelledBy === 'shop' ? 'Tiệm' : 'Khách'} hủy: {o.cancelReason}</p>}
          {over.map(x => <p key={x} className="mt-1 text-warning">Vượt sức làm. {x}</p>)}
          {main && <Button className="mt-3 h-9 w-full" variant={t.side === 'shop' ? 'default' : 'secondary'} onClick={() => setAsk(main[1])}>{main[0]}</Button>}
          {!!others.length && <div className="mt-2 flex flex-wrap gap-2">{others.map(([label, a]) => <Button key={a} variant={a === 'SHOP_CANCEL' ? 'destructive' : 'secondary'} className={a === 'SHOP_CANCEL' ? '' : 'bg-selected'} onClick={() => setAsk(a)}>{label}</Button>)}</div>}
        </section>
        <Section title={o.delivery === 'SHIP' ? 'Giao tận nơi' : 'Nhận tại tiệm'} className="first:border-t">
          <dl><Pair k="Hẹn"><span className={cn('font-medium', late && 'text-destructive')}>{F.when(o.receiveAt, now)}</span></Pair>{o.delivery === 'SHIP' && <Pair k="Địa chỉ">{o.address || 'Chưa có'}</Pair>}<Pair k="Khách">{o.customerName}</Pair><Pair k="Điện thoại">{o.customerPhone || 'Chưa có'}</Pair></dl>
          <div className="mt-2 flex flex-wrap gap-2">
            {o.customerPhone && <><Go href={telLink(o.customerPhone)} icon={<Phone />}>Gọi</Go><Go href={zaloLink(o.customerPhone)} icon={<MessageCircle />}>Zalo</Go></>}
            {o.delivery === 'SHIP' && o.address && <Go href={'https://www.google.com/maps/search/?api=1&query=' + encodeURIComponent(o.address)} icon={<MapPin />}>Bản đồ</Go>}
          </div>
        </Section>
        {(o.total > 0 || o.received > 0) && <Section title="Tiền" hint={!F.needsQuote(o) && F.PAYMENT[o.payment]}>
          <dl><Pair k="Tổng đơn">{F.vnd(o.total)}</Pair><Pair k="Đã nhận">{F.vnd(o.received)}</Pair>
            {money.map((e, i) => <div key={i} className="py-0.5 pl-3 text-xs text-muted-foreground">{e.type === 'REFUND_OUT' && 'Hoàn '}{F.vnd(e.amount)}, {F.METHOD[e.method] ?? 'sửa ghi nhầm'}{e.ref && ', mã ' + e.ref}, {F.when(e.at, now)}</div>)}
            {o.status !== 'CANCELLED' && <Pair k="Còn phải thu" strong>{F.vnd(F.due(o))}</Pair>}
            {o.refundDue > 0 && <><Pair k="Phải hoàn">{F.vnd(o.refundDue)}</Pair><Pair k="Đã hoàn">{F.vnd(o.refunded)}</Pair></>}</dl>
          {!!extra.length && <div className="mt-2 flex flex-wrap gap-2">{extra.map(([label, a]) => <Button key={label} variant="secondary" className="bg-selected" onClick={() => setAsk(a)}>{label}</Button>)}</div>}
        </Section>}
      </aside>

      <div className="flex min-w-0 flex-1 flex-col lg:order-1">
        <div className="min-h-0 flex-1 lg:overflow-y-auto">
          <div className="*:lg:px-6">
            {o.proposal && <Changes o={o} p={o.proposal} />}
            {!!o.quoteItems.length && <Section title={`Phiếu chốt lần ${o.quoteNo}`} hint={o.status === 'WAITING' ? 'khách muốn sửa' : o.status !== 'QUOTED' ? o.log.some(e => e.type === 'QUOTE_ACCEPTED') && 'khách đã đồng ý' : o.quoteUntil && o.quoteUntil < now ? 'đã hết hạn' : 'khách trả lời trước ' + F.when(o.quoteUntil, now)}>
              {o.deal && <><p className="font-medium">{o.deal.cake}</p><p className="text-muted-foreground">{o.deal.cakeText ? `Chữ “${o.deal.cakeText}”` : 'Không viết chữ'}. Cần tránh: {o.deal.avoid || 'chưa ghi'}.</p></>}
              <dl className="mt-2 max-w-lg">{o.quoteItems.map((i, n) => <Pair key={n} k={i.label}>{F.vnd(i.amount)}</Pair>)}{o.shippingFee > 0 && <Pair k="Phí giao">{F.vnd(o.shippingFee)}</Pair>}{o.discount > 0 && <Pair k="Giảm giá đã hứa">−{F.vnd(o.discount)}</Pair>}<Pair k="Tổng cộng" strong>{F.vnd(o.total)}</Pair><Pair k="Cọc trước khi làm">{F.vnd(F.deposit(o))}</Pair></dl>
              {o.quoteNote && <p className="mt-2">Lời nhắn của tiệm: {o.quoteNote}</p>}
            </Section>}
            <div className={cn('border-t first:border-t-0 lg:px-0!', b && 'xl:grid xl:grid-cols-2 xl:*:border-t-0 xl:*:last:border-l')}><Section className="lg:px-6" title={o.isCustom ? 'Bánh đặt riêng' : F.needsQuote(o) ? 'Mẫu khách chọn' : 'Món đã đặt'} hint={F.needsQuote(o) && !o.total && 'giá liên hệ'}>
              {!!o.lines.length && <ul className="flex max-w-2xl flex-col gap-3">{o.lines.map((l, i) => <li key={i} className="flex gap-3"><ZoomPic p={linePic(o, l, products)} name={l.name} className="size-20" /><div className="min-w-0 flex-1"><p className="flex justify-between gap-4 font-medium"><span>{l.name}</span>{l.unitPrice > 0 && <span className="shrink-0">{F.vnd(l.quantity * l.unitPrice)}</span>}</p><p className="text-muted-foreground">{l.option}{l.cakeText && `, chữ “${l.cakeText}”`}</p><p className="text-muted-foreground">{l.unitPrice ? `${l.quantity} × ${F.vnd(l.unitPrice)}` : `Số lượng ${l.quantity}`}</p></div></li>)}</ul>}
              {!F.needsQuote(o) && <dl className="mt-1 max-w-2xl border-t pt-2"><Pair k="Tiền bánh">{F.vnd(o.subtotal)}</Pair><Pair k="Phí giao">{o.shippingFee ? F.vnd(o.shippingFee) : o.delivery === 'SHIP' ? 'Miễn phí' : 'Không có'}</Pair>{o.discount > 0 && <Pair k="Giảm giá">−{F.vnd(o.discount)}</Pair>}<Pair k="Tổng cộng" strong>{F.vnd(o.total)}</Pair></dl>}
              {c && <div className="flex flex-wrap gap-4">{isPic(c.referenceImageUrl) ? <Shot src={c.referenceImageUrl} note="Ảnh mẫu khách gửi" /> : !o.lines.length && <Shot k={o.imageKey} note="Ảnh minh hoạ, khách chưa gửi ảnh mẫu" />}{isPic(c.aiImageUrl) && <Shot src={c.aiImageUrl} note="Ảnh AI vẽ theo mô tả, chỉ để hình dung" />}<dl className="min-w-48 max-w-sm flex-1"><Pair k="Cỡ">{c.size}, {c.tiers}</Pair><Pair k="Cốt, nhân">{c.base}, {c.filling}</Pair><Pair k="Màu">{c.color}</Pair>{c.cakeText && <Pair k="Chữ trên bánh">{c.cakeText}</Pair>}<Pair k="Ngân sách">{c.budget}</Pair></dl></div>}
              {o.note && <p className="mt-2"><span className="text-muted-foreground">Khách ghi chú: </span>{o.note}</p>}
            </Section>
            {b && [b.occasion, b.people, b.allergy, b.story].some(t => t.trim()) && <Section title="Khách kể" className="lg:px-6"><dl className="max-w-sm"><Pair k="Dịp">{b.occasion || 'Chưa nói'}</Pair><Pair k="Số người ăn">{b.people || 'Chưa nói'}</Pair><Pair k="Dị ứng, kiêng">{b.allergy || 'Chưa nói'}</Pair><Pair k="Muốn liên lạc qua">{F.CONTACT[b.contact][0]}</Pair></dl>{b.story && <p className="mt-2 max-w-2xl">{b.story}</p>}</Section>}</div>
            <Section title="Trao đổi và sổ ghi" hint="Hai bên cùng thấy. Đã ghi thì không sửa, không xoá.">
              {!o.log.length && <p className="text-muted-foreground">Đơn từ bản cũ, chưa có sổ ghi.</p>}
              <ol className="flex max-w-3xl flex-col gap-3">{o.log.map((e, i) => <LogRow key={i} e={e} mine={e.uid === me.uid} now={now} />)}<li ref={end} aria-hidden className="scroll-mb-4" /></ol>
            </Section>
          </div>
        </div>
        <div className="border-t px-4 py-3 lg:px-6">
          <div className="flex max-w-3xl items-end gap-2 rounded-xl bg-input p-2 has-focus-visible:outline-2 has-focus-visible:outline-ring">
            <Textarea aria-label="Nhắn cho khách" rows={1} value={text} maxLength={F.TEXT_MAX} onChange={e => type(e.target.value)} onKeyDown={enterSends(send)} placeholder="Nhắn cho khách. Enter để gửi, Shift Enter để xuống dòng" className="max-h-40 min-h-8 resize-none bg-transparent focus-visible:outline-none" />
            <Button size="icon" className="rounded-full pointer-coarse:size-11" aria-label="Gửi lời nhắn" disabled={!text.trim() || busy} onClick={send}><SendHorizontal /></Button>
          </div>
        </div>
      </div>
    </div>
    {ask && <StepDialog key={ask} o={o} ask={ask} over={over} close={close} />}
  </>
}

const Go = ({ href, icon, children }: { href: string; icon: React.ReactNode; children: string }) => <Button asChild variant="secondary" className="bg-selected"><a href={href} target={href.startsWith('http') ? '_blank' : undefined} rel="noreferrer">{icon}{children}</a></Button>

/** Chỉ nhận ảnh trên mạng (https) hoặc ảnh nhúng, bỏ mọi địa chỉ lạ khác. */
const isPic = (src: string) => /^(https:\/\/|data:image\/(jpeg|png|webp);)/.test(src)
const Shot = ({ src = '', k = '', note }: { src?: string; k?: string; note: string }) => <figure className="w-32"><ZoomPic p={{ imageKey: k, imageUrl: src }} name="Bánh đặt riêng" note={note} className="size-32" /><figcaption className="mt-1 text-xs text-muted-foreground">{note}</figcaption></figure>

function LogRow({ e, mine, now }: { e: LogEntry; mine: boolean; now: number }) {
  const who = (mine ? 'Bạn' : e.by === 'shop' ? 'Tiệm, ' + e.name : e.name) + ', ' + F.when(e.at, now)
  if (e.type === 'MESSAGE') return <li className={cn('flex max-w-[80%] flex-col', e.by === 'shop' && 'items-end self-end')}><p className={cn('w-fit rounded-xl px-3 py-2 break-words whitespace-pre-wrap', e.by === 'shop' ? 'bg-selected' : 'bg-panel ring-1 ring-border')}>{e.text}</p><p className="mt-0.5 text-xs text-muted-foreground">{who}</p></li>
  const detail = [F.METHOD[e.method], e.ref && 'mã ' + e.ref, e.text].filter(Boolean).join(', ')
  return <li className="flex gap-3"><span className="mt-2 size-1.5 shrink-0 rounded-full bg-muted-foreground" /><div className="min-w-0 flex-1"><p><span className="font-medium">{F.LOG[e.type]}</span>{e.amount !== 0 && <span className="font-medium"> {F.vnd(e.amount)}</span>}<span className="text-xs text-muted-foreground"> · {who}</span></p>{detail && <p className="break-words">{detail}</p>}</div></li>
}

/** Đề nghị đổi: chỉ ra đúng chỗ khác so với phiếu đang có hiệu lực. */
function Changes({ o, p }: { o: Order; p: Proposal }) {
  const d = F.dealOf(o), rows = ([['Bánh', d.cake, p.deal.cake], ['Chữ trên bánh', d.cakeText, p.deal.cakeText], ['Cần tránh', d.avoid, p.deal.avoid], ['Giờ nhận', F.when(o.receiveAt), F.when(p.receiveAt)], ['Địa chỉ', o.address, p.address], ['Tiền bánh', F.vnd(o.subtotal), F.vnd(p.subtotal)], ['Phí giao', F.vnd(o.shippingFee), F.vnd(p.shippingFee)], ['Tổng cộng', F.vnd(o.total), F.vnd(p.total)]]).filter(r => r[1] !== r[2])
  return (
    <Section title="Đề nghị đổi phiếu" hint="chờ khách đồng ý, phiếu cũ vẫn có hiệu lực">
      {!rows.length ? <p>Các khoản tiền được chia lại, tổng không đổi.</p> : <table className="w-full max-w-2xl text-left"><thead><tr className="text-muted-foreground *:pb-1 *:font-medium"><th scope="col" className="w-32"></th><th scope="col">Đang có hiệu lực</th><th scope="col">Đề nghị</th></tr></thead><tbody>{rows.map(r => <tr key={r[0]} className="align-top *:py-0.5 *:pr-4"><th scope="row" className="font-normal text-muted-foreground">{r[0]}</th><td>{r[1] || 'không có'}</td><td className="font-medium">{r[2] || 'không có'}</td></tr>)}</tbody></table>}
      {p.note && <p className="mt-2">Lời nhắn của tiệm: {p.note}</p>}
    </Section>
  )
}
