import axios, { AxiosError } from 'axios'
import type { AxiosRequestConfig } from 'axios'
import { ElMessage } from 'element-plus'
import { clearAuth, getToken } from '@/stores/auth'
import type { ApiErrorBody } from '@/types'

declare module 'axios' {
  interface AxiosRequestConfig {
    /** 登录等场景由页面统一提示，拦截器不重复弹、也不透传后端细节 */
    skipErrorMessage?: boolean
  }
}

/**
 * 统一 api client：同源 /api 前缀（相对路径），
 * 生产由 nginx 代理到网关，开发由 vite proxy 代理。
 */
const request = axios.create({ baseURL: '/api', timeout: 15000 })

request.interceptors.request.use((config) => {
  const token = getToken()
  if (token) config.headers.set('Authorization', `Bearer ${token}`)
  return config
})

// 响应拦截器：直接返回 data；统一处理错误 { message }
request.interceptors.response.use(
  (response) => response.data,
  (error: AxiosError<ApiErrorBody>) => {
    const status = error.response?.status
    const message = error.response?.data?.message
    if (error.config?.skipErrorMessage) {
      // 页面自行统一提示（如登录失败不泄露账号是否存在）
    } else if (!error.response) {
      ElMessage.error('网络连接失败，请检查网络')
    } else if (status !== undefined && status >= 500) {
      // 5xx 不展示后端原始 message，避免泄露内部信息
      ElMessage.error('服务器开小差了，请稍后再试')
    } else if (status === 401) {
      // 未登录或登录过期：清登录态跳登录页（动态导入避免与 router 循环依赖）
      clearAuth()
      ElMessage.error('登录已过期，请重新登录')
      void import('@/router').then(({ default: router }) => {
        if (router.currentRoute.value.path !== '/login') void router.push('/login')
      })
    } else if (status === 403) {
      ElMessage.error(message || '无权限访问')
    } else if (status === 429) {
      ElMessage.error('操作过于频繁，请稍后再试')
    } else {
      ElMessage.error(message || '请求失败')
    }
    return Promise.reject(error)
  }
)

/** 拦截器已解包 data，这里以泛型把契约类型还给调用方（无 any） */
export function httpGet<T>(url: string, config?: AxiosRequestConfig): Promise<T> {
  return request.get(url, config) as Promise<T>
}

export function httpPost<T>(url: string, data?: unknown, config?: AxiosRequestConfig): Promise<T> {
  return request.post(url, data, config) as Promise<T>
}

export function httpPut<T>(url: string, data?: unknown, config?: AxiosRequestConfig): Promise<T> {
  return request.put(url, data, config) as Promise<T>
}

export function httpDelete<T>(url: string, config?: AxiosRequestConfig): Promise<T> {
  return request.delete(url, config) as Promise<T>
}

/** 从未知错误里安全取 HTTP 状态码（登录页区分 429 / 网络 / 5xx 用） */
export function errorStatus(error: unknown): number | undefined {
  return error instanceof AxiosError ? error.response?.status : undefined
}

export function isNetworkError(error: unknown): boolean {
  return error instanceof AxiosError && !error.response
}
