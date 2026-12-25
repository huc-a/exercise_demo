import { httpGet, httpPost } from '@/services/http'
import type { Order, OrderQuery, PageResult } from '@/types'

/** GET /api/admin/orders?status&page&size */
export function getOrders(query: OrderQuery): Promise<PageResult<Order>> {
  return httpGet<PageResult<Order>>('/admin/orders', { params: query })
}

/** POST /api/admin/orders/{id}/ship */
export function shipOrder(id: number): Promise<unknown> {
  return httpPost<unknown>(`/admin/orders/${id}/ship`)
}

/** POST /api/admin/orders/{id}/refund-approve 同意退款 */
export function approveRefund(id: number): Promise<unknown> {
  return httpPost<unknown>(`/admin/orders/${id}/refund-approve`)
}

/** POST /api/admin/orders/{id}/refund-reject 拒绝退款 */
export function rejectRefund(id: number): Promise<unknown> {
  return httpPost<unknown>(`/admin/orders/${id}/refund-reject`)
}
