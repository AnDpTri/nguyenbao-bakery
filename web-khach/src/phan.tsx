/* Các phần dùng chung của ba trang chủ. Kiểu khác nhau ở cách dàn và thứ tự, không ở nội dung. */
import { useRef, useState, type ReactNode } from 'react'
import type { LookId } from '@bo3d/canh.ts'
import { BanhXoay } from './banh-xoay.tsx'
import { ANH, CAU, DIP, LOI, MAU, MON, TIEM, tenDip, vnd, type Anh, type Dip } from './du-lieu.ts'
import { Icon } from './icon.tsx'

let moHop: () => void = () => {}
/** Nút chính duy nhất của trang. */
export const NutLienHe = ({ className = '' }: { className?: string }) => <button className={'nut ' + className} onClick={() => moHop()}>Liên hệ</button>

/** Khung nhắn tin làm ở việc 2, bản xem thử này chỉ đưa số điện thoại thật của tiệm. */
function HopLienHe() {
  const d = useRef<HTMLDialogElement>(null); moHop = () => d.current?.showModal()
  return <dialog ref={d} className="hop" aria-labelledby="hop-ten" onClick={e => { if (e.target === d.current) d.current.close() }}>
    <div className="hop-trong">
      <h2 id="hop-ten">Gọi tiệm nhé</h2>
      <p>Bạn nói dịp gì, muốn viết gì lên bánh và lấy bánh lúc nào.</p>
      <a className="nut" href={'tel:' + TIEM.dt}><Icon ten="goi" /> {TIEM.dtDep}</a>
      <p className="nho">Bản xem thử: khung nhắn tin với tiệm sẽ nằm ở đây.</p>
      <button className="nut-chu" onClick={() => d.current?.close()}>Đóng</button>
    </div>
  </dialog>
}

export function Khung({ children }: { children: ReactNode }) {
  return <>
    <a className="bo-qua" href="#noi-dung">Tới nội dung</a>
    <header className="dau">
      <a className="dau-logo" href={location.search || '/'}><img src="/logo.webp" width="48" height="48" alt="" /><span>{TIEM.ten}</span></a>
      <nav aria-label="Các phần của trang"><a href="#dip">Bánh theo dịp</a><a href="#mon">Bánh mì, bánh mặn</a><a href="#tiem">Địa chỉ</a></nav>
      <a className="dau-goi" href={'tel:' + TIEM.dt}><Icon ten="goi" /><span>{TIEM.dtDep}</span></a>
    </header>
    <main id="noi-dung">{children}</main>
    <footer className="chan" id="tiem">
      <div>
        <h2>{LOI.tiem}</h2>
        <p>{TIEM.diaChi}<br />Mở cửa {TIEM.gio}</p>
        <p><a href={'tel:' + TIEM.dt}>{TIEM.dtDep}</a></p>
      </div>
      <img src="/logo.webp" width="160" height="160" alt={'Logo ' + TIEM.ten} loading="lazy" />
      <p className="nho"><a href="https://nguyenbao-bakery.web.app/privacy.html">Quyền riêng tư</a></p>
    </footer>
    <div className="day"><NutLienHe /></div>
    <HopLienHe />
  </>
}

export const Hinh = ({ a, sizes, uuTien }: { a: Anh; sizes: string; uuTien?: boolean }) =>
  <img src={`/anh/${a.so}-720.webp`} srcSet={`/anh/${a.so}-360.webp 360w, /anh/${a.so}-720.webp ${Math.min(720, a.co[0])}w`} sizes={sizes} width={a.co[0]} height={a.co[1]}
    alt={a.ten + (a.viet ? `, trên bánh viết: ${a.viet}` : '')} loading={uuTien ? 'eager' : 'lazy'} fetchPriority={uuTien ? 'high' : 'auto'} />

export function ChonDip({ dip, chon }: { dip: Dip; chon: (d: Dip) => void }) {
  return <div className="chon-dip" role="group" aria-label="Chọn dịp">{DIP.map(([id, ten]) => <button key={id} aria-pressed={id === dip} onClick={() => chon(id)}>{ten}</button>)}</div>
}

/** Ảnh của một dịp. Dịp chưa có ảnh thì nói thẳng, không lấp bằng ảnh dịp khác. */
export function AnhTheoDip({ dip, uuTien }: { dip: Dip; uuTien?: boolean }) {
  const ds = ANH.filter(a => a.dip === dip)
  if (!ds.length) return <div className="trong"><p className="trong-to">Tiệm chưa có ảnh bánh {tenDip(dip).toLowerCase()} để đưa lên đây.</p><p>Bạn kể về người được mừng, tiệm cùng bạn chọn mẫu. <button className="nut-chu" onClick={() => moHop()}>Liên hệ</button></p></div>
  return <ul className="luoi" data-so={Math.min(ds.length, 7)}>
    {ds.map((a, i) => <li key={a.so}><figure><Hinh a={a} uuTien={uuTien && i === 0} sizes={i === 0 ? '(min-width: 900px) 48vw, 100vw' : '(min-width: 900px) 25vw, 50vw'} />
      <figcaption>{a.viet ? <q>{a.viet}</q> : a.ten}</figcaption></figure></li>)}
  </ul>
}

export function TheoDip() {
  const [dip, chon] = useState<Dip>('sinh-nhat')
  return <section className="phan" id="dip"><div className="phan-dau"><h2>{LOI.dip}</h2><p>{LOI.dipPhu}</p></div><ChonDip dip={dip} chon={chon} /><AnhTheoDip dip={dip} /></section>
}

/** Chữ thật trên bánh thật: thứ không tiệm nào khác chép được. */
export const ChuTrenBanh = () => <section className="phan cau" id="chu">
  <div className="phan-dau"><h2>{LOI.cau}</h2><p>{LOI.cauPhu}</p></div>
  <ol>{CAU.map(a => <li key={a.so}><Hinh a={a} sizes="(min-width: 900px) 20vw, 40vw" /><p><q>{a.viet}</q></p></li>)}</ol>
</section>

/** Tờ phiếu đặt bánh. Chỉ hiện dòng đã có thật. */
export function Phieu({ ten, dong, children, className = '' }: { ten: string; dong: { o: string; dien: ReactNode; hien?: boolean }[]; children?: ReactNode; className?: string }) {
  return <div className={'phieu ' + className}>
    <p className="phieu-ten"><b>Phiếu đặt bánh</b><span>{ten}</span></p>
    <dl>{dong.map(d => <div key={d.o} data-hien={d.hien ?? true}><dt>{d.o}</dt><dd>{d.dien}</dd></div>)}</dl>
    {children}
  </div>
}

export function PhieuViDu() {
  const a = ANH.find(x => x.so === '23')!
  return <section className="phan phieu-khu"><div>
    <h2>{LOI.phieu}</h2><p>{LOI.phieuPhu}</p>
    <Phieu ten={a.ten} dong={[{ o: 'Dịp gì', dien: 'Kỷ niệm 10 năm' }, { o: 'Viết gì lên bánh', dien: <q>{a.viet}</q> }, { o: 'Ngày giờ nhận', dien: 'Bạn hẹn với tiệm' }]}><NutLienHe /></Phieu>
  </div><Hinh a={a} sizes="(min-width: 900px) 50vw, 100vw" /></section>
}

export function ChonMau({ mau, chon, look }: { mau: number; chon: (i: number) => void; look: LookId }) {
  return <div className="chon-mau" role="group" aria-label="Chọn bánh để xem">{MAU.map((m, i) => <button key={m.id} aria-pressed={i === mau} onClick={() => chon(i)}>
    <img src={`/banh/${m.id}/nho-${look}.webp`} width="96" height="80" alt="" />{m.ngan}</button>)}</div>
}

export function XoayXem({ look }: { look: LookId }) {
  const [i, chon] = useState(0), m = MAU[i]
  return <section className="phan xoay-khu" id="xoay">
    <div className="phan-dau"><h2>{LOI.xoay}</h2><p>{LOI.xoayPhu}</p></div>
    <BanhXoay key={m.id} cake={m.id} look={look} ten={m.ten} />
    <div className="xoay-ke"><h3>{m.ten}</h3><p className="nho">Mẫu tham khảo</p><dl>{m.chiTiet.map(c => <div key={c.o}><dt>{c.o}</dt><dd>{c.dien}</dd></div>)}</dl><ChonMau mau={i} chon={chon} look={look} /></div>
  </section>
}

export const MonNgay = () => <section className="phan mon" id="mon">
  <div className="phan-dau"><h2>{LOI.mon}</h2><p>{LOI.monPhu}</p></div>
  <ul>{MON.map(([id, ten, gia]) => <li key={id}><img src={`/anh/${id}-360.webp`} width="360" height="360" alt="" loading="lazy" /><span>{ten}</span><b>{vnd(gia)}</b></li>)}</ul>
</section>
