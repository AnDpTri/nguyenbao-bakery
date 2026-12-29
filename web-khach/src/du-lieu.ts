/*
 * Nội dung trang chủ, ba kiểu cùng dùng. Câu trong `viet` chép đúng chữ trên bánh trong ảnh, không sửa, không thêm.
 * Bước sau thực đơn và cài đặt tiệm đọc từ Firestore.
 */
import type { CakeId } from '@bo3d/canh.ts'

export type Dip = 'sinh-nhat' | 'thoi-noi' | 'mung-tho' | 'ky-niem' | 'co-va-me' | 'khai-truong' | 'noel'
export const DIP: [Dip, string][] = [['sinh-nhat', 'Sinh nhật'], ['thoi-noi', 'Thôi nôi'], ['mung-tho', 'Mừng thọ'], ['ky-niem', 'Kỷ niệm'],
  ['co-va-me', '20/10, 20/11'], ['khai-truong', 'Khai trương'], ['noel', 'Noel']]
export const tenDip = (d: Dip) => DIP.find(x => x[0] === d)![1]

/** Bánh tiệm đã làm, ảnh từ trang Facebook của tiệm. `co`: cỡ ảnh gốc sau khi cắt. */
export type Anh = { so: string; dip: Dip; ten: string; viet?: string; co: [number, number] }
export const ANH: Anh[] = [
  { so: '32', dip: 'sinh-nhat', ten: 'Bánh vòng nhân vật nhiều màu', viet: 'Chúc mừng sinh nhật 5 con nhái bén', co: [720, 710] },
  { so: '19', dip: 'sinh-nhat', ten: 'Bánh trái cây nơ dây', viet: 'Chúc mừng sinh nhật Cáo', co: [960, 759] },
  { so: '31', dip: 'sinh-nhat', ten: 'Bánh mèo xanh vẽ nét', viet: 'U là trời... Sinh nhật nữa hả!', co: [684, 662] },
  { so: '39', dip: 'sinh-nhat', ten: 'Bánh mặt heo hồng', viet: 'Hép pi boy đây các anh zai', co: [634, 614] },
  { so: '21', dip: 'sinh-nhat', ten: 'Bánh nhóm thú vẽ nét', viet: 'Chúc mừng sinh nhật Anh Công', co: [670, 576] },
  { so: '26', dip: 'sinh-nhat', ten: 'Bánh tạo hình lông cam', viet: 'Chúc mừng sinh nhật cục cưng của chị', co: [828, 521] },
  { so: '27', dip: 'sinh-nhat', ten: 'Bánh kỳ lân ngủ', co: [828, 546] },
  { so: '29', dip: 'thoi-noi', ten: 'Bánh bò xanh tạo hình', co: [590, 538] },
  { so: '23', dip: 'ky-niem', ten: 'Bánh cặp đôi tim đỏ', viet: 'Kỉ niệm 10 năm yêu nhau', co: [932, 787] },
  { so: '38', dip: 'co-va-me', ten: 'Bánh hoa hồng cam và bướm', viet: 'Con chúc cô 20.11 vui vẻ', co: [720, 692] },
  { so: '41', dip: 'co-va-me', ten: 'Bánh hai tầng ren hồng', co: [720, 710] },
  { so: '44', dip: 'co-va-me', ten: 'Bánh ren vương miện', viet: 'Chúc các bạn nữ 20.10 vui vẻ', co: [677, 711] },
  { so: '43', dip: 'co-va-me', ten: 'Bánh tim vòng hoa màu', viet: "Happy women's day", co: [720, 610] },
  { so: '42', dip: 'co-va-me', ten: 'Bánh mặt gấu nâu', co: [677, 672] },
  { so: '36', dip: 'khai-truong', ten: 'Bánh mèo thần tài', viet: 'Khai trương Hồng Phát', co: [677, 653] },
  { so: '35', dip: 'khai-truong', ten: 'Bánh túi lộc thỏi vàng', viet: 'Mừng khai trương Hồng Phát', co: [677, 672] },
  { so: '37', dip: 'noel', ten: 'Bánh làng Giáng sinh', viet: 'Merry Christmas 2022', co: [720, 710] },
]
/** Những câu hay nhất trên bánh thật. */
export const CAU = ['32', '31', '23', '38'].map(so => ANH.find(a => a.so === so)!)

/** Bánh xoay được. Chưa rõ có phải tiệm làm không nên luôn ghi là mẫu tham khảo. */
export type Mau = { id: CakeId; ten: string; ngan: string; chiTiet: { o: string; dien: string; ke: string }[] }
export const MAU: Mau[] = [
  { id: 'bow', ten: 'Bánh kem nơ hồng', ngan: 'Nơ hồng', chiTiet: [
    { o: 'Nơ', dien: 'Bắt bằng kem hồng', ke: 'Từng vòng nơ là một đường kem, ăn được cả.' },
    { o: 'Viền', dien: 'Múi kem quanh mặt bánh', ke: 'Các múi kem xếp sát nhau, giữ khoảng giữa cho cây nến.' },
    { o: 'Nến', dien: 'Một cây ở giữa', ke: 'Một cây thôi, đủ để nhắm mắt ước.' }] },
  { id: 'bento', ten: 'Bánh bento nơ hồng', ngan: 'Bento', chiTiet: [
    { o: 'Hộp', dien: 'Nắp mở, cầm một tay', ke: '' }, { o: 'Nơ', dien: 'Bốn nơ ruy băng', ke: '' }, { o: 'Chữ', dien: 'happy birthday', ke: '' }] },
  { id: 'mango', ten: 'Bánh kem xoài nho xanh', ngan: 'Xoài nho', chiTiet: [
    { o: 'Mặt', dien: 'Sốt vàng chảy xuống thân', ke: '' }, { o: 'Trái cây', dien: 'Xoài, nho xanh', ke: '' }, { o: 'Thêm', dien: 'Bánh quy xoắn', ke: '' }] },
]

export const MON: [string, string, number][] = [['pizza', 'Pizza mini xúc xích', 25_000], ['burger', 'Bánh burger vừng', 25_000], ['floss', 'Bánh mì ruốc hành', 30_000], ['brioche', 'Bánh mì hoa cúc', 45_000]]
export const vnd = (n: number) => n.toLocaleString('vi-VN') + 'đ'

export const TIEM = { ten: 'Nguyên Bảo Bakery', dt: '0981273882', dtDep: '0981 273 882', diaChi: '136 đường Z115, phường Tân Thịnh, TP Thái Nguyên', gio: '6:00 đến 21:00 mỗi ngày' }

export const LOI = {
  mo: 'Hôm nay nhà mình mừng ai?',
  moPhu: 'Bạn kể tiệm nghe dịp gì, muốn viết gì lên bánh. Tiệm làm chiếc bánh cho đúng người đó.',
  dip: 'Bánh tiệm đã làm', dipPhu: 'Chọn dịp để xem những chiếc đã ra lò.',
  cau: 'Bạn đọc, tiệm viết', cauPhu: 'Chữ trên bánh viết tay, mỗi chiếc một câu. Đây là chữ thật trên bánh khách đã đặt.',
  phieu: 'Nhắn tiệm, bắt đầu từ ba điều này', phieuPhu: 'Lấy chiếc bánh kỷ niệm ở trên làm ví dụ.',
  xoay: 'Xoay một vòng xem thử', xoayPhu: 'Chạm vào bánh rồi kéo ngang.',
  mon: 'Bánh mì, bánh mặn', monPhu: 'Có giá sẵn, không cần trao đổi trước. Ghé tiệm hoặc gọi để đặt.',
  tiem: 'Tiệm ở Thái Nguyên',
}
