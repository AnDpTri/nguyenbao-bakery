/* C. Tươi sáng: vào là thấy ngay bánh thật tiệm đã làm, chọn dịp thì cả màn đổi theo. */
import './kieu-c.css'
import { useState } from 'react'
import { LOI, type Dip } from './du-lieu.ts'
import { AnhTheoDip, ChonDip, ChuTrenBanh, Khung, MonNgay, NutLienHe, PhieuViDu, XoayXem } from './phan.tsx'

export default function KieuC() {
  const [dip, chon] = useState<Dip>('sinh-nhat')
  return <Khung>
    <section className="c-mo" id="dip">
      <div className="c-dau"><h1>{LOI.mo}</h1><div><p>{LOI.moPhu}</p><NutLienHe /></div></div>
      <ChonDip dip={dip} chon={chon} />
      <AnhTheoDip key={dip} dip={dip} uuTien />
    </section>
    <XoayXem look="ngay" /><ChuTrenBanh /><PhieuViDu /><MonNgay />
  </Khung>
}
