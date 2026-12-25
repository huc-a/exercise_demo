import { httpPost } from './http'
import type { ChangePasswordRequest } from '@/types'

/** POST /api/users/change-password（顶栏改密入口调用） */
export function changePassword(payload: ChangePasswordRequest): Promise<unknown> {
  return httpPost<unknown>('/users/change-password', payload)
}
