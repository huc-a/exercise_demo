import { httpDelete, httpGet, httpPost, httpPut } from '@/services/http'
import type { Coupon, CouponPayload, CouponQuery, PageResult } from '@/types'

/** GET /api/admin/coupons?page&size&keyword */
export function getCoupons(query: CouponQuery): Promise<PageResult<Coupon>> {
  return httpGet<PageResult<Coupon>>('/admin/coupons', { params: query })
}

/** POST /api/admin/coupons */
export function createCoupon(payload: CouponPayload): Promise<unknown> {
  return httpPost<unknown>('/admin/coupons', payload)
}

/** PUT /api/admin/coupons/{id} */
export function updateCoupon(id: number, payload: CouponPayload): Promise<unknown> {
  return httpPut<unknown>(`/admin/coupons/${id}`, payload)
}

/** DELETE /api/admin/coupons/{id} */
export function deleteCoupon(id: number): Promise<unknown> {
  return httpDelete<unknown>(`/admin/coupons/${id}`)
}
