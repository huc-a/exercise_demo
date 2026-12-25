import { http } from '@/services/http'
import type { PageResult } from '@/types'

/** 收藏商品（服务层归一后的形状，页面只认这一份） */
export interface FavoriteProduct {
  id: number
  name: string
  price: number
  imageUrl: string | null
  sales: number | null
  stock: number | null
}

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

/**
 * 收藏记录归一：后端可能是商品对象，也可能是含 productId 的收藏记录
 * （商品字段平铺或嵌在 product 里），统一收窄为 FavoriteProduct。
 */
function normalizeFavorite(raw: unknown): FavoriteProduct | null {
  const record = asRecord(raw)
  const product = asRecord(record.product)
  const id = asNumber(record.productId) ?? asNumber(record.id) ?? asNumber(product.id)
  if (id === null) return null
  return {
    id,
    name:
      asString(record.name) ?? asString(record.productName) ?? asString(product.name) ?? '未命名商品',
    price: asNumber(record.price) ?? asNumber(product.price) ?? 0,
    imageUrl:
      asString(record.imageUrl) ??
      asString(record.productImage) ??
      asString(record.image) ??
      asString(product.imageUrl),
    sales: asNumber(record.sales) ?? asNumber(record.soldCount) ?? asNumber(product.sales),
    stock: asNumber(record.stock) ?? asNumber(product.stock)
  }
}

export async function fetchFavorites(
  page: number,
  size: number,
  signal: AbortSignal
): Promise<PageResult<FavoriteProduct>> {
  const raw: unknown = await http.get<unknown>('/api/favorites', {
    params: { page, size },
    signal
  })
  // 兼容直接返回数组，或 records/list/content 三种分页字段名
  if (Array.isArray(raw)) {
    const records = raw
      .map(normalizeFavorite)
      .filter((item): item is FavoriteProduct => item !== null)
    return { total: records.length, records }
  }
  const record = asRecord(raw)
  const list = record.records ?? record.list ?? record.content
  const records = (Array.isArray(list) ? list : [])
    .map(normalizeFavorite)
    .filter((item): item is FavoriteProduct => item !== null)
  return { total: asNumber(record.total) ?? records.length, records }
}

export function removeFavorite(productId: number): Promise<unknown> {
  return http.delete<unknown>(`/api/favorites/${productId}`)
}
