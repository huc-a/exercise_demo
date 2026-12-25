import { http } from '@/services/http'
import type { Address, CreateOrderPayload, Order, UserCoupon } from '@/types'

/** 创建订单：带 Idempotency-Key，重复提交由后端去重 */
export function createOrder(payload: CreateOrderPayload, idempotencyKey: string): Promise<Order> {
  return http.post<Order>('/api/orders', payload, {
    headers: { 'Idempotency-Key': idempotencyKey }
  })
}

// 后端字段存在别名/类型差异（isDefault 可能是 1/0、券面额可能是 discountAmount），
// 在服务层归一成 @/types 的结构，页面只认归一后的字段。
function toText(value: unknown): string {
  return typeof value === 'string' ? value : value == null ? '' : String(value)
}

function toNumber(value: unknown): number {
  const num = typeof value === 'number' ? value : Number(value)
  return Number.isFinite(num) ? num : 0
}

interface RawAddress {
  id?: unknown
  receiverName?: unknown
  receiverPhone?: unknown
  province?: unknown
  city?: unknown
  district?: unknown
  detail?: unknown
  isDefault?: unknown
}

/** 我的地址簿 */
export async function fetchAddresses(): Promise<Address[]> {
  const raw = await http.get<RawAddress[]>('/api/users/addresses')
  if (!Array.isArray(raw)) return []
  return raw
    .map((item) => ({
      id: toNumber(item.id),
      receiverName: toText(item.receiverName),
      receiverPhone: toText(item.receiverPhone),
      province: toText(item.province),
      city: toText(item.city),
      district: toText(item.district),
      detail: toText(item.detail),
      isDefault: item.isDefault === true || item.isDefault === 1 || item.isDefault === '1'
    }))
    .filter((item) => item.id > 0)
}

interface RawUserCoupon {
  id?: unknown
  couponId?: unknown
  name?: unknown
  title?: unknown
  amount?: unknown
  discountAmount?: unknown
  threshold?: unknown
  minAmount?: unknown
  status?: unknown
  expireTime?: unknown
}

/** 我的未使用优惠券（服务端按 status 过滤，本地再兜底过滤一次） */
export async function fetchMyCoupons(): Promise<UserCoupon[]> {
  const raw = await http.get<RawUserCoupon[]>('/api/coupons/mine', {
    params: { status: 'UNUSED' }
  })
  if (!Array.isArray(raw)) return []
  return raw
    .map((item) => ({
      id: toNumber(item.id),
      couponId: toNumber(item.couponId),
      name: toText(item.name) || toText(item.title) || '优惠券',
      amount: toNumber(item.amount ?? item.discountAmount),
      threshold: toNumber(item.threshold ?? item.minAmount),
      status: toText(item.status) || 'UNUSED',
      expireTime: typeof item.expireTime === 'string' ? item.expireTime : null
    }))
    .filter((item) => item.id > 0 && item.status === 'UNUSED')
}
