import { httpGet, httpPut } from '@/services/http'
import type { AdminUser, AdminUserQuery, PageResult, UserStatus } from '@/types'

/** GET /api/admin/users?page&size&keyword */
export function getUsers(query: AdminUserQuery): Promise<PageResult<AdminUser>> {
  return httpGet<PageResult<AdminUser>>('/admin/users', { params: query })
}

/** PUT /api/admin/users/{id}/status 启用/禁用 */
export function updateUserStatus(id: number, status: UserStatus): Promise<unknown> {
  return httpPut<unknown>(`/admin/users/${id}/status`, { status })
}
