import { httpGet } from '@/services/http'
import type { AdminStats, PageResult, Product, StatsCategoryItem, StatsTrendItem } from '@/types'

/** GET /api/admin/stats */
export function getStats(): Promise<AdminStats> {
  return httpGet<AdminStats>('/admin/stats')
}

/** 商品总数：size=1 只取 total，省流量 */
export async function getProductTotal(): Promise<number> {
  const data = await httpGet<PageResult<Product>>('/admin/products', {
    params: { page: 1, size: 1 }
  })
  return data.total ?? 0
}

/** GET /api/admin/stats/trend 近7天订单数与销售额 */
export function getStatsTrend(): Promise<StatsTrendItem[]> {
  return httpGet<StatsTrendItem[]>('/admin/stats/trend')
}

/** GET /api/admin/stats/categories 分类销售额占比 */
export function getStatsCategories(): Promise<StatsCategoryItem[]> {
  return httpGet<StatsCategoryItem[]>('/admin/stats/categories')
}
