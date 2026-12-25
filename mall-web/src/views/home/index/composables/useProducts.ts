import { onBeforeUnmount, ref, type Ref } from 'vue'
import { isRequestCanceled } from '@/services/http'
import { fetchCategories, fetchProducts } from '../services'
import type { Category, Product } from '@/types'

export interface UseProducts {
  categories: Ref<Category[]>
  products: Ref<Product[]>
  total: Ref<number>
  loading: Ref<boolean>
  loadError: Ref<boolean>
  page: Ref<number>
  size: number
  categoryId: Ref<number | null>
  keyword: Ref<string>
  loadAll: () => Promise<void>
  selectCategory: (id: number | null) => void
  onKeywordInput: () => void
  searchNow: () => void
  onPageChange: (page: number) => void
  clearFilters: () => void
}

const PAGE_SIZE = 12
const DEBOUNCE_MS = 300

/**
 * 首页商品列表状态：搜索防抖 + 请求竞态防护。
 * 每次请求用 AbortController 取消上一个，并以序号兜底，
 * 旧响应即使到达也不会污染当前列表。
 */
export function useProducts(): UseProducts {
  const categories = ref<Category[]>([])
  const products = ref<Product[]>([])
  const total = ref(0)
  const loading = ref(false)
  const loadError = ref(false)
  const page = ref(1)
  const categoryId = ref<number | null>(null)
  const keyword = ref('')

  let controller: AbortController | null = null
  let requestSeq = 0
  let debounceTimer: ReturnType<typeof setTimeout> | null = null

  async function loadProducts(): Promise<void> {
    controller?.abort()
    const current = new AbortController()
    controller = current
    const seq = ++requestSeq
    loading.value = true
    loadError.value = false
    try {
      const data = await fetchProducts(
        { page: page.value, size: PAGE_SIZE, categoryId: categoryId.value, keyword: keyword.value },
        current.signal
      )
      if (seq !== requestSeq) return
      products.value = data.records ?? []
      total.value = data.total ?? 0
    } catch (error) {
      if (seq !== requestSeq || isRequestCanceled(error)) return
      products.value = []
      total.value = 0
      loadError.value = true
    } finally {
      if (seq === requestSeq) loading.value = false
    }
  }

  async function loadCategories(): Promise<void> {
    try {
      categories.value = await fetchCategories(new AbortController().signal)
    } catch {
      // 分类加载失败不阻塞商品列表，拦截器已提示；重试按钮会一并重拉
    }
  }

  async function loadAll(): Promise<void> {
    await Promise.all([loadCategories(), loadProducts()])
  }

  function selectCategory(id: number | null): void {
    categoryId.value = id
    page.value = 1
    void loadProducts()
  }

  function searchNow(): void {
    if (debounceTimer) clearTimeout(debounceTimer)
    page.value = 1
    void loadProducts()
  }

  function onKeywordInput(): void {
    if (debounceTimer) clearTimeout(debounceTimer)
    debounceTimer = setTimeout(searchNow, DEBOUNCE_MS)
  }

  function onPageChange(next: number): void {
    page.value = next
    void loadProducts()
  }

  /** 清除分类与关键词筛选（空状态一键恢复） */
  function clearFilters(): void {
    if (debounceTimer) clearTimeout(debounceTimer)
    categoryId.value = null
    keyword.value = ''
    page.value = 1
    void loadProducts()
  }

  onBeforeUnmount(() => {
    controller?.abort()
    if (debounceTimer) clearTimeout(debounceTimer)
  })

  return {
    categories, products, total, loading, loadError,
    page, size: PAGE_SIZE, categoryId, keyword,
    loadAll, selectCategory, onKeywordInput, searchNow, onPageChange, clearFilters
  }
}
