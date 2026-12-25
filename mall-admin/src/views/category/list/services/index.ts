import { httpDelete, httpGet, httpPost, httpPut } from '@/services/http'
import type { Category, CategoryPayload } from '@/types'

/** GET /api/categories */
export function getCategories(): Promise<Category[]> {
  return httpGet<Category[]>('/categories')
}

/** POST /api/admin/categories */
export function createCategory(payload: CategoryPayload): Promise<unknown> {
  return httpPost<unknown>('/admin/categories', payload)
}

/** PUT /api/admin/categories/{id} */
export function updateCategory(id: number, payload: CategoryPayload): Promise<unknown> {
  return httpPut<unknown>(`/admin/categories/${id}`, payload)
}

/** DELETE /api/admin/categories/{id} */
export function deleteCategory(id: number): Promise<unknown> {
  return httpDelete<unknown>(`/admin/categories/${id}`)
}
