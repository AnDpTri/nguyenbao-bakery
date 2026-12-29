import { CircleAlert, CircleCheck, CircleDashed, CircleDot, CircleX, Clock, type LucideIcon } from 'lucide-react'
import type { ComponentProps, ReactNode } from 'react'
import { cn } from 'cn'
import { Tooltip, TooltipContent, TooltipTrigger } from '@/components/ui/tooltip'
import { match, statusLabel } from '@shared/flow.ts'
import type { Order } from '@shared/types.ts'

/** Trạng thái là icon và chữ thường, không nền: cả bảng yên, chỉ việc bất thường mới có màu. */
export function StatusText({ o, now }: { o: Order; now: number }) {
  const late = match('LATE', o, now)
  const [Icon, tone]: [LucideIcon, string] = late ? [CircleAlert, 'text-destructive'] : o.status === 'DONE' ? [CircleCheck, 'text-success'] : o.status === 'CANCELLED' ? [CircleX, 'text-muted-foreground']
    : o.status === 'WAITING' ? [CircleDashed, 'text-warning'] : match('WAIT_CUSTOMER', o, now) ? [Clock, 'text-muted-foreground'] : [CircleDot, 'text-muted-foreground']
  return <span className="flex min-w-0 items-center gap-2"><Icon className={cn('size-4 shrink-0', tone)} aria-hidden /><span className="truncate">{statusLabel(o)}{late && ', quá giờ hẹn'}</span></span>
}

export function Empty({ title, children }: { title: string; children?: ReactNode }) {
  return <div className="flex flex-col items-center gap-2 px-4 py-16 text-center"><p className="text-base font-medium">{title}</p>{children && <div className="max-w-md text-muted-foreground">{children}</div>}</div>
}

/** Tiêu đề trang và hành động của trang, cùng một lề với mọi thứ bên dưới */
export function PageHead({ title, sub, children, className }: { title: ReactNode; sub?: ReactNode; children?: ReactNode; className?: string }) {
  return (
    <header className={cn('flex min-h-14 shrink-0 flex-wrap items-center gap-x-4 gap-y-2 px-4 py-2 lg:px-6', className)}>
      <div className="min-w-0 flex-1"><h1 className="truncate text-xl font-semibold">{title}</h1>{sub && <p className="text-muted-foreground">{sub}</p>}</div>
      {children}
    </header>
  )
}

export function Pair({ k, children, strong }: { k: ReactNode; children: ReactNode; strong?: boolean }) {
  return <div className={cn('flex justify-between gap-4 py-0.5', strong && 'text-base font-semibold')}><dt className={cn('shrink-0', !strong && 'text-muted-foreground')}>{k}</dt><dd className="min-w-0 text-right break-words">{children}</dd></div>
}

/** Mục trong trang: tên mục, đường kẻ trên, không khung */
export function Section({ title, hint, children, className }: { title: string; hint?: ReactNode; children: ReactNode; className?: string }) {
  return (
    <section className={cn('border-t px-4 py-4 first:border-t-0', className)}>
      <div className="mb-2 flex items-baseline justify-between gap-4"><h2 className="text-base font-semibold">{title}</h2>{hint && <span className="text-xs text-muted-foreground">{hint}</span>}</div>
      {children}
    </section>
  )
}

/** Nhóm lọc hoặc chuyển mục: mục đang chọn là mảng xám, chữ đậm vừa */
export function Tabs<T extends string | number>({ items, value, onPick, label }: { items: [T, string, number?][]; value: T; onPick: (v: T) => void; label: string }) {
  return (
    <div role="group" aria-label={label} className="-ml-2 flex min-w-0 gap-0.5 overflow-x-auto py-0.5 pl-0.5">
      {items.map(([v, text, n]) => (
        <button key={v} aria-pressed={v === value} onClick={() => onPick(v)}
          className={cn('h-8 shrink-0 rounded-md px-2 whitespace-nowrap pointer-coarse:h-11', v === value ? 'bg-selected font-medium' : 'text-muted-foreground hover:bg-accent hover:text-foreground')}>
          {text}{!!n && <span className="ml-1.5 text-foreground">{n}</span>}
        </button>
      ))}
    </div>
  )
}

export function Tip({ text, children, ...p }: { text: string; children: ReactNode } & ComponentProps<typeof TooltipContent>) {
  return <Tooltip><TooltipTrigger asChild>{children}</TooltipTrigger><TooltipContent sideOffset={4} {...p}>{text}</TooltipContent></Tooltip>
}

/** Enter gửi, Shift+Enter xuống dòng. Đang gõ dở dấu tiếng Việt thì Enter chỉ chốt chữ. */
export const enterSends = (send: () => void) => (e: React.KeyboardEvent) => { if (e.key === 'Enter' && !e.shiftKey && !e.nativeEvent.isComposing) { e.preventDefault(); send() } }

const digits = (s: string) => s.replace(/\D/g, '')
export const telLink = (phone: string) => 'tel:' + digits(phone)
export const zaloLink = (phone: string) => 'https://zalo.me/' + digits(phone)
