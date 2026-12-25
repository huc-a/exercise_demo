import { computed, reactive, type ComputedRef } from 'vue'
import type { User } from '@/types'

// 登录态共享状态（reactive 实现，不引 pinia）。
//
// 安全说明：token 目前存 localStorage（保持现状，刷新不丢）。
// 风险：一旦页面出现 XSS，脚本可直接读走 token。
// 生产建议：改由后端下发 httpOnly + Secure + SameSite cookie，
// 前端不再接触 token；这需要后端配合改造，在此之前务必保证
// 不渲染未处理 HTML（全站无 v-html）并做好依赖与 CSP 防护。

const TOKEN_KEY = 'mall_token'
const USER_KEY = 'mall_user'

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null
}

function loadUser(): User | null {
  try {
    const raw = localStorage.getItem(USER_KEY)
    if (!raw) return null
    const parsed: unknown = JSON.parse(raw)
    if (!isRecord(parsed)) return null
    const { id, username, nickname, role } = parsed
    if (typeof id !== 'number' || typeof username !== 'string') return null
    return {
      id,
      username,
      nickname: typeof nickname === 'string' ? nickname : null,
      role: typeof role === 'string' ? role : ''
    }
  } catch {
    return null
  }
}

export const session = reactive<{ token: string; user: User | null }>({
  token: localStorage.getItem(TOKEN_KEY) ?? '',
  user: loadUser()
})

export const isLoggedIn: ComputedRef<boolean> = computed(() => session.token.length > 0)

export function setLogin(token: string, user: User): void {
  session.token = token
  session.user = user
  localStorage.setItem(TOKEN_KEY, token)
  localStorage.setItem(USER_KEY, JSON.stringify(user))
}

/** 退出登录（购物车保留，不清） */
export function clearLogin(): void {
  session.token = ''
  session.user = null
  localStorage.removeItem(TOKEN_KEY)
  localStorage.removeItem(USER_KEY)
}
