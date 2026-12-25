import { computed, reactive } from 'vue'
import type { User } from '@/types'

/**
 * 登录态 store（reactive 实现，不引 pinia）。
 *
 * 安全说明：沿用现状把 token 放 localStorage，刷新不丢失；
 * 风险是页面一旦出现 XSS，token 可被脚本读走。已通过全站禁用 v-html、
 * 不渲染未转义 HTML 来降低风险；更稳妥的方案是后端改 httpOnly Cookie，
 * 需后端配合，前端无法单独完成。除 token 与基本用户信息外不存敏感信息。
 */
const TOKEN_KEY = 'mall_admin_token'
const USER_KEY = 'mall_admin_user'

interface AuthState {
  token: string | null
  user: User | null
}

function readUser(): User | null {
  try {
    const raw: unknown = JSON.parse(localStorage.getItem(USER_KEY) || 'null')
    if (typeof raw !== 'object' || raw === null) return null
    const candidate = raw as Record<string, unknown>
    if (typeof candidate.id !== 'number' || typeof candidate.username !== 'string') return null
    if (typeof candidate.role !== 'string') return null
    return {
      id: candidate.id,
      username: candidate.username,
      nickname: typeof candidate.nickname === 'string' ? candidate.nickname : null,
      role: candidate.role
    }
  } catch {
    return null
  }
}

export const authState = reactive<AuthState>({
  token: localStorage.getItem(TOKEN_KEY),
  user: readUser()
})

export const isAdmin = computed<boolean>(
  () => Boolean(authState.token) && authState.user?.role === 'ADMIN'
)

export const displayName = computed<string>(
  () => authState.user?.nickname || authState.user?.username || '管理员'
)

export function getToken(): string | null {
  return authState.token
}

export function setAuth(token: string, user: User): void {
  authState.token = token
  authState.user = user
  localStorage.setItem(TOKEN_KEY, token)
  localStorage.setItem(USER_KEY, JSON.stringify(user))
}

export function clearAuth(): void {
  authState.token = null
  authState.user = null
  localStorage.removeItem(TOKEN_KEY)
  localStorage.removeItem(USER_KEY)
}
