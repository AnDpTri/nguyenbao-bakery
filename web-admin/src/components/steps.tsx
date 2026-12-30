import { Plus, Trash2 } from 'lucide-react'
import { useEffect, useId, useState, type ComponentProps, type FormEvent, type ReactNode } from 'react'
import { Pair, Tabs } from '@/components/parts'
import { Button } from '@/components/ui/button'
import { Dialog, DialogContent, DialogDescription, DialogTitle } from '@/components/ui/dialog'
import { Input } from '@/components/ui/input'
import { Textarea } from '@/components/ui/textarea'
import { fillSlip, talkOfOrder, type SlipReady, type TalkLine } from '@shared/slip.ts'
import * as F from '@shared/flow.ts'
import { useStore } from '@/lib/store'
import type { Action, Ask, Method, Order } from '@shared/types.ts'

/* Hộp thoại của từng việc. Mọi bước liên quan tới trạng thái và tiền đều đi qua đây trước khi ghi. Nội dung khớp với OrderForms.kt trong app. */

type FormProps = { title: string; hint?: string; ok: string; ready?: boolean; danger?: boolean; wide?: boolean; why?: string; run: () => Promise<boolean>; close: () => void; children?: ReactNode }
export function Form({ title, hint, ok, ready = true, danger, wide, why, run, close, children }: FormProps) {
  const [busy, setBusy] = useState(false)
  const submit = async (e: FormEvent) => { e.preventDefault(); e.stopPropagation(); if (!ready || busy) return; setBusy(true); if (await run()) close(); else setBusy(false) }
  return (
    <Dialog open onOpenChange={v => { if (!v && !busy) close() }}>
      <DialogContent className={wide ? 'sm:max-w-2xl' : 'sm:max-w-md'} aria-describedby={hint ? undefined : ''}>
        <form onSubmit={submit} className="flex min-h-0 flex-col">
          <div className="px-6 pt-5 pr-12 pb-4"><DialogTitle>{title}</DialogTitle>{hint && <DialogDescription className="mt-1">{hint}</DialogDescription>}</div>
          {children && <div className="flex min-h-0 flex-col gap-4 overflow-y-auto px-6 pt-0.5 pb-4">{children}</div>}
          <div className="flex items-center justify-end gap-2 border-t px-6 py-3">
            {why && <p className="min-w-0 flex-1 text-warning">{why}</p>}
            <Button type="button" variant="secondary" onClick={close} disabled={busy}>Đóng</Button>
            <Button type="submit" disabled={!ready || busy} className={danger ? 'bg-destructive text-background hover:bg-destructive/90' : ''}>{busy ? 'Đang ghi…' : ok}</Button>
          </div>
        </form>
      </DialogContent>
    </Dialog>
  )
}

export function Field({ label, optional, note, children }: { label: string; optional?: boolean; note?: ReactNode; children: (id: string) => ReactNode }) {
  const id = useId()
  return <div className="flex flex-col gap-1"><label htmlFor={id} className="font-medium">{label}{optional && <span className="font-normal text-muted-foreground"> (tùy chọn)</span>}</label>{children(id)}{note && <p className="text-xs text-muted-foreground">{note}</p>}</div>
}
type TextProps = { label: string; optional?: boolean; note?: ReactNode; value: string; set: (v: string) => void; area?: boolean } & Pick<ComponentProps<'input'>, 'maxLength' | 'placeholder' | 'autoFocus'>
export const Text = ({ label, optional, note, value, set, area, ...p }: TextProps) => <Field label={label} optional={optional} note={note}>{id => area ? <Textarea id={id} value={value} onChange={e => set(e.target.value)} {...p} /> : <Input id={id} value={value} onChange={e => set(e.target.value)} {...p} />}</Field>

/** Ô tiền: gõ số, tự tách nghìn ngay trong ô để không thừa thiếu số 0 */
const show = (n: number) => n ? F.vnd(n).slice(0, -1) : ''
const MoneyInput = ({ value, set, ...p }: { value: number; set: (n: number) => void } & Omit<ComponentProps<'input'>, 'value' | 'set'>) =>
  <Input inputMode="numeric" placeholder="0" {...p} value={show(value)} onChange={e => set(Number(e.target.value.replace(/\D/g, '').slice(0, 9)))} className={'text-right ' + (p.className ?? '')} />
export const Money = ({ label, value, set, note, autoFocus }: { label: string; value: number; set: (n: number) => void; note?: ReactNode; autoFocus?: boolean }) => <Field label={label} note={note}>{id => <MoneyInput id={id} value={value} set={set} autoFocus={autoFocus} />}</Field>
export const Pick = <T extends string | number>({ label, items, value, set }: { label: string; items: [T, string][]; value: T; set: (v: T) => void }) => <div className="flex flex-col gap-1"><span className="font-medium">{label}</span><div className="pl-2"><Tabs label={label} items={items} value={value} onPick={set} /></div></div>
export const Warn = ({ children }: { children: ReactNode }) => <p className="text-warning">{children}</p>
const METHODS: [Method, string][] = [['TRANSFER', 'Chuyển khoản'], ['CASH', 'Tiền mặt']]
const refOk = (m: Method, ref: string) => m === 'CASH' || ref.trim().length >= 4
const Ref = ({ m, value, set }: { m: Method; value: string; set: (v: string) => void }) => m === 'TRANSFER'
  ? <Text label="Mã giao dịch" value={value} set={set} maxLength={40} note="Xem trong app ngân hàng, hoặc ghi 4 số cuối tài khoản chuyển." /> : <Text label="Số phiếu thu" optional value={value} set={set} maxLength={40} />

type P = { o: Order; close: () => void; go: (a: Action, done: string) => Promise<boolean> }

export function StepDialog({ o, ask, close, over }: { o: Order; ask: Ask; close: () => void; over: string[] }) {
  const { act, me } = useStore()
  const go: P['go'] = (a, done) => act(o.id, a, done), p = { o, close, go }
  switch (ask) {
    // Phiếu đang có hiệu lực thì chỉ đề nghị đổi, giữ nguyên nội dung cũ để tiệm tự sửa
    case 'QUOTE': return F.isAgreed(o) ? <Quote {...p} /> : <QuoteFromTalk {...p} talk={talkOfOrder(o)} cake={F.summary(o)} />
    case 'MONEY': return <MoneyIn {...p} />
    case 'REFUND': return <Refund {...p} />
    case 'FIX': return <Fix {...p} />
    case 'SHOP_CANCEL': return <Cancel {...p} admin={me.isAdmin} />
    case 'RESOLVE': return <Resolve {...p} admin={me.isAdmin} />
    case 'TALK': return <Talk {...p} />
    case 'HELP': return <Help {...p} />
    case 'NOT_FOUND': return <Say {...p} title="Chưa thấy tiền về" hint={`Khách báo chuyển ${F.vnd(F.openTransfer(o)?.amount ?? 0)}, mã ${F.openTransfer(o)?.ref ?? ''}.`} label="Nhắn khách kiểm tra gì" eg="Ví dụ: sao kê đến 10:30 chưa có khoản này, bạn xem lại số tài khoản nhận" ok="Gửi khách" min={3} make={note => ({ do: 'TransferNotFound', note })} done="Đã báo khách kiểm tra lại" />
    case 'KEEP': return <Say {...p} title="Trả lời yêu cầu hủy" hint={`Khách viết: “${F.openCancelRequest(o)?.text ?? ''}”. Gửi xong đơn làm tiếp, khách vẫn nhắn lại được.`} label="Lời nhắn cho khách" eg="Ví dụ: bánh đã nướng xong cốt, tiệm đổi giờ giao được không?" ok="Gửi khách" min={5} make={text => ({ do: 'Message', text })} done="Đã trả lời khách" />
    case 'DELIVERY_FAILED': return <Say {...p} title="Giao chưa được" hint="Đơn quay về bước đã làm xong để hẹn giao lại." label="Lý do" eg="Ví dụ: gọi 3 lần khách không nghe máy" ok="Ghi lại" min={3} make={reason => ({ do: 'DeliveryFailed', reason })} done="Đã ghi, hẹn khách giao lại nhé" />
    case 'WITHDRAW': return <Form title="Rút đề nghị đổi?" hint="Phiếu đã chốt vẫn giữ nguyên, khách thấy tiệm đã rút." ok="Rút đề nghị" close={close} run={() => go({ do: 'WithdrawChange' }, 'Đã rút, phiếu cũ giữ nguyên')} />
    case 'CONFIRM': return (
      <Form title={`Nhận đơn ${o.id}?`} hint="Nhận đơn là cam kết làm đúng món, đúng giờ, đúng giá này." ok="Nhận đơn" close={close} run={() => go({ do: 'Confirm' }, 'Đã nhận đơn, khách thấy trong đơn của mình')}>
        <dl>{o.lines.map((l, i) => <Pair key={i} k={`${l.name}, ${l.option}`}>×{l.quantity}</Pair>)}<Pair k="Giờ nhận">{F.when(o.receiveAt)}</Pair><Pair k="Khách trả">{F.vnd(o.total)}</Pair><Pair k="Trước khi làm">{F.needsDeposit(o) ? 'chờ cọc ' + F.vnd(F.deposit(o)) : 'không cần cọc'}</Pair></dl>
        {over.map(t => <Warn key={t}>Vượt sức làm. {t}</Warn>)}
      </Form>)
    case 'FINISH': {
      const ship = o.delivery === 'SHIP', name = F.mainStep(o, me.isAdmin)?.[0] ?? ''
      const hint = o.status === 'CONFIRMED' ? 'Từ lúc này khách không tự hủy được nữa, chỉ gửi yêu cầu.' : o.status === 'IN_PROGRESS' ? 'Đơn bên khách chuyển sang “Đã làm xong”.' : o.status === 'READY' && ship ? 'Đơn bên khách chuyển sang “Đang giao”.' : `Đã thu đủ ${F.vnd(o.total)} và giao bánh cho khách.`
      return <Form title={name + '?'} hint={hint} ok={name} close={close} run={() => go({ do: 'Advance' }, 'Đã ghi vào sổ của đơn')} />
    }
  }
}

function Say({ title, hint, label, eg, ok, min, make, done, close, go }: P & { title: string; hint: string; label: string; eg: string; ok: string; min: number; make: (t: string) => Action; done: string }) {
  const [t, set] = useState('')
  return <Form title={title} hint={hint} ok={ok} ready={t.trim().length >= min} close={close} run={() => go(make(t), done)}><Text label={label} area autoFocus value={t} set={set} maxLength={400} placeholder={eg} /></Form>
}

function MoneyIn({ o, close, go }: P) {
  const told = F.openTransfer(o), miss = F.depositMissing(o), due = F.due(o)
  const [amount, setAmount] = useState(told?.amount ?? (miss || due)), [method, setMethod] = useState<Method>(told || miss ? 'TRANSFER' : 'CASH'), [ref, setRef] = useState(told?.ref ?? ''), [note, setNote] = useState('')
  return (
    <Form title={`Ghi nhận tiền đơn ${o.id}`} hint={told ? `Khách báo đã chuyển ${F.vnd(told.amount)}, mã ${told.ref}. Mở sao kê ngân hàng, thấy đúng khoản này rồi hãy ghi.` : 'Chỉ ghi khi tiền đã nằm trong tay hoặc đã vào tài khoản. Khách sẽ thấy khoản này ngay.'}
      ok={`Đã nhận ${F.vnd(amount)}`} ready={amount > 0 && refOk(method, ref)} close={close} run={() => go({ do: 'RecordMoney', amount, method, ref, note }, `Đã ghi ${F.vnd(amount)} vào sổ của đơn`)}>
      <dl><Pair k="Còn phải thu">{F.vnd(due)}</Pair></dl>
      <Pick label="Hình thức" items={METHODS} value={method} set={setMethod} />
      <Money label="Số tiền thực nhận" value={amount} set={setAmount} autoFocus />
      <Ref m={method} value={ref} set={setRef} />
      <Text label="Ghi chú" optional value={note} set={setNote} maxLength={120} />
      {amount > due && <Warn>Nhiều hơn số còn phải thu {F.vnd(amount - due)}. Phần thừa sẽ thành khoản cần hoàn khách.</Warn>}
    </Form>
  )
}

function Refund({ o, close, go }: P) {
  const left = F.refundLeft(o), [amount, setAmount] = useState(left), [method, setMethod] = useState<Method>('TRANSFER'), [ref, setRef] = useState('')
  return (
    <Form title={`Hoàn tiền đơn ${o.id}`} hint="Trang này không tự chuyển tiền. Bạn chuyển cho khách trước, rồi ghi lại ở đây. Khách sẽ được hỏi đã nhận chưa." ok={`Đã hoàn ${F.vnd(amount)}`}
      ready={amount >= 1 && amount <= left && refOk(method, ref)} close={close} run={() => go({ do: 'Refund', amount, method, ref }, 'Đã ghi khoản hoàn, chờ khách xác nhận')}>
      <dl><Pair k="Còn phải hoàn">{F.vnd(left)}</Pair></dl>
      <Pick label="Hình thức" items={METHODS} value={method} set={setMethod} /><Money label="Số tiền hoàn" value={amount} set={setAmount} /><Ref m={method} value={ref} set={setRef} />
    </Form>
  )
}

function Fix({ o, close, go }: P) {
  const max = o.received - o.refunded, [amount, setAmount] = useState(0), [reason, setReason] = useState('')
  return (
    <Form title="Sửa khoản ghi nhầm" hint="Dòng cũ không bị xoá. Sổ thêm một dòng trừ kèm lý do, khách cũng thấy." ok={`Trừ ${F.vnd(amount)}`} ready={amount >= 1 && amount <= max && reason.trim().length >= 5} close={close}
      run={() => go({ do: 'FixMoney', amount, reason }, 'Đã thêm dòng sửa vào sổ')}>
      <dl><Pair k="Đang ghi đã nhận">{F.vnd(o.received)}</Pair></dl>
      <Money label="Số tiền cần trừ bớt" value={amount} set={setAmount} autoFocus note={`Tối đa ${F.vnd(max)}.`} /><Text label="Lý do" value={reason} set={setReason} maxLength={150} placeholder="Ví dụ: ghi nhầm đơn khác" />
    </Form>
  )
}

function Cancel({ o, close, go, admin }: P & { admin: boolean }) {
  const held = o.received - o.refunded, asked = F.openCancelRequest(o), [reason, setReason] = useState(''), [refund, setRefund] = useState(held), first = !o.log.some(e => e.by === 'shop')
  return (
    <Form danger title={`${first ? 'Từ chối' : 'Hủy'} đơn ${o.id}`} hint={asked ? `Khách xin hủy: “${asked.text}”` : 'Khách sẽ thấy nguyên văn lý do bạn ghi. Đơn đã hủy thì không mở lại được.'} ok={first ? 'Từ chối đơn' : 'Hủy đơn'}
      ready={reason.trim().length >= 5 && refund <= held} close={close} run={() => go({ do: 'ShopCancel', reason, refund }, `Đã hủy đơn ${o.id}`)}>
      <Text label="Lý do" area autoFocus value={reason} set={setReason} maxLength={300} placeholder="Ví dụ: tiệm đã kín lịch ngày này" />
      {held > 0 && <><dl><Pair k="Tiệm đang giữ của khách">{F.vnd(held)}</Pair></dl>
        {admin ? <Money label="Sẽ hoàn khách" value={refund} set={setRefund} /> : <p className="text-muted-foreground">Sẽ hoàn đủ {F.vnd(held)}. Muốn giữ lại một phần cần tài khoản quản trị.</p>}
        {refund < held && <Warn>Giữ lại {F.vnd(held - refund)}. Ghi rõ trong lý do: phần này trả cho nguyên liệu, công nào.</Warn>}</>}
    </Form>
  )
}

function Resolve({ o, close, go, admin }: P & { admin: boolean }) {
  const held = o.received - o.refunded - F.refundLeft(o), [text, setText] = useState(''), [refund, setRefund] = useState(0)
  return (
    <Form title="Trả lời khiếu nại" hint={`Khách báo: “${F.openIssue(o)?.text ?? ''}”`} ok="Gửi trả lời" ready={text.trim().length >= 5 && refund <= held} close={close} run={() => go({ do: 'ResolveIssue', text, refund }, 'Đã trả lời khách')}>
      <Text label="Tiệm xử lý thế nào" area autoFocus value={text} set={setText} maxLength={400} placeholder="Ví dụ: làm lại bánh, giao trước 18:00 hôm nay" />
      {admin ? <Money label="Hoàn cho khách, nếu có" value={refund} set={setRefund} note={`Tối đa ${F.vnd(held)}.`} /> : <p className="text-muted-foreground">Cần hoàn tiền thì nhờ tài khoản quản trị trả lời.</p>}
    </Form>
  )
}

const WAYS = ['Gọi điện', 'Zalo', 'Tại tiệm']
function Talk({ o, close, go }: P) {
  const [way, setWay] = useState(o.brief?.contact === 'ZALO' ? 'Zalo' : 'Gọi điện'), [text, setText] = useState('')
  return (
    <Form title="Ghi lại cuộc trao đổi" hint="Gọi hoặc nhắn khách trước, rồi ghi điều hai bên đã thống nhất. Khách đọc và xác nhận đúng thì mới gửi được phiếu chốt." ok="Gửi khách xác nhận" ready={text.trim().length >= 10} close={close}
      run={() => go({ do: 'NoteTalk', channel: way, text }, 'Đã ghi, chờ khách xác nhận')}>
      <Pick label="Đã trao đổi qua" items={WAYS.map(w => [w, w])} value={way} set={setWay} />
      <Text label="Hai bên đã thống nhất gì" area autoFocus value={text} set={setText} maxLength={400} placeholder="Ví dụ: bánh 20cm cốt vani, ít ngọt, chữ Mừng thọ Bà 80, giao 10:00 thứ bảy" />
    </Form>
  )
}

function Help({ o, close, go }: P) {
  const miss = F.missingFor(o), [text, setText] = useState(() => F.draftQuestion(o))
  return (
    <Form title="Soạn câu hỏi cho khách" hint="Lời nhắn điền sẵn theo mẫu câu, từ những gì khách đã kể. Bạn đọc và sửa trước, trang không tự gửi." ok="Gửi khách" ready={!!text.trim()} close={close} run={() => go({ do: 'Message', text }, 'Đã gửi khách')}>
      {miss.length ? <div><p className="font-medium">Còn chưa rõ</p><ul className="list-disc pl-5">{miss.map(m => <li key={m}>{m}</li>)}</ul></div> : <p className="text-success">Đã đủ thông tin để lập phiếu chốt.</p>}
      <Text label="Lời nhắn" area value={text} set={setText} maxLength={500} />
    </Form>
  )
}

const toLocal = (ms: number) => ms ? new Date(ms + 7 * 3_600_000).toISOString().slice(0, 16) : ''
/** Phiếu chốt: bánh, giờ, chỗ và từng khoản tiền. Đơn đã chốt rồi thì đây là đề nghị đổi. */
/** Mở phiếu chốt sau khi trợ lý đọc xong cuộc trao đổi. Chờ lâu thì bỏ qua để tự điền. */
export function QuoteFromTalk({ o, close, go, talk, cake, onDelivery }: P & { talk: TalkLine[]; cake: string; onDelivery?: (d: Order['delivery']) => void }) {
  const { readTalk } = useStore(), [ready, setReady] = useState<SlipReady | null>(null), [skip, setSkip] = useState(false), [how, setHow] = useState<Order['delivery'] | null>(null)
  useEffect(() => { let on = true; void readTalk(talk, cake).then(f => { if (on) { const r = fillSlip(o, f, talk, Date.now()); setReady(r); onDelivery?.(r.order.delivery) } }); return () => { on = false } }, []) // eslint-disable-line react-hooks/exhaustive-deps
  if (!ready && !skip) return <Form title="Phiếu chốt" hint="Trợ lý đang đọc cuộc trao đổi để điền sẵn phiếu." ok="Tự điền luôn" ready close={close} run={async () => { setSkip(true); return false }}><p role="status" className="text-muted-foreground">Thường mất vài giây.</p></Form>
  const filled = skip ? o : ready!.order
  return <Quote o={{ ...filled, delivery: how ?? filled.delivery }} close={close} go={go} help={skip ? undefined : ready!} onDelivery={onDelivery && (d => { setHow(d); onDelivery(d) })} />
}

export function Quote({ o, close, go, onDelivery, help }: P & { onDelivery?: (d: Order['delivery']) => void; help?: SlipReady }) {
  const { shop } = useStore(), change = F.isAgreed(o), ship = o.delivery === 'SHIP', start = F.dealOf(o)
  const [cake, setCake] = useState(start.cake), [words, setWords] = useState(start.cakeText), [avoid, setAvoid] = useState(start.avoid), [at, setAt] = useState(o.receiveAt), [address, setAddress] = useState(o.address)
  const [rows, setRows] = useState(() => (o.quoteItems.length ? o.quoteItems : o.lines.length ? o.lines.map(l => ({ label: l.name.slice(0, 50) + (l.quantity > 1 ? ` ×${l.quantity}` : ''), amount: l.unitPrice * l.quantity }))
    : [{ label: ['Bánh', o.custom?.tiers, o.custom?.size].filter(Boolean).join(' '), amount: 0 }]).map((r, i) => ({ ...r, key: i })))
  const [fee, setFee] = useState(!ship ? 0 : o.quoteNo > 0 || o.shippingFee ? o.shippingFee : shop.shippingFee), [note, setNote] = useState(change ? '' : o.quoteNote), [hours, setHours] = useState(24)
  const edit = (key: number, p: Partial<(typeof rows)[0]>) => setRows(rows.map(r => r.key === key ? { ...r, ...p } : r))
  const items = rows.filter(r => r.label.trim() || r.amount).map(({ label, amount }) => ({ label, amount })), sub = items.reduce((s, i) => s + i.amount, 0), total = sub + (ship ? fee : 0) - o.discount
  // Đổi giữa giao và nhận tại tiệm ngay trong hộp này thì phí giao theo đó
  useEffect(() => { if (ship) setFee(f => f || o.shippingFee || shop.shippingFee) }, [ship]) // eslint-disable-line react-hooks/exhaustive-deps
  const wrong = cake.trim().length < 3 ? 'Ghi rõ mẫu, cỡ, vị bánh.' : ship && address.trim().length < 6 ? 'Ghi địa chỉ giao.' : !(at > Date.now()) ? 'Giờ nhận đã qua.' : !items.length || items.some(i => !i.label.trim() || !i.amount) ? 'Mỗi khoản cần tên và số tiền.' : sub < 50_000 || total <= 0 ? 'Tổng tiền bánh từ 50.000đ.' : ''
  return (
    <Form wide title={change ? 'Đề nghị đổi phiếu' : o.quoteNo > 0 ? `Phiếu chốt lần ${o.quoteNo + 1}` : 'Phiếu chốt'}
      hint={change ? 'Phiếu đang có hiệu lực giữ nguyên tới khi khách đồng ý đề nghị này.' : 'Khách đọc đúng từng dòng dưới đây. Khách đồng ý thì phiếu được chốt, không bên nào tự đổi được.'}
      ok={change ? 'Gửi đề nghị' : 'Gửi phiếu'} ready={!wrong} why={wrong} close={close}
      run={() => go({ do: 'SendQuote', items, shippingFee: ship ? fee : 0, note, validUntil: Date.now() + hours * 3_600_000, deal: { cake, cakeText: words, avoid }, receiveAt: at, address }, change ? 'Đã gửi đề nghị đổi, chờ khách đồng ý' : 'Đã gửi phiếu chốt cho khách')}>
      {help && <div role="status" className="rounded-lg bg-panel px-3 py-2 ring-1 ring-border"><p>{help.read ? 'Trợ lý đã điền từ cuộc trao đổi, bạn đọc lại từng dòng rồi sửa.' : 'Trợ lý chưa đọc được cuộc trao đổi, bạn điền tay giúp.'}</p>
        {!!help.missing.length && <Warn>Chưa thấy nói tới: {help.missing.map(m => m[0]!.toLowerCase() + m.slice(1)).join(', ')}.</Warn>}</div>}
      <Text label="Bánh gồm mẫu, cỡ, vị, trang trí" area value={cake} set={setCake} maxLength={400} />
      <div className="grid gap-4 sm:grid-cols-2">
        <Text label="Chữ trên bánh" optional value={words} set={setWords} maxLength={60} /><Text label="Dị ứng, kiêng" optional value={avoid} set={setAvoid} maxLength={200} placeholder="Chưa hỏi thì hỏi khách trước" />
        {onDelivery && <Pick label="Nhận bánh" value={o.delivery} set={onDelivery} items={[['PICKUP', 'Nhận tại tiệm'], ['SHIP', 'Giao tận nơi']]} />}
        <Field label={ship ? 'Giao lúc' : 'Khách nhận lúc'} note={at > 0 && `${F.weekday(at)}, ${F.dmy(at)}, ${F.hm(at)}`}>{id => <Input id={id} type="datetime-local" step={900} value={toLocal(at)} onChange={e => setAt(Date.parse(e.target.value + ':00+07:00') || 0)} />}</Field>
        {ship && <Text label="Địa chỉ giao" value={address} set={setAddress} maxLength={200} />}
      </div>
      <fieldset className="flex flex-col gap-2"><legend className="mb-1 font-medium">Từng khoản tiền</legend>
        {/Voucher: |Đặt sớm Noel|Combo Noel/.test(o.note) && <Warn>Khách có ưu đãi, nhớ trừ vào giá: {o.note}</Warn>}
        {rows.map(r => <div key={r.key} className="flex gap-2"><Input aria-label="Tên khoản" placeholder="Tên khoản" value={r.label} maxLength={60} onChange={e => edit(r.key, { label: e.target.value })} /><MoneyInput aria-label={`Số tiền ${r.label}`} value={r.amount} set={amount => edit(r.key, { amount })} className="w-36 shrink-0" />
          <Button type="button" variant="ghost" size="icon" aria-label={`Bỏ khoản ${r.label}`} disabled={rows.length === 1} onClick={() => setRows(rows.filter(x => x.key !== r.key))}><Trash2 /></Button></div>)}
        {ship && <div className="flex items-center gap-2 pr-10"><span className="flex-1 pl-2">Phí giao</span><MoneyInput aria-label="Phí giao" value={fee} set={setFee} className="w-36 shrink-0" /></div>}
        {rows.length < 8 && <Button type="button" variant="secondary" className="self-start" onClick={() => setRows([...rows, { label: '', amount: 0, key: Math.max(...rows.map(r => r.key)) + 1 }])}><Plus />Thêm khoản</Button>}
      </fieldset>
      <dl className="border-t pt-3">{o.discount > 0 && <Pair k="Giảm giá đã hứa với khách">−{F.vnd(o.discount)}</Pair>}<Pair k="Tổng khách trả" strong>{F.vnd(total)}</Pair>{change ? <Pair k="Phiếu cũ">{F.vnd(o.total)}</Pair> : <Pair k="Cọc trước khi làm">{F.vnd(F.depositOf(Math.max(0, total)))}</Pair>}</dl>
      <Text label={change ? 'Vì sao đổi' : 'Lời nhắn cho khách'} optional area value={note} set={setNote} maxLength={300} placeholder={change ? 'Ví dụ: khách đổi sang bánh 20cm' : 'Ví dụ: hoa kem thay hoa tươi'} />
      {!change && <Pick label="Khách trả lời trong" items={[[6, '6 giờ'], [24, '24 giờ'], [48, '48 giờ']]} value={hours} set={setHours} />}
    </Form>
  )
}
