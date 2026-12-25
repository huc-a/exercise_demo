import type { OrderStatus } from '@/types'

/** 价格格式化：¥100.00 */
export function formatPrice(value: number | null | undefined): string {
  const num = typeof value === 'number' && Number.isFinite(value) ? value : 0
  return `¥${num.toFixed(2)}`
}

/** 时间格式化：兼容 ISO 字符串和时间戳，显示为 yyyy-MM-dd HH:mm */
export function formatTime(value: string | number | null | undefined): string {
  if (value === null || value === undefined || value === '') return '-'
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return String(value)
  const pad = (n: number): string => String(n).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}`
}

export type TagType = 'primary' | 'success' | 'warning' | 'info' | 'danger'

const ORDER_STATUS: Record<OrderStatus, { label: string; type: TagType }> = {
  UNPAID: { label: '待支付', type: 'warning' },
  PAID: { label: '已支付', type: 'success' },
  SHIPPED: { label: '已发货', type: 'primary' },
  CANCELLED: { label: '已取消', type: 'info' },
  REFUNDING: { label: '退款中', type: 'warning' },
  REFUNDED: { label: '已退款', type: 'info' }
}

export function orderStatus(status: string): { label: string; type: TagType } {
  const known = ORDER_STATUS[status as OrderStatus] as
    | { label: string; type: TagType }
    | undefined
  return known ?? { label: status || '未知', type: 'info' }
}
