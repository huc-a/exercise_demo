import { http } from '@/services/http'
import type { AuthResponse, RegisterPayload } from '@/types'

export function register(payload: RegisterPayload): Promise<AuthResponse> {
  return http.post<AuthResponse>('/api/auth/register', payload)
}
