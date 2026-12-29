import { useState, type FormEvent } from 'react'
import logo from '@/assets/logo.webp'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { reason, type Backend } from '@/lib/store'

export function LoginPage({ backend, denied }: { backend: Backend; denied: string }) {
  const [email, setEmail] = useState(() => localStorage.getItem('email') ?? ''), [password, setPassword] = useState(''), [note, setNote] = useState(''), [busy, setBusy] = useState(false)
  const run = async (job: () => Promise<void>, done = '') => { setBusy(true); setNote(''); try { await job(); setNote(done) } catch (e) { setNote(reason(e)) } setBusy(false) }
  const submit = (e: FormEvent) => { e.preventDefault(); void run(async () => { await backend.signIn(email, password); localStorage.setItem('email', email.trim()) }) }
  return (
    <main className="flex min-h-dvh items-center justify-center bg-panel p-4">
      <form onSubmit={submit} className="flex w-full max-w-80 flex-col gap-4">
        <div className="flex flex-col items-center gap-3 pb-2"><img src={logo} alt="" className="size-24 rounded-full" /><h1 className="text-xl font-semibold">Quản trị Nguyên Bảo Bakery</h1></div>
        {denied ? <><p role="alert" className="text-destructive">{denied}</p><Button type="button" onClick={() => void backend.signOut()}>Dùng tài khoản khác</Button></> : <>
          <label className="flex flex-col gap-1 font-medium">Email<Input type="email" autoComplete="username" required autoFocus={!email} value={email} onChange={e => setEmail(e.target.value)} className="h-9 bg-background font-normal dark:bg-input" /></label>
          <label className="flex flex-col gap-1 font-medium">Mật khẩu<Input type="password" autoComplete="current-password" required autoFocus={!!email} value={password} onChange={e => setPassword(e.target.value)} className="h-9 bg-background font-normal dark:bg-input" /></label>
          {note && <p role="alert" className="text-destructive">{note}</p>}
          <Button type="submit" disabled={busy} className="h-9">{busy ? 'Đang vào…' : 'Đăng nhập'}</Button>
          <Button type="button" variant="ghost" disabled={busy} onClick={() => email.trim() ? void run(() => backend.resetPassword(email), 'Đã gửi thư đặt lại mật khẩu, kiểm tra hộp thư nhé.') : setNote('Nhập email trước rồi bấm lại.')}>Quên mật khẩu</Button>
          <section className="border-t pt-4"><h2 className="font-medium">Dùng thử bằng tài khoản có sẵn</h2>
            <div className="mt-2 flex flex-col gap-2">{[['quan-tri', 'Quản trị', 'Chủ tiệm Nguyên Bảo, làm được mọi việc'], ['nhan-vien', 'Nhân viên', 'Xử lý đơn và trả lời khách, không hoàn tiền, không sửa món']].map(([id, role, note]) =>
              <a key={id} href={'?demo=' + id} className="rounded-md bg-selected px-3 py-2 hover:bg-accent"><span className="block font-medium">{role}</span><span className="block text-xs text-muted-foreground">{note}</span></a>)}</div>
            <p className="mt-2 text-xs text-muted-foreground">Vào thẳng, không cần mật khẩu. Khách Chi Lan nhắn qua lại được với app, các đơn khác là dữ liệu mẫu.</p></section>
        </>}
      </form>
    </main>
  )
}
