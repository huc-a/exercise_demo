import { http } from '@/services/http'
import type { Category, PageResult, Product } from '@/types'

export interface ProductQuery {
  page: number
  size: number
  categoryId: number | null
  keyword: string
}

export function fetchCategories(signal: AbortSignal): Promise<Category[]> {
  return http.get<Category[]>('/api/categories', { signal })
}

export function fetchProducts(query: ProductQuery, signal: AbortSignal): Promise<PageResult<Product>> {
  const params: Record<string, string | number> = { page: query.page, size: query.size }
  if (query.categoryId !== null) params.categoryId = query.categoryId
  const keyword = query.keyword.trim()
  if (keyword) params.keyword = keyword
  return http.get<PageResult<Product>>('/api/products', { params, signal })
}

/** 热门推荐（按销量）：失败时调用方静默隐藏整个区块，不阻塞主列表 */
export function fetchHotProducts(limit: number, signal: AbortSignal): Promise<Product[]> {
  return http.get<Product[]>('/api/products/hot', { params: { limit }, signal })
}

/** 搜索建议：返回关键词字符串数组 */
export function fetchSuggestions(keyword: string, signal: AbortSignal): Promise<string[]> {
  return http.get<string[]>('/api/products/suggest', { params: { keyword }, signal })
}
