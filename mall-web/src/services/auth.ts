import { http } from './http'
import type { User } from '@/types'

/** 当前登录用户信息（布局挂载时校验/刷新登录态） */
export function fetchCurrentUser(): Promise<User> {
  return http.get<User>('/api/users/me')
}
