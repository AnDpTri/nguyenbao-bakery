import type { CONTACT, FILTER, LOG } from './flow.ts'

export type Status = 'WAITING' | 'QUOTED' | 'AWAITING_DEPOSIT' | 'CONFIRMED' | 'IN_PROGRESS' | 'READY' | 'DELIVERING' | 'DONE' | 'CANCELLED'
export type Side = 'shop' | 'customer'
export type Method = 'TRANSFER' | 'CASH' | ''
export type LogType = keyof typeof LOG
export type Item = { label: string; amount: number }
export type Deal = { cake: string; cakeText: string; avoid: string }
export type LogEntry = { at: number; type: LogType; by: Side; uid: string; name: string; text: string; amount: number; method: Method; ref: string }
export type Line = { productId: string; name: string; option: string; quantity: number; unitPrice: number; cakeText: string }
export type Proposal = { no: number; deal: Deal; receiveAt: number; address: string; items: Item[]; subtotal: number; shippingFee: number; total: number; note: string }
export type Order = {
  id: string; userId: string; customerName: string; customerPhone: string; isCustom: boolean; lines: Line[]
  custom: Record<'size' | 'tiers' | 'base' | 'filling' | 'color' | 'cakeText' | 'budget' | 'referenceImageUrl' | 'aiImageUrl', string> | null
  status: Status; subtotal: number; shippingFee: number; discount: number; total: number; delivery: 'SHIP' | 'PICKUP'; address: string; payment: 'COD' | 'DEPOSIT'
  receiveAt: number; createdAt: number; completedAt: number; note: string; quoteNote: string; quoteItems: Item[]
  brief: { occasion: string; people: string; allergy: string; contact: keyof typeof CONTACT; story: string } | null
  imageKey: string; deal: Deal | null; talk: number; proposal: Proposal | null; quoteUntil: number; quoteNo: number
  received: number; refundDue: number; refunded: number; cancelReason: string; cancelledBy: string; log: LogEntry[]
}
/** Không ghi side thì là người của tiệm, để trang quản trị gọi như trước. Phía khách dùng customer() trong flow.ts. */
export type Actor = { uid: string; name: string; isAdmin: boolean; side?: Side }
/** Thao tác của khách, cùng tên với OrderAction trong app */
export type CustomerAction =
  /** quoteNo, no: đúng lần gửi phiếu khách đang xem, để không chốt nhầm giá vừa bị đổi */
  | { do: 'AcceptQuote'; quoteNo: number }
  | { do: 'AcceptChange'; no: number }
  | { do: 'ConfirmTalk' | 'ConfirmReceived' | 'ConfirmRefund' }
  | { do: 'RejectChange' | 'DeclineQuote' | 'CustomerCancel' | 'RequestCancel'; reason: string }
  | { do: 'AskQuoteChange' | 'ReportIssue'; text: string }
  | { do: 'ReportTransfer'; amount: number; ref: string }
/** Thao tác của cả hai phía, cùng tên với OrderAction trong app */
export type Action = CustomerAction
  | { do: 'Confirm' | 'WithdrawChange' | 'Advance' }
  | { do: 'SendQuote'; items: Item[]; shippingFee: number; note: string; validUntil: number; deal: Deal | null; receiveAt: number; address: string }
  | { do: 'RecordMoney'; amount: number; method: Method; ref: string; note: string }
  | { do: 'TransferNotFound'; note: string }
  | { do: 'FixMoney'; amount: number; reason: string }
  | { do: 'Refund'; amount: number; method: Method; ref: string }
  | { do: 'DeliveryFailed'; reason: string }
  | { do: 'ShopCancel'; reason: string; refund: number }
  | { do: 'ResolveIssue'; text: string; refund: number }
  | { do: 'Message'; text: string }
  | { do: 'NoteTalk'; channel: string; text: string }
/** Hộp thoại của từng việc, cùng tên với Ask trong app */
export type Ask = 'RESOLVE' | 'SHOP_CANCEL' | 'REFUND' | 'MONEY' | 'CONFIRM' | 'QUOTE' | 'HELP' | 'TALK' | 'FINISH' | 'WITHDRAW' | 'NOT_FOUND' | 'KEEP' | 'DELIVERY_FAILED' | 'FIX'
export type Filter = keyof typeof FILTER
export type Contact = { uid: string; name: string; phone: string; open: boolean; aiPart: string; messages: { at: number; side: Side; uid: string; name: string; text: string; invite: boolean; product: string; order: string }[] }
export type Waiting = { key: string; uid: string; orderId: string; name: string; text: string; since: number }
export type ProductStatus = 'DRAFT' | 'SELLING' | 'SOLD_OUT' | 'STOPPED'
export type Product = { id: string; name: string; categoryId: string; price: number; sized: boolean; unit: string; description: string; bestSeller: boolean; imageKey: string; imageUrl: string; status: ProductStatus
  ingredients: string; createdAt: number; sku: string; allergens: string[]; allergensChecked: boolean; storage: string; leadHours: number; dailyLimit: number; updatedAt: number }
export type ProductChange = { at: number; by: string; field: string; from: string; to: string; reason: string }
/** Phần chỉ quản trị thấy, lưu tách khỏi thực đơn công khai */
export type ProductPrivate = { cost: number; note: string; history: ProductChange[] }
export type Category = { id: string; label: string; order: number; hidden: boolean; description: string; imageKey: string }
export type ShopSettings = { phone: string; address: string; shippingFee: number; freeShipFrom: number; openHours: string; bankBin: string; bankName: string; bankAccount: string; bankOwner: string; acceptingOrders: boolean; notice: string; legalName: string; ownerName: string; businessNo: string; foodCert: string; email: string }
export type VoucherKind = 'PERCENT' | 'AMOUNT' | 'FREESHIP'
export type Campaign = { code: string; title: string; detail: string; kind: VoucherKind; value: number; maxOff: number; minOrder: number; expiresAt: number; active: boolean }
export type Role = 'CUSTOMER' | 'STAFF' | 'ADMIN'
export type Customer = { uid: string; name: string; email: string; phone: string; role: Role; isGuest: boolean; blocked: boolean; createdAt: number; remindOk: boolean }
export type Review = { orderId: string; userId: string; name: string; stars: number; comment: string; productIds: string[]; createdAt: number; hidden: boolean }
export type Row = { at: number; order: Order; type: LogType; amount: number; method: Method; ref: string; by: string; note: string }
export type Doc = Record<string, unknown>
