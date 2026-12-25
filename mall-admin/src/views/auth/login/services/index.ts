import { httpPost } from '@/services/http'
import type { LoginRequest, LoginResponse } from '@/types'

/** POST /api/auth/login；失败由页面统一提示，拦截器不透传细节 */
export function login(payload: LoginRequest): Promise<LoginResponse> {
  return httpPost<LoginResponse>('/auth/login', payload, { skipErrorMessage: true })
}
