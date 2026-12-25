import { http } from '@/services/http'
import type { Coupon, UserCoupon } from '@/types'

function asRecord(value: unknown): Record<string, unknown> {
  return typeof value === 'object' && value !== null
    ? (value as Record<string, unknown>)
    : {}
}

function asNumber(value: unknown): number | null {
  if (typeof value === 'number' && Number.isFinite(value)) return value
  if (typeof value === 'string' && value.trim() !== '') {
    const num = Number(value)
    if (Number.isFinite(num)) return num
  }
  return null
}

function asString(value: unknown): string | null {
  return typeof value === 'string' && value.length > 0 ? value : null
}

function asBoolean(value: unknown): boolean {
  return value === true || value === 1 || value === '1'
}

/** 面额/门槛/名称/有效期字段名兼容：契约名优先，常见别名兜底 */
function couponFields(record: Record<string, unknown>): {
  name: string
  amount: number
  threshold: number
  expireTime: string | null
} {
  return {
    name: asString(record.name) ?? asString(record.title) ?? '优惠券',
    amount: asNumber(record.amount) ?? asNumber(record.discountAmount) ?? asNumber(record.value) ?? 0,
    threshold:
      asNumber(record.threshold) ??
      asNumber(record.minAmount) ??
      asNumber(record.minSpend) ??
      asNumber(record.conditionAmount) ??
      0,
    expireTime:
      asString(record.expireTime) ?? asString(record.endTime) ?? asString(record.validUntil)
  }
}

function normalizeCoupon(raw: unknown): Coupon | null {
  const record = asRecord(raw)
  const id = asNumber(record.id)
  if (id === null) return null
  return {
    id,
    ...couponFields(record),
    claimed: asBoolean(record.claimed ?? record.isClaimed ?? record.received),
    description: asString(record.description) ?? asString(record.desc) ?? asString(record.remark)
  }
}

/** 状态归一：字符串转大写；数字状态按 0 未使用 / 1 已使用 / 2 已过期 猜测映射 */
function normalizeStatus(value: unknown): string {
  if (typeof value === 'string' && value.length > 0) return value.toUpperCase()
  if (value === 0) return 'UNUSED'
  if (value === 1) return 'USED'
  if (value === 2) return 'EXPIRED'
  return ''
}

function normalizeUserCoupon(raw: unknown): UserCoupon | null {
  const record = asRecord(raw)
  const id = asNumber(record.id)
  if (id === null) return null
  return {
    id,
    couponId: asNumber(record.couponId) ?? id,
    ...couponFields(record),
    status: normalizeStatus(record.status)
  }
}

function asList(raw: unknown): unknown[] {
  if (Array.isArray(raw)) return raw
  const record = asRecord(raw)
  const list = record.records ?? record.list ?? record.content
  return Array.isArray(list) ? list : []
}

export async function fetchCoupons(signal: AbortSignal): Promise<Coupon[]> {
  const raw: unknown = await http.get<unknown>('/api/coupons', { signal })
  return asList(raw)
    .map(normalizeCoupon)
    .filter((item): item is Coupon => item !== null)
}

export function claimCoupon(id: number): Promise<unknown> {
  return http.post<unknown>(`/api/coupons/${id}/claim`)
}

/** status 为空字符串表示全部 */
export async function fetchMyCoupons(
  status: string,
  signal: AbortSignal
): Promise<UserCoupon[]> {
  const raw: unknown = await http.get<unknown>('/api/coupons/mine', {
    params: status ? { status } : undefined,
    signal
  })
  return asList(raw)
    .map(normalizeUserCoupon)
    .filter((item): item is UserCoupon => item !== null)
}
