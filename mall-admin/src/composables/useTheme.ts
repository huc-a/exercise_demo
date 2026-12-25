import { computed, ref } from 'vue'
import type { ComputedRef, Ref } from 'vue'

export type ThemeMode = 'light' | 'dark'

const STORAGE_KEY = 'mall-admin-theme'

/** 模块级单例：全站共用同一主题状态 */
const theme: Ref<ThemeMode> = ref<ThemeMode>('light')

function preferredTheme(): ThemeMode {
  try {
    const saved = localStorage.getItem(STORAGE_KEY)
    if (saved === 'dark' || saved === 'light') return saved
  } catch {
    // localStorage 不可用时退回系统偏好
  }
  return window.matchMedia('(prefers-color-scheme: dark)').matches ? 'dark' : 'light'
}

function apply(mode: ThemeMode): void {
  theme.value = mode
  document.documentElement.classList.toggle('dark', mode === 'dark')
}

/**
 * 挂载前初始化（main.ts 调用）：index.html 内联脚本已先行打类防闪烁，
 * 这里把状态同步进响应式单例。首次跟随系统，之后以持久化选择为准。
 */
export function initTheme(): void {
  apply(preferredTheme())
}

export function useTheme(): {
  theme: Ref<ThemeMode>
  isDark: ComputedRef<boolean>
  toggleTheme: () => void
  setTheme: (mode: ThemeMode) => void
} {
  const isDark = computed<boolean>(() => theme.value === 'dark')

  function setTheme(mode: ThemeMode): void {
    apply(mode)
    try {
      localStorage.setItem(STORAGE_KEY, mode)
    } catch {
      // 持久化失败不影响当前会话切换
    }
  }

  function toggleTheme(): void {
    setTheme(theme.value === 'dark' ? 'light' : 'dark')
  }

  return { theme, isDark, toggleTheme, setTheme }
}
