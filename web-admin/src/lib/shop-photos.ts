/*
 * Ảnh bánh từ trang Facebook của tiệm, cùng danh sách với ShopCakeGallery.kt trong app, đặt ở Hosting /mau-banh/.
 * Địa chỉ phải cố định vì được lưu vào món trong Firestore: đừng đổi tên hay xoá file đã đưa lên.
 * Không có ảnh 22 và 28: trên bánh ghi tên kèm ngày sinh của trẻ em, không để ở trang công khai.
 */
import type { Product } from '../../../web-shared/types.ts'

export const photoUrl = (n: string) => `https://nguyenbao-bakery.web.app/mau-banh/${n}.jpg`

/** Bánh tiệm đã làm: [số ảnh, tên, mô tả theo ảnh]. Khớp với SeedData.shopCakes trong app. */
export const MADE_HERE: [string, string, string][] = [
  ['18', 'Bánh Người Nhện xanh biển', 'Bánh kem xanh biển cắm hình Người Nhện và thành phố, bên dưới có xe đua, mèo máy và chữ Happy Birthday.'],
  ['19', 'Bánh trái cây nơ dây', 'Mặt bánh phủ bột ca cao, viền dâu tươi cắt miếng quanh rìa, thân kem mộc buộc nơ dây thừng.'],
  ['20', 'Bánh cầu vồng bé gái', 'Bánh cao nhiều tầng hồng phấn, cắm hình bé gái, bóng tròn và cầu vồng, hợp tiệc sinh nhật của bé.'],
  ['21', 'Bánh nhóm thú vẽ nét', 'Nền kem trắng vẽ nét đen một nhóm bạn thú đang cười, má hồng nhỏ xinh. Viết lời chúc trên đế.'],
  ['23', 'Bánh cặp đôi tim đỏ', 'Vẽ nét đôi cô dâu chú rể bên trái tim đỏ, cắm chữ Happy Birthday bạc. Hợp dịp kỷ niệm của hai người.'],
  ['26', 'Bánh mèo cam tạo hình', 'Bánh tạo hình chú mèo cam nằm, lông xù bằng kem bắt từng sợi, mắt tròn má hồng.'],
  ['27', 'Bánh kỳ lân ngủ', 'Bánh tạo hình kỳ lân trắng đang ngủ, lông kem xù, mõm hồng và chiếc sừng nâu nhỏ.'],
  ['29', 'Bánh bò xanh tạo hình', 'Chú bò xanh ngồi bụng kem, mắt to long lanh, lông kem bắt từng sợi. Hợp tuổi Sửu và các bé.'],
  ['30', 'Bánh cầu vồng chữ Love', 'Bánh hồng điểm dâu tươi, cắm mèo nơ, gấu ôm tim, cầu vồng và chữ Love đỏ.'],
  ['31', 'Bánh mèo xanh vẽ nét', 'Nền xanh nhạt vẽ chú mèo mặt tỉnh bơ, điểm tim đỏ quanh viền, chừa chỗ viết lời chúc vui.'],
  ['32', 'Bánh vòng nhân vật nhiều màu', 'Vòng các nhân vật mắt tròn đủ màu xếp quanh mặt bánh, hợp tặng cả nhóm bạn.'],
  ['33', 'Bánh bó hoa hồng phấn', 'Bánh kem như một bó hoa: mặt hoa hồng phấn, bọc lưới trắng và nơ mảnh quanh thân.'],
  ['35', 'Bánh túi lộc thỏi vàng', 'Túi lộc đỏ đầy tiền vàng, có thần tài và nơ vàng. Hợp khai trương, năm mới.'],
  ['36', 'Bánh mèo thần tài', 'Mèo thần tài ngồi giữa thỏi vàng, quạt đỏ và câu đối, thân kem đỏ chảy. Hợp khai trương.'],
  ['37', 'Bánh làng Giáng sinh', 'Bánh chữ nhật lớn dựng cả làng Noel: ông già Noel, cây thông, người tuyết và hộp quà.'],
  ['38', 'Bánh hoa hồng cam và bướm', 'Hoa hồng cam bắt kem nở trên mặt bánh trắng, điểm bướm vàng, chừa giữa để viết lời chúc.'],
  ['39', 'Bánh mặt heo hồng', 'Mặt chú heo hồng tai nhọn, mũi tròn, vẽ nét gọn trên nền kem mịn.'],
  ['40', 'Bánh hồng viền hoa nhỏ', 'Bánh hồng phấn viền hoa nhỏ li ti quanh mặt và chân, nhẹ nhàng, hợp tặng cô và mẹ.'],
  ['41', 'Bánh hai tầng ren hồng', 'Hai tầng hồng phấn, ren kem rủ từng nhịp, điểm ngọc trai và nơ trắng.'],
  ['42', 'Bánh mặt gấu nâu', 'Mặt chú gấu nâu há miệng cười, tai tròn nổi, vẽ nét trên nền kem nâu mịn.'],
  ['43', 'Bánh tim vòng hoa màu', 'Vòng hoa kem xanh, cam, tím xếp thành hình tim trên nền trắng, chừa giữa để viết lời chúc.'],
  ['44', 'Bánh ren vương miện', 'Bánh hồng viền ren trắng cam, đặt vương miện ánh vàng ở giữa.'],
  ['45', 'Bánh lịch vuông hoa hồng', 'Bánh vuông vẽ tờ lịch, khoanh đúng ngày cần nhớ, hoa hồng kem lớn ở các góc và nơ ruy băng.'],
]

/** Món cho một ảnh, giá liên hệ nên bày được ngay. Mã cố định để bấm hai lần cũng không trùng. */
export const draftOf = ([n, name, description]: [string, string, string], categoryId: string, now: number): Product => ({ id: 'tiem-' + n, name, description, categoryId, price: 0, sized: true, unit: '', bestSeller: false, imageKey: 'shop_' + n, imageUrl: photoUrl(n),
  status: 'SELLING', ingredients: '', createdAt: now, sku: '', allergens: [], allergensChecked: false, storage: '', leadHours: 0, dailyLimit: 0, updatedAt: now })
