<script setup lang="ts">
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import CartItemRow from './widgets/CartItemRow.vue'
import { cartCount, cartStore, cartTotal, removeFromCart, setCartCount } from '@/stores/cart'
import { isLoggedIn } from '@/stores/session'
import { formatPrice } from '@/utils/format'
import type { CartItem } from '@/types'

const router = useRouter()

/** 去结算：未登录先跳登录页，登录后回跳结算页 */
function goCheckout(): void {
  if (!isLoggedIn.value) {
    void router.push({ path: '/login', query: { redirect: '/checkout' } })
    return
  }
  void router.push('/checkout')
}

/** 删除购物车商品（危险操作二次确认；Esc/取消按钮关闭，点击遮罩不关闭防误触） */
async function confirmRemove(item: CartItem): Promise<void> {
  try {
    await ElMessageBox.confirm(`确定要删除「${item.name}」吗？`, '提示', {
      confirmButtonText: '删除',
      cancelButtonText: '取消',
      type: 'warning',
      closeOnClickModal: false
    })
  } catch {
    return
  }
  removeFromCart(item.productId)
  ElMessage.success({ message: `已删除：${item.name}`, grouping: true, duration: 2000 })
}
</script>

<template>
  <div>
    <div class="page-head">
      <h1 class="page-title">购物车</h1>
      <span v-if="cartStore.items.length > 0" class="cart-count">
        共 {{ cartCount }} 件商品
      </span>
    </div>

    <el-empty v-if="cartStore.items.length === 0" description="购物车是空的">
      <el-button type="primary" @click="router.push('/')">去逛逛</el-button>
    </el-empty>

    <template v-else>
      <el-card shadow="never" class="cart-card">
        <ul class="cart-list">
          <CartItemRow
            v-for="item in cartStore.items"
            :key="item.productId"
            :item="item"
            @change-count="setCartCount"
            @remove="confirmRemove"
          />
        </ul>
      </el-card>

      <div class="summary">
        <el-button text class="continue-btn" @click="router.push('/')">
          继续购物
        </el-button>
        <span class="summary-total">
          合计（{{ cartCount }} 件）：
          <span class="total">{{ formatPrice(cartTotal) }}</span>
        </span>
        <el-button type="primary" size="large" @click="goCheckout">去结算</el-button>
      </div>
    </template>
  </div>
</template>

<style scoped lang="scss" src="./styles/index.scss"></style>
