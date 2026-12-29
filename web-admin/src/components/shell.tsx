import { Bell, BookOpenText, CakeSlice, CalendarCheck, ChartNoAxesColumn, ChevronsUpDown, CircleUser, ClipboardList, LogOut, MessagesSquare, Monitor, Moon, PanelLeft, Search, Store, Sun, Users, type LucideIcon } from 'lucide-react'
import { useEffect, useMemo, useRef, useState } from 'react'
import { cn } from 'cn'
import { NavLink, Outlet, useLocation, useNavigate } from 'react-router'
import logo from '@/assets/logo.webp'
import { OrderPic } from '@/components/cake'
import { Empty, StatusText, Tip } from '@/components/parts'
import { CommandDialog, CommandEmpty, CommandGroup, CommandInput, CommandItem, CommandList } from '@/components/ui/command'
import { DropdownMenu, DropdownMenuCheckboxItem, DropdownMenuContent, DropdownMenuItem, DropdownMenuLabel, DropdownMenuRadioGroup, DropdownMenuRadioItem, DropdownMenuSeparator, DropdownMenuTrigger } from '@/components/ui/dropdown-menu'
import * as F from '@shared/flow.ts'
import { useStore } from '@/lib/store'

const saved = (k: string, d: string) => localStorage.getItem(k) ?? d

function useTheme() {
  const [theme, set] = useState(() => saved('mau', 'system'))
  useEffect(() => {
    localStorage.setItem('mau', theme)
    const m = matchMedia('(prefers-color-scheme: dark)'), paint = () => document.documentElement.classList.toggle('dark', theme === 'dark' || (theme === 'system' && m.matches))
    paint(); m.addEventListener('change', paint)
    return () => m.removeEventListener('change', paint)
  }, [theme])
  return [theme, set] as const
}

/** Có việc mới trong lúc đang xem tab khác thì báo ra màn hình máy tính. Chỉ chạy khi người dùng bật. */
function useAlerts(todo: { id: string; title: string; text: string; to: string }[], ready: boolean) {
  const [on, set] = useState(() => saved('bao-viec', '') === '1' && 'Notification' in window && Notification.permission === 'granted')
  const seen = useRef<Set<string> | null>(null), go = useNavigate()
  useEffect(() => {
    if (!ready) return
    const fresh = seen.current ? todo.filter(t => !seen.current!.has(t.id)) : []
    seen.current = new Set(todo.map(t => t.id))
    if (on && document.hidden) fresh.forEach(t => { const n = new Notification(t.title, { body: t.text, icon: logo, tag: t.id }); n.onclick = () => { window.focus(); go(t.to); n.close() } })
  }, [todo, ready, on, go])
  return [on, async (v: boolean) => {
    const ok = v && 'Notification' in window && (await Notification.requestPermission()) === 'granted'
    localStorage.setItem('bao-viec', ok ? '1' : ''); set(ok)
  }] as const
}

export function Shell() {
  const { orders, contacts, now, me, demo, error, signOut } = useStore(), go = useNavigate(), { pathname } = useLocation()
  const [theme, setTheme] = useTheme()
  const [small, setSmall] = useState(() => saved('thanh-ben', innerWidth < 1024 ? 'gon' : '') === 'gon')
  const [find, setFind] = useState(false), [q, setQ] = useState('')
  const todo = useMemo(() => (orders ?? []).filter(o => F.match('TODO', o, now)), [orders, now])
  const waiting = useMemo(() => F.inbox(contacts ?? [], orders ?? []), [contacts, orders])
  const [alerts, setAlerts] = useAlerts(useMemo(() => [
    ...todo.map(o => ({ id: o.id + '-' + o.log.length, title: `${o.customerName}, đơn #${o.id}`, text: F.turn(o, now).text, to: '/don/' + o.id })),
    ...waiting.filter(w => !w.orderId).map(w => ({ id: w.key + w.since, title: w.name, text: w.text, to: '/lien-he/' + w.uid })),
  ], [todo, waiting, now]), !!orders && !!contacts)

  useEffect(() => { localStorage.setItem('thanh-ben', small ? 'gon' : 'rong') }, [small])
  useEffect(() => { document.title = (todo.length ? `(${todo.length}) ` : '') + 'Quản trị Nguyên Bảo Bakery' }, [todo.length])
  useEffect(() => {
    const key = (e: KeyboardEvent) => { if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'k') { e.preventDefault(); setFind(f => !f) } }
    addEventListener('keydown', key); return () => removeEventListener('keydown', key)
  }, [])
  const hits = useMemo(() => q.trim() ? (orders ?? []).filter(o => F.searchOrder(o, q)).slice(0, 8) : todo.slice(0, 8), [q, orders, todo])
  const open = (to: string) => { setFind(false); setQ(''); go(to) }

  const nav: [string, string, LucideIcon, number][] = [['/', 'Hôm nay', CalendarCheck, 0], ['/don', 'Đơn hàng', ClipboardList, todo.length], ['/lien-he', 'Khách liên hệ', MessagesSquare, waiting.length], ...me.isAdmin ? [['/san-pham', 'Sản phẩm', CakeSlice, 0] as [string, string, LucideIcon, number]] : [], ['/so-thu-chi', 'Sổ thu chi', BookOpenText, 0], ...me.isAdmin ? [['/bao-cao', 'Báo cáo', ChartNoAxesColumn, 0], ['/khach-hang', 'Khách hàng', Users, 0], ['/cua-hang', 'Cửa hàng', Store, 0]] as [string, string, LucideIcon, number][] : []]
  // Điện thoại chỉ đủ chỗ cho việc hằng ngày, phần còn lại nằm trong nút Thêm
  const front = nav.slice(0, 4), more = nav.slice(4)
  const menu = (
    <DropdownMenuContent side="top" align="start" className="w-60">
      <DropdownMenuLabel className="truncate font-normal text-muted-foreground">{me.email}</DropdownMenuLabel>
      {!!more.length && <div className="md:hidden"><DropdownMenuSeparator />{more.map(([to, label, Icon]) => <DropdownMenuItem key={to} onSelect={() => go(to)}><Icon />{label}</DropdownMenuItem>)}</div>}
      <DropdownMenuSeparator />
      <DropdownMenuRadioGroup value={theme} onValueChange={setTheme}>
        {([['light', 'Nền sáng', Sun], ['dark', 'Nền tối', Moon], ['system', 'Theo hệ thống', Monitor]] as const).map(([v, t, I]) => <DropdownMenuRadioItem key={v} value={v}><I />{t}</DropdownMenuRadioItem>)}
      </DropdownMenuRadioGroup>
      <DropdownMenuSeparator />
      <DropdownMenuCheckboxItem checked={alerts} onCheckedChange={v => void setAlerts(v === true)}><Bell />Báo khi có việc mới</DropdownMenuCheckboxItem>
      <DropdownMenuSeparator />
      <DropdownMenuItem onSelect={signOut}><LogOut />{'Đăng xuất'}</DropdownMenuItem>
    </DropdownMenuContent>
  )
  return (
    <div className="flex h-dvh">
      <a href="#noi-dung" onClick={e => { e.preventDefault(); document.getElementById('noi-dung')?.focus() }} className="fixed top-2 left-2 z-50 -translate-y-16 rounded-md bg-popover px-3 py-2 focus:translate-y-0">Tới nội dung</a>
      <aside className={cn('hidden shrink-0 flex-col border-r bg-panel md:flex', small ? 'w-14' : 'w-60')}>
        <div className={cn('flex h-14 items-center gap-2 px-3', small && 'justify-center px-0')}>
          {!small && <><img src={logo} alt="" className="size-8 rounded-full" /><span className="flex-1 truncate font-semibold">Nguyên Bảo Bakery</span></>}
          <Tip text={small ? 'Mở rộng thanh bên' : 'Thu gọn thanh bên'} side="right"><button onClick={() => setSmall(!small)} aria-label={small ? 'Mở rộng thanh bên' : 'Thu gọn thanh bên'} className="flex size-8 items-center justify-center rounded-md text-muted-foreground hover:bg-accent"><PanelLeft className="size-4" /></button></Tip>
        </div>
        <div className="px-2 pb-2">
          <button onClick={() => setFind(true)} aria-label="Tìm nhanh, phím tắt Ctrl K" className={cn('flex h-8 w-full items-center gap-2 rounded-md bg-background px-2 text-muted-foreground hover:text-foreground dark:bg-input', small && 'justify-center')}>
            <Search className="size-4 shrink-0" />{!small && <><span className="flex-1 text-left">Tìm nhanh</span><kbd className="font-sans text-xs">Ctrl K</kbd></>}
          </button>
        </div>
        <nav aria-label="Trang" className="flex flex-1 flex-col gap-0.5 px-2">
          {nav.map(([to, label, Icon, n]) => (
            <NavLink key={to} to={to} end={to === '/'} title={small ? label : undefined} aria-label={n ? `${label}, ${n} mục đang chờ` : label}
              className={({ isActive }) => cn('relative flex h-8 items-center gap-2 rounded-md px-2', small && 'justify-center', isActive ? 'bg-selected font-medium' : 'hover:bg-accent')}>
              <Icon className="size-4 shrink-0" />{!small && <span className="flex-1">{label}</span>}
              {n > 0 && <span className={cn('min-w-5 rounded-full bg-brand px-1.5 text-center text-xs font-medium text-brand-foreground', small && 'absolute -top-1 right-0 min-w-4 px-1')}>{n}</span>}
            </NavLink>
          ))}
        </nav>
        {!small && demo && <p className="px-4 pb-2 text-xs text-muted-foreground">Tài khoản thử. Khách Chi Lan nối thật với app, còn lại là dữ liệu mẫu.</p>}
        <DropdownMenu>
          <DropdownMenuTrigger className={cn('m-2 flex min-h-10 items-center gap-2 rounded-md px-2 py-1 text-left hover:bg-accent', small && 'justify-center')} aria-label="Tài khoản và cài đặt">
            {small ? <span className="font-medium">{me.name.trim().split(' ').at(-1)?.[0]}</span> : <><span className="min-w-0 flex-1"><span className="block truncate font-medium">{me.name}</span><span className="block text-xs text-muted-foreground">{me.isAdmin ? 'Quản trị' : 'Nhân viên'}</span></span><ChevronsUpDown className="size-4 text-muted-foreground" /></>}
          </DropdownMenuTrigger>
          {menu}
        </DropdownMenu>
      </aside>

      <main id="noi-dung" tabIndex={-1} className="flex min-w-0 flex-1 flex-col pb-14 outline-none md:pb-0">
        {error && <p role="alert" className="border-b px-4 py-2 text-destructive lg:px-6">{error}</p>}
        {!orders || !contacts ? error ? null : <Empty title="Đang tải đơn và tin nhắn…" /> : <Outlet />}
      </main>

      <nav aria-label="Trang" className="fixed inset-x-0 bottom-0 z-10 flex h-14 border-t bg-panel md:hidden">
        {front.map(([to, label, Icon, n]) => (
          <NavLink key={to} to={to} end={to === '/'} className={({ isActive }) => cn('relative flex flex-1 flex-col items-center justify-center gap-0.5 text-xs', isActive || (to === '/don' && pathname.startsWith('/don')) ? 'font-medium' : 'text-muted-foreground')}>
            <Icon className="size-5" />{label.replace('Khách liên', 'Liên')}{n > 0 && <span className="absolute top-1 left-1/2 ml-2 min-w-4 rounded-full bg-brand px-1 text-center text-xs text-brand-foreground">{n}</span>}
          </NavLink>
        ))}
        <DropdownMenu><DropdownMenuTrigger className="flex flex-1 flex-col items-center justify-center gap-0.5 text-xs text-muted-foreground"><CircleUser className="size-5" />Thêm</DropdownMenuTrigger>{menu}</DropdownMenu>
      </nav>

      <CommandDialog open={find} onOpenChange={setFind} showCloseButton={false}>
        <CommandInput value={q} onValueChange={setQ} placeholder="Mã đơn, tên hoặc số điện thoại khách" />
        <CommandList>
          <CommandEmpty>Không có đơn nào khớp.</CommandEmpty>
          <CommandGroup heading={q.trim() ? 'Đơn hàng' : 'Đang cần xử lý'}>
            {hits.map(o => (
              <CommandItem key={o.id} value={o.id} onSelect={() => open('/don/' + o.id)}>
                <OrderPic o={o} className="size-8" /><span className="w-16 shrink-0 text-muted-foreground">{o.id}</span><span className="min-w-0 flex-1 truncate"><span className="font-medium">{o.customerName}</span>, {F.summary(o)}</span>
                <span className="w-32 shrink-0"><StatusText o={o} now={now} /></span>
              </CommandItem>
            ))}
          </CommandGroup>
          {!q.trim() && <CommandGroup heading="Mở trang">{nav.map(([to, label, Icon]) => <CommandItem key={to} value={'trang ' + label} onSelect={() => open(to)}><Icon />{label}</CommandItem>)}</CommandGroup>}
        </CommandList>
      </CommandDialog>
    </div>
  )
}
