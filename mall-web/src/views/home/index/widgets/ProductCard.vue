<script setup lang="ts">
import { computed } from 'vue'
import { ShoppingCart } from '@element-plus/icons-vue'
import ProductImage from '@/components/ProductImage.vue'
import { formatPrice } from '@/utils/format'
import type { Product } from '@/types'

const props = defineProps<{ product: Product }>()
defineEmits<{ open: [product: Product]; addToCart: [product: Product] }>()

/** 库存文案：售罄/紧张用文字明示，不只靠颜色 */
const stockText = computed<string>(() => {
  if (props.product.stock <= 0) return '已售罄'
  if (props.product.stock <= 5) return `仅剩 ${props.product.stock} 件`
  return `库存 ${props.product.stock}`
})
const stockClass = computed<string>(() => {
  if (props.product.stock <= 0) return 'stock stock--out'
  if (props.product.stock <= 5) return 'stock stock--low'
  return 'stock'
})

/** 销量：有值才显示（无值不占位，卡片等高由网格 + meta 靠底对齐保证） */
const salesText = computed<string | null>(() => {
  const sales = props.product.sales
  if (typeof sales !== 'number' || !Number.isFinite(sales) || sales < 0) return null
  return `已售 ${Math.floor(sales).toLocaleString('zh-CN')}`
})
</script>

<template>
  <el-card shadow="hover" class="product-card">
    <button
      type="button"
      class="image-wrap"
      :aria-label="`查看商品详情：${product.name}`"
      @click="$emit('open', product)"
    >
      <ProductImage :src="product.imageUrl" ratio="card" />
    </button>
    <div class="product-info">
      <h2 class="product-name-wrap">
        <button
          type="button"
          class="product-name"
          :title="product.name"
          @click="$emit('open', product)"
        >
          {{ product.name }}
        </button>
      </h2>
      <p class="product-subtitle" :title="product.subtitle || undefined">
        {{ product.subtitle || '' }}
      </p>
      <div class="product-meta">
        <span class="price">{{ formatPrice(product.price) }}</span>
        <span v-if="salesText" class="sales">{{ salesText }}</span>
        <span :class="stockClass">{{ stockText }}</span>
      </div>
      <el-button
        type="primary"
        class="add-btn"
        :icon="ShoppingCart"
        :disabled="product.stock <= 0"
        :aria-label="
          product.stock > 0 ? `将${product.name}加入购物车` : `${product.name}已售罄`
        "
        @click="$emit('addToCart', product)"
      >
        {{ product.stock > 0 ? '加入购物车' : '已售罄' }}
      </el-button>
    </div>
  </el-card>
</template>

<style scoped lang="scss" src="../styles/ProductCard.scss"></style>
