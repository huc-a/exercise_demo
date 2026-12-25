import { ref, type Ref } from 'vue'

export type ThemeName = 'light' | 'dark'

const STORAGE_KEY = 'mall-theme'
const isDark: Ref<boolean> = ref(false)
let initialized = false

function systemPrefersDark(): boolean {
  return window.matchMedia('(prefers-color-scheme: dark)').matches
}

function apply(dark: boolean): void {
  isDark.value = dark
  document.documentElement.classList.toggle('dark', dark)
}

/**
 * 初始化主题：优先 localStorage 持久化偏好，首次跟随系统。
 * main.ts 在挂载前调用，配合 index.html 内联脚本防闪烁。
 */
export function initTheme(): void {
  if (initialized) return
  initialized = true
  let saved: string | null = null
  try {
    saved = localStorage.getItem(STORAGE_KEY)
  } catch {
    saved = null
  }
  if (saved === 'dark' || saved === 'light') {
    apply(saved === 'dark')
  } else {
    apply(systemPrefersDark())
  }
}

export function useTheme(): { isDark: Ref<boolean>; toggleTheme: () => void } {
  initTheme()
  function toggleTheme(): void {
    const next = !isDark.value
    apply(next)
    try {
      localStorage.setItem(STORAGE_KEY, next ? 'dark' : 'light')
    } catch {
      // localStorage 不可用时仅本次会话生效
    }
  }
  return { isDark, toggleTheme }
}
