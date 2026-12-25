import { http } from '@/services/http'
import type { AuthResponse, LoginPayload } from '@/types'

export function login(payload: LoginPayload): Promise<AuthResponse> {
  return http.post<AuthResponse>('/api/auth/login', payload)
}
