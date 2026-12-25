import { httpDelete, httpGet, httpPost, httpPut } from '@/services/http'
import type { Category, PageResult, Product, ProductPayload, ProductQuery } from '@/types'

/** GET /api/admin/products?page&size&keyword */
export function getProducts(query: ProductQuery): Promise<PageResult<Product>> {
  return httpGet<PageResult<Product>>('/admin/products', { params: query })
}

/** POST /api/admin/products */
export function createProduct(payload: ProductPayload): Promise<unknown> {
  return httpPost<unknown>('/admin/products', payload)
}

/** PUT /api/admin/products/{id} */
export function updateProduct(id: number, payload: ProductPayload): Promise<unknown> {
  return httpPut<unknown>(`/admin/products/${id}`, payload)
}

/** DELETE /api/admin/products/{id} */
export function deleteProduct(id: number): Promise<unknown> {
  return httpDelete<unknown>(`/admin/products/${id}`)
}

/** GET /api/categories（表单分类下拉用） */
export function getCategories(): Promise<Category[]> {
  return httpGet<Category[]>('/categories')
}
