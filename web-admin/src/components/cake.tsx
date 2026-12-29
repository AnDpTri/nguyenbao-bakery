import { useState } from 'react'
import { cn } from 'cn'
import { Dialog, DialogContent, DialogDescription, DialogTitle } from '@/components/ui/dialog'
import { summary } from '@shared/flow.ts'
import { photoUrl } from '@/lib/shop-photos'
import { useStore } from '@/lib/store'
import type { Line, Order, Product } from '@shared/types.ts'

const files = import.meta.glob<string>('../assets/cakes/*.webp', { eager: true, import: 'default' })
const built = (key: string) => key.startsWith('shop_') ? photoUrl(key.slice(5)) : files[`../assets/cakes/${key}.webp`] ?? files['../assets/cakes/bow.webp']
/** Ảnh có sẵn chọn được cho món, giống danh sách trong app */
export const BUILT_IN = ['bow', 'mango', 'bento', 'twenty', 'couple', 'burger', 'pizza', 'floss', 'brioche']

/** Ảnh món: ưu tiên ảnh tiệm tải lên, không có hoặc hỏng thì dùng ảnh có sẵn. */
export const CakeImage = ({ p, className }: { p: Pick<Product, 'imageKey' | 'imageUrl'>; className?: string }) =>
  <img src={/^(https:\/\/|data:image\/)/.test(p.imageUrl) ? p.imageUrl : built(p.imageKey)} onError={e => { e.currentTarget.onerror = null; e.currentTarget.src = built(p.imageKey) }} alt="" loading="lazy" className={className} />

type Pic = Pick<Product, 'imageKey' | 'imageUrl'>
/** Ảnh của một món trong đơn: lấy ảnh món đang có trong thực đơn, món đã gỡ thì dùng ảnh lưu theo đơn. */
export const linePic = (o: Order, l: Line, menu: Product[] | null): Pic => menu?.find(p => p.id === l.productId) ?? { imageKey: o.imageKey, imageUrl: '' }
/** Ảnh đại diện của đơn: ảnh mẫu khách gửi là quan trọng nhất, rồi tới món đầu tiên. */
export const orderPic = (o: Order, menu: Product[] | null): Pic => o.custom?.referenceImageUrl ? { imageKey: o.imageKey, imageUrl: o.custom.referenceImageUrl } : o.lines[0] ? linePic(o, o.lines[0], menu) : { imageKey: o.imageKey, imageUrl: '' }

/** Ảnh nhỏ trong danh sách; đơn nhiều món thì ghi thêm số món còn lại. */
export function OrderPic({ o, className }: { o: Order; className?: string }) {
  const { products } = useStore(), more = o.custom ? 0 : o.lines.length - 1
  return <span className={cn('relative block shrink-0', className)} title={summary(o)}><CakeImage p={orderPic(o, products)} className="size-full rounded-md object-cover" />{more > 0 && <span className="absolute -right-1 -bottom-1 rounded-sm bg-foreground px-1 text-xs font-medium text-background">+{more}</span>}</span>
}

/** Ảnh bấm vào thì xem to */
export function ZoomPic({ p, name, note, className }: { p: Pic; name: string; note?: string; className?: string }) {
  const [open, setOpen] = useState(false)
  return <>
    <button type="button" onClick={() => setOpen(true)} aria-label={`Xem to ảnh ${name}`} className={cn('block shrink-0 cursor-zoom-in rounded-md', className)}><CakeImage p={p} className="size-full rounded-md object-cover" /></button>
    {open && <Dialog open onOpenChange={setOpen}><DialogContent className="gap-3 p-4 sm:max-w-xl"><DialogTitle className="pr-10">{name}</DialogTitle><DialogDescription className={note ? '' : 'sr-only'}>{note || 'Ảnh bánh'}</DialogDescription><CakeImage p={p} className="max-h-[70dvh] w-full rounded-md object-contain" /></DialogContent></Dialog>}
  </>
}

/** Nén ảnh trong máy thành JPEG nhỏ để lưu thẳng vào Firestore, khỏi cần Cloud Storage trả tiền. App đọc được kiểu này. */
export async function shrink(file: File, max = 110_000): Promise<string> {
  const bmp = await createImageBitmap(file).catch(() => { throw new Error('Không đọc được ảnh này. Thử ảnh JPG hoặc PNG.') })
  const k = Math.min(1, 900 / Math.max(bmp.width, bmp.height)), c = document.createElement('canvas')
  c.width = Math.round(bmp.width * k); c.height = Math.round(bmp.height * k)
  const g = c.getContext('2d')!; g.fillStyle = '#fff'; g.fillRect(0, 0, c.width, c.height); g.drawImage(bmp, 0, 0, c.width, c.height)
  for (let q = 0.85; ; q -= 0.12) { const s = c.toDataURL('image/jpeg', q); if (s.length * 0.75 <= max || q < 0.25) return s }
}
