import { httpDelete, httpGet } from '@/services/http'
import type { PageResult, Review, ReviewQuery } from '@/types'

/** GET /api/admin/reviews?page&size&keyword */
export function getReviews(query: ReviewQuery): Promise<PageResult<Review>> {
  return httpGet<PageResult<Review>>('/admin/reviews', { params: query })
}

/** DELETE /api/admin/reviews/{id} */
export function deleteReview(id: number): Promise<unknown> {
  return httpDelete<unknown>(`/admin/reviews/${id}`)
}
