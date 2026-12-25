import type { OrderStatus } from '@/types'

/** el-tag 类型子集 */
export type OrderTagType = 'warning' | 'success' | 'primary' | 'info' | 'danger'

/** 订单状态文案与标签颜色 */
export const ORDER_STATUS_MAP: Record<OrderStatus, { text: string; type: OrderTagType }> = {
  UNPAID: { text: '待支付', type: 'warning' },
  PAID: { text: '已支付', type: 'success' },
  SHIPPED: { text: '已发货', type: 'primary' },
  CANCELLED: { text: '已取消', type: 'info' },
  REFUNDING: { text: '退款中', type: 'danger' },
  REFUNDED: { text: '已退款', type: 'info' }
}

/** 状态筛选选项（空串 = 全部） */
export const ORDER_FILTER_OPTIONS: ReadonlyArray<{ value: OrderStatus | ''; label: string }> = [
  { value: '', label: '全部' },
  { value: 'UNPAID', label: '待支付' },
  { value: 'PAID', label: '已支付' },
  { value: 'SHIPPED', label: '已发货' },
  { value: 'CANCELLED', label: '已取消' },
  { value: 'REFUNDING', label: '退款中' },
  { value: 'REFUNDED', label: '已退款' }
]
