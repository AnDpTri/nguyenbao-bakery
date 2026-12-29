/* A. Kem sáng: máy quay lại gần từng chi tiết, tờ phiếu bên cạnh được điền dần. */
import './kieu-a.css'
import { useEffect, useRef, useState } from 'react'
import { BOX, unit } from '@bo3d/canh.ts'
import { PATH_TALL, PATH_WIDE } from '@bo3d/viec.ts'
import { BanhXoay } from './banh-xoay.tsx'
import { PhimCuon } from './cuon.tsx'
import { LOI, MAU } from './du-lieu.ts'
import { useItChuyenDong, useNgang } from './may.ts'
import { ChonMau, ChuTrenBanh, Khung, MonNgay, NutLienHe, Phieu, PhieuViDu, TheoDip } from './phan.tsx'

export default function KieuA() {
  const ngang = useNgang(), it = useItChuyenDong(), vung = useRef<HTMLElement>(null), san = useRef<HTMLDivElement>(null)
  const [mau, chon] = useState(0), [buoc, setBuoc] = useState(0), [xoay, setXoay] = useState(false), [cho, setCho] = useState<React.CSSProperties>()
  const m = MAU[mau], phim = m.id === 'bow' && !it
  const bo = ngang ? { thu: 'bow/a-ngang', so: 48, rong: 1440, cao: 810 } : { thu: 'bow/a-doc', so: 40, rong: 720, cao: 1280 }
  const mo = (ngang ? PATH_WIDE : PATH_TALL)[0]

  useEffect(() => { document.documentElement.dataset.mau = m.id; return () => { delete document.documentElement.dataset.mau } }, [m.id])
  // Đặt khung xoay chồng khít lên chiếc bánh trong cảnh mở đầu
  useEffect(() => {
    const el = san.current!, tinh = () => {
      const w = el.clientWidth, h = el.clientHeight, s = Math.max(w / bo.rong, h / bo.cao), u = unit(bo.cao, mo) * s
      setCho({ width: BOX[0] * u, height: BOX[1] * u, left: w / 2 + mo.shift[0] * bo.rong * s, top: h / 2 - mo.shift[1] * bo.cao * s })
    }
    tinh(); const ro = new ResizeObserver(tinh); ro.observe(el); return () => ro.disconnect()
  }, [bo.thu])

  const oDau = buoc === 0 || !phim
  return <Khung>
    <section className="a-mo" ref={vung} data-phim={phim} data-buoc={phim ? buoc : 0}>
      <div className="a-san" ref={san}>
        {phim && <div className="a-phim" data-an={xoay}><PhimCuon bo={bo} vung={vung} bat={!xoay} alt={m.ten} onT={t => setBuoc(Math.min(3, Math.round(t * 3)))} /></div>}
        {cho && (oDau || xoay) && <BanhXoay key={m.id} className={'a-xoay' + (phim && !xoay ? ' a-xoay-an' : '')} cake={m.id} look="ngay" ten={m.ten} uuTien={!phim} style={cho} onMo={setXoay} />}
        <div className="a-chu">
          <div className="a-tieu" aria-hidden={!oDau} inert={!oDau}><h1>{LOI.mo}</h1><p>{LOI.moPhu}</p><div className="a-nut"><NutLienHe /><a href="#dip">Xem bánh theo dịp</a></div></div>
          {phim && <div className="a-phieu" aria-hidden={oDau} inert={oDau}>
            <Phieu ten={m.ten} dong={m.chiTiet.map((c, i) => ({ o: c.o, dien: c.dien, hien: buoc > i }))} />
            <p className="a-ke">{m.chiTiet[Math.max(0, buoc - 1)].ke}</p>
          </div>}
        </div>
        <div className="a-mau" data-an={!oDau} inert={!oDau}><ChonMau mau={mau} chon={i => { setXoay(false); setBuoc(0); chon(i) }} look="ngay" /><span className="nho">Mẫu tham khảo</span></div>
      </div>
    </section>
    {!phim && <section className="phan a-tinh"><Phieu ten={m.ten} dong={m.chiTiet.map(c => ({ o: c.o, dien: c.dien }))} /></section>}
    <TheoDip /><ChuTrenBanh /><PhieuViDu /><MonNgay />
  </Khung>
}
