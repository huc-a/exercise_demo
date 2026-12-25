import { http } from '@/services/http'
import type { Order, TimelineNode } from '@/types'

export function fetchOrders(signal: AbortSignal): Promise<Order[]> {
  return http.get<Order[]>('/api/orders', { signal })
}

export function payOrder(id: number): Promise<unknown> {
  return http.post<unknown>(`/api/orders/${id}/pay`)
}

export function cancelOrder(id: number): Promise<unknown> {
  return http.post<unknown>(`/api/orders/${id}/cancel`)
}

/** 申请退款：reason 必填，由弹窗校验后传入 */
export function refundOrder(id: number, reason: string): Promise<unknown> {
  return http.post<unknown>(`/api/orders/${id}/refund`, { reason })
}

interface RawTimelineNode {
  status?: unknown
  label?: unknown
  time?: unknown
  createTime?: unknown
}

/** 订单时间线：label 缺失时用 status 兜底，time 缺失时用 createTime 兜底 */
export async function fetchTimeline(id: number): Promise<TimelineNode[]> {
  const raw = await http.get<RawTimelineNode[]>(`/api/orders/${id}/timeline`)
  if (!Array.isArray(raw)) return []
  return raw.map((node) => {
    const status = typeof node.status === 'string' ? node.status : ''
    const label = typeof node.label === 'string' && node.label ? node.label : status || '状态更新'
    const time =
      typeof node.time === 'string' ? node.time : typeof node.createTime === 'string' ? node.createTime : null
    return { status, label, time }
  })
}
