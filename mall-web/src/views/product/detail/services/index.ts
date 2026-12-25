import { http } from '@/services/http'
import type { Product, ReviewsResult } from '@/types'

export function fetchProduct(id: string, signal: AbortSignal): Promise<Product> {
  return http.get<Product>(`/api/products/${encodeURIComponent(id)}`, { signal })
}

/** 收藏状态（需登录；未登录调用方不发请求） */
export function fetchFavoriteStatus(
  productId: number,
  signal: AbortSignal
): Promise<{ favorited: boolean }> {
  return http.get<{ favorited: boolean }>(`/api/favorites/check/${productId}`, { signal })
}

export function addFavorite(productId: number): Promise<unknown> {
  return http.post<unknown>(`/api/favorites/${productId}`)
}

export function removeFavorite(productId: number): Promise<unknown> {
  return http.delete<unknown>(`/api/favorites/${productId}`)
}

/** 评价列表：含平均分 avgRating */
export function fetchReviews(
  productId: number,
  page: number,
  size: number,
  signal: AbortSignal
): Promise<ReviewsResult> {
  return http.get<ReviewsResult>(`/api/products/${productId}/reviews`, {
    params: { page, size },
    signal
  })
}

export interface CreateReviewPayload {
  rating: number
  content: string
}

/** 发表评价（需登录） */
export function createReview(productId: number, payload: CreateReviewPayload): Promise<unknown> {
  return http.post<unknown>(`/api/products/${productId}/reviews`, payload)
}
