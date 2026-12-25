import { computed, reactive, type ComputedRef } from 'vue'
import type { CartItem, Product } from '@/types'

// 购物车共享状态：持久化到 localStorage，刷新不丢。
const CART_KEY = 'mall_cart'

function isCartItem(value: unknown): value is CartItem {
  if (typeof value !== 'object' || value === null) return false
  const item = value as Record<string, unknown>
  return (
    typeof item.productId === 'number' &&
    typeof item.name === 'string' &&
    typeof item.price === 'number' &&
    typeof item.count === 'number' &&
    item.count >= 1
  )
}

function loadCart(): CartItem[] {
  try {
    const raw = localStorage.getItem(CART_KEY)
    if (!raw) return []
    const parsed: unknown = JSON.parse(raw)
    if (!Array.isArray(parsed)) return []
    return parsed.filter(isCartItem).map((item) => ({
      productId: item.productId,
      name: item.name,
      price: item.price,
      imageUrl: typeof item.imageUrl === 'string' ? item.imageUrl : null,
      count: Math.floor(item.count)
    }))
  } catch {
    return []
  }
}

export const cartStore = reactive<{ items: CartItem[] }>({ items: loadCart() })

/** 购物车商品总件数（顶部导航角标用） */
export const cartCount: ComputedRef<number> = computed(() =>
  cartStore.items.reduce((sum, item) => sum + item.count, 0)
)

export const cartTotal: ComputedRef<number> = computed(() =>
  cartStore.items.reduce((sum, item) => sum + item.price * item.count, 0)
)

function saveCart(): void {
  localStorage.setItem(CART_KEY, JSON.stringify(cartStore.items))
}

/** 加入购物车：已存在就累加数量，价格/名称以最新商品信息为准 */
export function addToCart(product: Product, count = 1): void {
  const exist = cartStore.items.find((item) => item.productId === product.id)
  if (exist) {
    exist.count += count
    exist.name = product.name
    exist.price = product.price
    exist.imageUrl = product.imageUrl
  } else {
    cartStore.items.push({
      productId: product.id,
      name: product.name,
      price: product.price,
      imageUrl: product.imageUrl,
      count
    })
  }
  saveCart()
}

export function setCartCount(productId: number, count: number): void {
  const item = cartStore.items.find((i) => i.productId === productId)
  if (!item) return
  item.count = Math.max(1, Math.floor(count))
  saveCart()
}

export function removeFromCart(productId: number): void {
  cartStore.items = cartStore.items.filter((i) => i.productId !== productId)
  saveCart()
}

/** 下单成功后清空购物车 */
export function clearCart(): void {
  cartStore.items = []
  saveCart()
}
