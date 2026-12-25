import { http } from '@/services/http'
import type { Profile } from '@/types'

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

/** 个人资料：统计字段可能缺失或为数字字符串，统一收窄为 number | null */
export async function fetchProfile(signal: AbortSignal): Promise<Profile> {
  const raw: unknown = await http.get<unknown>('/api/users/profile', { signal })
  const record =
    typeof raw === 'object' && raw !== null ? (raw as Record<string, unknown>) : {}
  return {
    id: asNumber(record.id) ?? 0,
    username: asString(record.username) ?? '',
    nickname: asString(record.nickname),
    role: asString(record.role) ?? '',
    orderCount: asNumber(record.orderCount),
    favoriteCount: asNumber(record.favoriteCount),
    couponCount: asNumber(record.couponCount),
    createTime: asString(record.createTime)
  }
}
