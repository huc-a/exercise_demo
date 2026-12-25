import axios, { type AxiosRequestConfig } from 'axios'
import { ElMessage } from 'element-plus'
import { clearLogin, session } from '@/stores/session'
import type { ApiErrorBody } from '@/types'

// 统一 api client：所有接口走同源相对路径 /api/...，
// 本地开发由 vite proxy 转发，线上由 nginx 转发到网关。

const instance = axios.create({ timeout: 15000 })

instance.interceptors.request.use((config) => {
  if (session.token) {
    config.headers.set('Authorization', `Bearer ${session.token}`)
  }
  return config
})

// 401 时的跳转由 main.ts 注册（避免 http 与 router 循环依赖）
type UnauthorizedHandler = () => void
let unauthorizedHandler: UnauthorizedHandler | null = null
export function setUnauthorizedHandler(handler: UnauthorizedHandler): void {
  unauthorizedHandler = handler
}

function errorMessage(data: unknown): string | null {
  if (typeof data === 'object' && data !== null) {
    const body = data as ApiErrorBody
    if (typeof body.message === 'string' && body.message.length > 0) return body.message
  }
  return null
}

instance.interceptors.response.use(
  (response) => response,
  (error: unknown) => {
    if (axios.isCancel(error)) return Promise.reject(error)
    if (!axios.isAxiosError(error) || !error.response) {
      ElMessage.error('网络连接失败，请检查网络')
      return Promise.reject(error)
    }
    const status = error.response.status
    if (status >= 500) {
      // 5xx 不展示后端原始 message，避免泄露内部信息
      ElMessage.error('服务器开小差了，请稍后再试')
    } else if (status === 401) {
      // 未登录或登录过期：清登录态，跳登录页并带回跳地址
      clearLogin()
      if (!window.location.pathname.startsWith('/login')) {
        if (unauthorizedHandler) unauthorizedHandler()
        else {
          const current = window.location.pathname + window.location.search
          window.location.href = `/login?redirect=${encodeURIComponent(current)}`
        }
      }
    } else if (status === 403) {
      ElMessage.error(errorMessage(error.response.data) ?? '无权限执行此操作')
    } else if (status === 429) {
      ElMessage.error(errorMessage(error.response.data) ?? '尝试次数过多，请稍后再试')
    } else {
      ElMessage.error(errorMessage(error.response.data) ?? '请求失败，请稍后再试')
    }
    return Promise.reject(error)
  }
)

/** 是否为请求被取消（竞态防护时静默忽略） */
export function isRequestCanceled(error: unknown): boolean {
  return axios.isCancel(error)
}

export const http = {
  async get<T>(url: string, config?: AxiosRequestConfig): Promise<T> {
    const response = await instance.get<T>(url, config)
    return response.data
  },
  async post<T>(url: string, data?: unknown, config?: AxiosRequestConfig): Promise<T> {
    const response = await instance.post<T>(url, data, config)
    return response.data
  },
  async put<T>(url: string, data?: unknown, config?: AxiosRequestConfig): Promise<T> {
    const response = await instance.put<T>(url, data, config)
    return response.data
  },
  async delete<T>(url: string, config?: AxiosRequestConfig): Promise<T> {
    const response = await instance.delete<T>(url, config)
    return response.data
  }
}
