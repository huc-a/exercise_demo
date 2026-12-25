import { nextTick, onBeforeUnmount, ref, type Ref } from 'vue'
import { fetchSuggestions } from '../services'
import { isRequestCanceled } from '@/services/http'

export interface UseSearchSuggest {
  suggestions: Ref<string[]>
  open: Ref<boolean>
  activeIndex: Ref<number>
  /** 输入变化时调用：防抖 300ms 后拉建议（与列表搜索防抖并行，互不影响） */
  onInput: () => void
  onFocus: () => void
  /** 焦点离开搜索区时关闭下拉 */
  onFocusOut: (event: FocusEvent) => void
  /** 键盘：↑↓ 选择、Enter 选中/搜索、Esc 关闭（IME 组字中不拦截） */
  onKeydown: (event: KeyboardEvent | Event) => void
  select: (value: string) => void
  close: () => void
  /** 清空关键词时一并清建议并取消在途请求 */
  clear: () => void
}

const DEBOUNCE_MS = 300
const MAX_SUGGESTIONS = 10

/**
 * 搜索建议状态：防抖 + AbortController + 序号三重竞态防护，
 * 旧响应即使到达也不会覆盖新关键词的建议；失败时静默关闭下拉，
 * 不影响原有输入即搜行为。
 */
export function useSearchSuggest(options: {
  getKeyword: () => string
  setKeyword: (value: string) => void
  onSearch: () => void
}): UseSearchSuggest {
  const suggestions = ref<string[]>([])
  const open = ref(false)
  const activeIndex = ref(-1)
  let focused = false
  let lastQuery = ''
  let controller: AbortController | null = null
  let requestSeq = 0
  let debounceTimer: ReturnType<typeof setTimeout> | null = null

  function close(): void {
    open.value = false
    activeIndex.value = -1
  }

  function clear(): void {
    if (debounceTimer) clearTimeout(debounceTimer)
    controller?.abort()
    requestSeq += 1
    suggestions.value = []
    lastQuery = ''
    close()
  }

  async function load(keyword: string): Promise<void> {
    controller?.abort()
    const current = new AbortController()
    controller = current
    const seq = ++requestSeq
    try {
      const data = await fetchSuggestions(keyword, current.signal)
      // 竞态兜底：序号过期、或输入已变、或已失焦，都不展示
      if (seq !== requestSeq || options.getKeyword().trim() !== keyword) return
      const list = Array.isArray(data) ? data : []
      suggestions.value = [...new Set(list.filter((s) => typeof s === 'string' && s.trim() !== ''))]
        .slice(0, MAX_SUGGESTIONS)
      lastQuery = keyword
      activeIndex.value = -1
      open.value = focused && suggestions.value.length > 0
    } catch (error) {
      if (seq !== requestSeq || isRequestCanceled(error)) return
      suggestions.value = []
      close()
    }
  }

  function onInput(): void {
    if (debounceTimer) clearTimeout(debounceTimer)
    const keyword = options.getKeyword().trim()
    if (keyword === '') {
      clear()
      return
    }
    debounceTimer = setTimeout(() => { void load(keyword) }, DEBOUNCE_MS)
  }

  function onFocus(): void {
    focused = true
    // 重新聚焦且关键词未变时，复用上次建议直接展开
    if (suggestions.value.length > 0 && options.getKeyword().trim() === lastQuery) {
      open.value = true
    }
  }

  function onFocusOut(event: FocusEvent): void {
    const next = event.relatedTarget
    const root = event.currentTarget
    if (next instanceof Node && root instanceof Node && root.contains(next)) return
    focused = false
    close()
  }

  function select(value: string): void {
    options.setKeyword(value)
    suggestions.value = []
    lastQuery = value
    close()
    options.onSearch()
  }

  function moveActive(step: 1 | -1): void {
    const total = suggestions.value.length
    if (total === 0) return
    activeIndex.value = (activeIndex.value + step + total) % total
    void nextTick(() => {
      document
        .getElementById(`home-suggest-${activeIndex.value}`)
        ?.scrollIntoView({ block: 'nearest' })
    })
  }

  function onKeydown(rawEvent: KeyboardEvent | Event): void {
    if (!(rawEvent instanceof KeyboardEvent) || rawEvent.isComposing) return
    const event = rawEvent
    if (event.key === 'ArrowDown' || event.key === 'ArrowUp') {
      if (!open.value && suggestions.value.length > 0) {
        open.value = true
        return
      }
      if (!open.value) return
      event.preventDefault()
      moveActive(event.key === 'ArrowDown' ? 1 : -1)
    } else if (event.key === 'Enter') {
      const picked = open.value ? suggestions.value[activeIndex.value] : undefined
      if (picked !== undefined) {
        event.preventDefault()
        select(picked)
      } else {
        close()
        options.onSearch()
      }
    } else if (event.key === 'Escape' && open.value) {
      event.preventDefault()
      close()
    }
  }

  onBeforeUnmount(clear)

  return { suggestions, open, activeIndex, onInput, onFocus, onFocusOut, onKeydown, select, close, clear }
}
