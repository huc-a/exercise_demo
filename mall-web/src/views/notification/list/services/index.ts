import { http } from '@/services/http'
import type { NotificationItem, NotificationPayload } from '@/types'

function asString(value: unknown): string | undefined {
  return typeof value === 'string' && value.length > 0 ? value : undefined
}

function asNumber(value: unknown): number | undefined {
  return typeof value === 'number' && Number.isFinite(value) ? value : undefined
}

/** 后端返回 JSON 字符串数组，逐条解析并收窄类型；解析失败保留原文 */
function parseNotification(raw: string): NotificationItem {
  try {
    const parsed: unknown = JSON.parse(raw)
    if (typeof parsed !== 'object' || parsed === null) return { raw, data: null }
    const record = parsed as Record<string, unknown>
    const data: NotificationPayload = {
      title: asString(record.title),
      message: asString(record.message),
      orderNo: asString(record.orderNo),
      orderId: asNumber(record.orderId),
      totalAmount: asNumber(record.totalAmount),
      money: asNumber(record.money),
      createTime: asString(record.createTime),
      time: asString(record.time)
    }
    return { raw, data }
  } catch {
    return { raw, data: null }
  }
}

export async function fetchNotifications(signal: AbortSignal): Promise<NotificationItem[]> {
  const list = (await http.get<string[]>('/api/users/notifications', { signal })) ?? []
  return list.filter((item): item is string => typeof item === 'string').map(parseNotification)
}
