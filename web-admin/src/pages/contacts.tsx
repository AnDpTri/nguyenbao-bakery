import { ChevronLeft, MessageCircle, Phone, SendHorizontal } from 'lucide-react'
import { useEffect, useRef, useState } from 'react'
import { cn } from 'cn'
import { Link, useParams } from 'react-router'
import { CakeImage } from '@/components/cake'
import { QuoteFromTalk } from '@/components/steps'
import { Empty, enterSends, PageHead, telLink, zaloLink } from '@/components/parts'
import { Button } from '@/components/ui/button'
import { Textarea } from '@/components/ui/textarea'
import * as F from '@shared/flow.ts'
import { ASK_PRICE, needsTalk } from '@shared/products.ts'
import { useStore } from '@/lib/store'
import { talkOfContact } from '@shared/slip.ts'
import type { Contact, Order } from '@shared/types.ts'

const drafts = new Map<string, string>()

export function ContactsPage() {
  const { uid } = useParams(), { contacts, orders, now } = useStore(), all = contacts!
  const waiting = F.inbox(all, orders!), rest = all.filter(c => !F.waitingSince(c)).toSorted((a, b) => (b.messages.at(-1)?.at ?? 0) - (a.messages.at(-1)?.at ?? 0)), k = all.find(c => c.uid === uid)
  const row = 'flex flex-col gap-0.5 border-b px-4 py-2 lg:px-6'
  return (
    <div className="flex min-h-0 flex-1">
      <div className={cn('flex w-full shrink-0 flex-col lg:w-80 lg:border-r', uid && 'hidden lg:flex')}>
        <PageHead title="Khách liên hệ" className="min-h-16 border-b" />
        <div className="min-h-0 flex-1 overflow-y-auto">
          {!waiting.length && !rest.length && <Empty title="Chưa có khách nào nhắn tiệm" />}
          {!!waiting.length && <h2 className="border-b bg-panel px-4 py-1.5 font-medium text-muted-foreground lg:px-6">Đang chờ tiệm, lâu nhất trước</h2>}
          {waiting.map(w => (
            <Link key={w.key} to={w.orderId ? '/don/' + w.orderId : '/lien-he/' + w.uid} className={cn(row, !w.orderId && w.uid === uid ? 'bg-selected' : 'hover:bg-panel')}>
              <span className="flex justify-between gap-2"><span className="truncate font-medium">{w.name}</span><span className={cn('shrink-0', now - w.since >= 3_600_000 ? 'text-destructive' : 'text-muted-foreground')}>chờ {F.span(now - w.since)}</span></span>
              <span className="truncate">{w.text}</span><span className="text-xs text-muted-foreground">{w.orderId ? 'Yêu cầu bánh ' + w.orderId : 'Hỏi chung'}</span>
            </Link>
          ))}
          {!!rest.length && <h2 className="border-b bg-panel px-4 py-1.5 font-medium text-muted-foreground lg:px-6">Đã trả lời</h2>}
          {rest.map(c => <Link key={c.uid} to={'/lien-he/' + c.uid} className={cn(row, c.uid === uid ? 'bg-selected' : 'hover:bg-panel')}><span className="flex justify-between gap-2"><span className="truncate font-medium">{c.name}</span><span className="shrink-0 text-muted-foreground">{c.open ? 'chờ khách' : 'đã khép'}</span></span><span className="truncate text-muted-foreground">{c.messages.at(-1)?.text}</span></Link>)}
        </div>
      </div>
      <div className={cn('min-w-0 flex-1 flex-col', uid ? 'flex' : 'hidden lg:flex')}>
        {k ? <Talk key={k.uid} k={k} /> : <Empty title={uid ? 'Không tìm thấy khách này' : 'Chọn một khách để đọc và trả lời'}>{!uid && 'Khách đang trao đổi về một bánh cụ thể thì mở thẳng vào đơn của họ.'}</Empty>}
      </div>
    </div>
  )
}

function Talk({ k }: { k: Contact }) {
  const { say, closeContact, now, me, orders, products, openFromContact } = useStore(), [how, setHow] = useState<Order['delivery'] | null>(null), [t0] = useState(Date.now), [text, setText] = useState(drafts.get(k.uid) ?? ''), [busy, setBusy] = useState(false), end = useRef<HTMLDivElement>(null)
  const type = (v: string) => { setText(v); drafts.set(k.uid, v) }
  const send = async () => { if (!text.trim() || busy) return; setBusy(true); if (await say(k.uid, text)) type(''); setBusy(false) }
  const cake = F.askedCake(k, products ?? []), answered = k.messages.some(m => m.side === 'shop')
  useEffect(() => { end.current?.scrollIntoView({ block: 'end' }) }, [k.messages.length])
  const theirs = orders!.filter(o => o.userId === k.uid).slice(0, 5)
  return <>
    <header className="flex min-h-16 shrink-0 flex-wrap items-center gap-2 border-b px-4 py-2 lg:px-6">
      <Button asChild variant="ghost" size="icon" className="lg:hidden"><Link to="/lien-he" aria-label="Về danh sách khách"><ChevronLeft /></Link></Button>
      <div className="min-w-0 flex-1"><h2 className="truncate text-xl font-semibold">{k.name}</h2>{!!theirs.length && <p className="truncate text-muted-foreground">Đơn của khách: {theirs.map((o, i) => <span key={o.id}>{i > 0 && ', '}<Link to={'/don/' + o.id} className="text-foreground underline underline-offset-4">{o.id}</Link></span>)}</p>}</div>
      {k.phone && <><Button asChild variant="secondary"><a href={telLink(k.phone)}><Phone /><span className="sr-only sm:not-sr-only">{k.phone}</span></a></Button><Button asChild variant="secondary"><a href={zaloLink(k.phone)} target="_blank" rel="noreferrer"><MessageCircle /><span className="sr-only sm:not-sr-only">Zalo</span></a></Button></>}
      {k.open && <Button variant="ghost" onClick={() => void closeContact(k.uid)}>Khép lại</Button>}
    </header>
    <div className="min-h-0 flex-1 overflow-y-auto px-4 py-4 lg:px-6">
      <div className="mx-auto flex max-w-[740px] flex-col gap-3">
        {k.aiPart && <details className="border-b pb-3"><summary className="cursor-pointer font-medium">Khách đã hỏi trợ lý tự động trước đó</summary><p className="mt-1 text-xs text-muted-foreground">Câu trả lời trong đoạn này do AI viết, tiệm chưa kiểm lại.</p><p className="mt-2 whitespace-pre-wrap">{k.aiPart}</p></details>}
        {k.messages.map((m, i) => {
          const own = m.side === 'shop', asked = products?.find(p => p.id === m.product)
          return <div key={i} className={cn('flex max-w-[80%] flex-col', own && 'items-end self-end')}>{asked && <span className="mb-1 flex items-center gap-3 rounded-xl bg-panel p-2 ring-1 ring-border"><CakeImage p={asked} className="size-14 rounded-md object-cover" /><span className="pr-2"><span className="block font-medium">{asked.name}</span><span className="text-muted-foreground">{needsTalk(asked) ? ASK_PRICE : F.vnd(asked.price)}</span></span></span>}<p className={cn('w-fit rounded-xl px-3 py-2 break-words whitespace-pre-wrap', own ? 'bg-selected' : 'bg-panel ring-1 ring-border')}>{m.text}</p><p className="mt-0.5 text-xs text-muted-foreground">{m.uid === me.uid ? 'Bạn' : own ? 'Tiệm, ' + m.name : m.name}, {F.when(m.at, now)}</p>{m.order && <Link to={'/don/' + m.order} className="mt-1 font-medium underline underline-offset-4">Mở đơn {m.order}</Link>}</div>
        })}
        <div ref={end} />
      </div>
    </div>
    <div className="border-t px-4 py-3 lg:px-6"><div className="mx-auto max-w-[740px] rounded-xl bg-input p-2 has-[textarea:focus-visible]:outline-2 has-[textarea:focus-visible]:outline-ring">
      <Textarea aria-label={`Trả lời ${k.name}`} rows={2} value={text} maxLength={F.TEXT_MAX} onChange={e => type(e.target.value)} onKeyDown={enterSends(() => void send())} placeholder="Trả lời khách. Enter để gửi, Shift Enter để xuống dòng" className="max-h-40 min-h-12 resize-none bg-transparent focus-visible:outline-none" />
      <div className="flex items-center justify-between gap-2"><Button variant="secondary" size="sm" className="bg-selected" disabled={!answered} title={answered ? undefined : 'Trả lời khách trước, thống nhất rồi hãy lập phiếu'} onClick={() => setHow('PICKUP')}>Lập phiếu chốt</Button><Button size="icon" className="rounded-full pointer-coarse:size-11" aria-label="Gửi lời nhắn" disabled={!text.trim() || busy} onClick={() => void send()}><SendHorizontal /></Button></div>
    </div></div>
    {how && <QuoteFromTalk o={F.orderFromContact('mới', k, cake, how, me, t0)} talk={talkOfContact(k)} cake={cake?.name ?? ''} onDelivery={setHow} close={() => setHow(null)} go={a => openFromContact(k, cake, how, a)} />}
  </>
}
