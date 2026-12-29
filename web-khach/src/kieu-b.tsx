/* B. Đêm Noel đỏ ấm: phòng tối, đèn lên dần theo tay cuộn, chiếc bánh hiện ra. */
import './kieu-b.css'
import { useRef, useState } from 'react'
import { BOX } from '@bo3d/canh.ts'
import { BanhXoay } from './banh-xoay.tsx'
import { PhimCuon } from './cuon.tsx'
import { LOI, MAU } from './du-lieu.ts'
import { useItChuyenDong } from './may.ts'
import { ChonMau, ChuTrenBanh, Khung, MonNgay, NutLienHe, PhieuViDu, TheoDip } from './phan.tsx'

const BO = { thu: 'bow/b-den', so: 30, rong: BOX[0] * 240, cao: BOX[1] * 240 }
export default function KieuB() {
  const vung = useRef<HTMLElement>(null), it = useItChuyenDong(), [mau, chon] = useState(0), [sang, setSang] = useState(false), [xoay, setXoay] = useState(false)
  const m = MAU[mau], phim = m.id === 'bow' && !it, xem = sang || !phim
  return <Khung>
    <section className="b-mo" ref={vung} data-phim={phim} data-sang={xem}>
      <div className="b-san">
        <h1>{LOI.mo}</h1>
        <div className="b-banh">
          {phim && <div className="b-phim" data-an={xoay}><PhimCuon bo={BO} vung={vung} bat={!xoay} alt={m.ten} onT={t => setSang(t > .9)} /></div>}
          {(xem || xoay) && <BanhXoay key={m.id} className={phim && !xoay ? 'b-xoay-an' : ''} cake={m.id} look="dem" ten={m.ten} uuTien={!phim} onMo={setXoay} />}
        </div>
        <div className="b-duoi">
          <div className="b-loi" aria-hidden={xem && phim} inert={xem && phim}><p>{LOI.moPhu}</p><div className="b-nut"><NutLienHe /><a href="#dip">Xem bánh theo dịp</a></div></div>
          <dl className="b-chi" aria-hidden={!xem} inert={!xem}>{m.chiTiet.map(c => <div key={c.o}><dt>{c.o}</dt><dd>{c.dien}</dd></div>)}</dl>
        </div>
      </div>
    </section>
    <div className="b-mau"><ChonMau mau={mau} chon={i => { setXoay(false); chon(i) }} look="dem" /><span className="nho">Mẫu tham khảo</span></div>
    <ChuTrenBanh /><TheoDip /><PhieuViDu /><MonNgay />
  </Khung>
}
